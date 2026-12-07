"""Exercise only a disposable Compose database. Run from sonara/ after Maven verify.
Recreates the database container while preserving its volume. Uses fictional accounts/data.
Never point this walkthrough at a shared database.
"""
import json
import os
import secrets
import subprocess
import time
from pathlib import Path
from http.cookiejar import CookieJar
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen, build_opener, HTTPCookieProcessor
from uuid import uuid4

ROOT = "http://127.0.0.1:18080"

class Client:
    def __init__(self):
        self.cookies = CookieJar()
        self.http = build_opener(HTTPCookieProcessor(self.cookies))
        self.token = None

    def request(self, method, path, payload=None, expected=200, form=False):
        headers = {"Content-Type": "application/x-www-form-urlencoded" if form else "application/json"}
        if method not in ("GET", "HEAD", "OPTIONS") and self.token:
            headers[self.token["headerName"]] = self.token["token"]
        body = None if payload is None else (urlencode(payload).encode() if form else json.dumps(payload).encode())
        try:
            response = self.http.open(Request(ROOT + path, data=body, headers=headers, method=method), timeout=5)
        except HTTPError as error:
            response = error
        with response:
            data = response.read()
            if response.code != expected:
                # Response only: never log submitted passwords or credential-bearing form data.
                raise AssertionError(f"{method} {path}: expected {expected}, got {response.code}: {data!r}")
            return json.loads(data) if data else None

    def csrf(self):
        self.token = self.request("GET", "/api/auth/csrf")

    def register(self, email, password):
        self.csrf()
        self.request("POST", "/api/auth/register", {"email": email, "password": password}, expected=201)

    def login(self, email, password):
        self.csrf()
        self.request("POST", "/api/auth/login", {"email": email, "password": password}, form=True)
        self.csrf()

def stop(process):
    if process is not None and process.poll() is None:
        process.terminate()
        try:
            process.wait(timeout=20)
        except subprocess.TimeoutExpired:
            process.kill()
            process.wait()

def start(log):
    process = subprocess.Popen(["java", "-jar", "target/sonara-0.0.1-SNAPSHOT.jar", "--server.port=18080"],
                               stdout=log, stderr=subprocess.STDOUT)
    deadline = time.monotonic() + 90
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise RuntimeError("Sonara exited; see target/setup-smoke.log")
        try:
            Client().request("GET", "/api/auth/csrf")
            return process
        except (URLError, TimeoutError, AssertionError):
            time.sleep(0.5)
    stop(process)
    raise RuntimeError("Sonara did not become ready within 90 seconds")

def main():
    if not Path(".env").is_file():
        raise RuntimeError("Prepare disposable .env settings first")
    for key in ("DB_PASSWORD", "DB_NAME", "DB_USER", "DB_PORT", "DB_HOST"):
        if key in os.environ:
            raise RuntimeError(f"Unset {key} to verify .env loading")
    try:
        urlopen(ROOT + "/api/auth/csrf", timeout=1)
    except HTTPError:
        raise RuntimeError("Port 18080 is already occupied")
    except URLError:
        pass
    else:
        raise RuntimeError("Port 18080 is already occupied")
    process = None
    cleanup = []
    password = secrets.token_urlsafe(24)
    alice, bob = Client(), Client()
    email = f"setup-{uuid4().hex}@sonara.test"
    other = f"other-{uuid4().hex}@sonara.test"
    with Path("target/setup-smoke.log").open("w") as log:
        try:
            process = start(log)
            anonymous = Client()
            anonymous.request("GET", "/api/songs", expected=401)
            anonymous.request("POST", "/api/auth/register", {"email": email, "password": password}, expected=403)
            alice.register(email, password)
            cleanup.append((alice, email))
            alice.login(email, password)
            cookies = [c for c in alice.cookies if c.name == "JSESSIONID"]
            assert cookies and all("httponly" in {k.lower() for k in c._rest}
                                   and {k.lower(): v for k, v in c._rest.items()}.get("samesite") == "Strict" for c in cookies)
            print("PASS: registration, session login, CSRF and HttpOnly/SameSite cookies", flush=True)
            song = {"title": f"Setup demo {uuid4().hex}", "artist": "Fictional Artist", "genre": "Demo", "durationSeconds": 180}
            saved = alice.request("POST", "/api/songs", song, expected=201)
            song_id = saved["id"]
            path = f"/api/songs/{song_id}"
            assert alice.request("GET", path) == saved
            assert any(s["id"] == song_id for s in alice.request("GET", "/api/songs?" + urlencode({"q": song["title"]})))
            alice.request("PUT", path, dict(song, title=" ", durationSeconds=0), expected=400)
            assert alice.request("GET", path) == saved
            alice.request("POST", "/api/songs", dict(song, id=song_id), expected=400)
            alice.request("PUT", path, dict(song, id=song_id), expected=400)
            song["title"] += " updated"
            updated = alice.request("PUT", path, song)
            extra = alice.request("POST", "/api/songs", dict(song, title="Second fictional demo"), expected=201)["id"]
            print("PASS: song CRUD, search and failed-update preservation", flush=True)
            collection = alice.request("POST", "/api/playlists", {"name": "Setup soundtrack", "context": "Fictional demo",
                                       "startsOn": "2026-01-01", "endsOn": "2026-01-31", "coverPreset": "SAGE_LINES"}, expected=201)
            collection_path = f"/api/playlists/{collection['id']}"
            for item in (song_id, extra):
                alice.request("POST", collection_path + "/songs", {"songId": item}, expected=201)
            alice.request("POST", collection_path + "/songs", {"songId": song_id}, expected=409)
            alice.request("DELETE", path, expected=409)
            ordered = alice.request("PUT", collection_path + "/songs/order", {"songIds": [extra, song_id]})
            assert [s["song"]["id"] for s in ordered["songs"]] == [extra, song_id]
            alice.request("PUT", collection_path + "/songs/order", {"songIds": [song_id]}, expected=400)
            assert alice.request("GET", collection_path) == ordered
            print("PASS: playlist append/order, duplicates and deletion protection", flush=True)
            first_entry = alice.request("POST", "/api/entries", {"songId": song_id, "entryDate": "2026-12-01", "rating": 5, "note": "Fictional first reflection"}, expected=201)
            second_entry = alice.request("POST", "/api/entries", {"songId": song_id, "entryDate": "2026-12-08", "rating": 2, "note": "Fictional later reflection"}, expected=201)
            alice.request("PUT", f"/api/entries/{second_entry['id']}", {"songId": song_id, "entryDate": "2026-12-08", "rating": None, "note": None})
            second_entry = alice.request("GET", f"/api/entries/{second_entry['id']}")
            alice.request("POST", "/api/auth/logout", expected=204)
            alice.request("GET", "/api/songs", expected=401)
            bob.register(other, password)
            cleanup.append((bob, other))
            bob.login(other, password)
            bob.request("GET", path, expected=404)
            bob.request("GET", collection_path, expected=404)
            bob.request("GET", f"/api/entries/{first_entry['id']}", expected=404)
            assert bob.request("GET", "/api/entries") == []
            assert bob.request("GET", "/api/songs") == []
            bob.request("DELETE", "/api/auth/me", {"password": password}, expected=204)
            cleanup.remove((bob, other))
            alice.login(email, password)
            print("PASS: logout and two-account library isolation", flush=True)
            stop(process)
            process = None
            subprocess.run(["docker", "compose", "down"], check=True)
            subprocess.run(["docker", "compose", "up", "-d", "--wait", "db"], check=True)
            process = start(log)
            alice.request("GET", "/api/songs", expected=401)
            alice.login(email, password)
            assert alice.request("GET", path) == updated
            assert alice.request("GET", collection_path) == ordered
            print("PASS: Flyway restart, accounts, songs, playlist details and order persist", flush=True)
            assert alice.request("GET", f"/api/entries/{first_entry['id']}") == first_entry
            assert alice.request("GET", f"/api/entries/{second_entry['id']}") == second_entry
            print("PASS: repeated private journal dates, notes, cleared ratings and audit timestamps persist across restart", flush=True)
            for entry in (first_entry, second_entry):
                alice.request("DELETE", f"/api/entries/{entry['id']}", expected=204)
            alice.request("DELETE", collection_path + f"/songs/{extra}", expected=204)
            remaining = alice.request("GET", collection_path)["songs"]
            assert len(remaining) == 1 and remaining[0]["position"] == 0
            alice.request("DELETE", collection_path, expected=204)
            alice.request("GET", collection_path, expected=404)
            assert alice.request("GET", path) == updated
            alice.request("GET", f"/api/songs/{extra}")
            alice.request("DELETE", f"/api/songs/{extra}", expected=204)
            alice.request("DELETE", path, expected=204)
            alice.request("DELETE", path, expected=404)
            print("PASS: membership compaction and collection deletion preserve catalogue songs", flush=True)
            alice.request("DELETE", "/api/auth/me", {"password": password}, expected=204)
            cleanup.remove((alice, email))
            alice.request("GET", "/api/auth/me", expected=401)
            print("PASS: password-confirmed account deletion and session invalidation", flush=True)
        finally:
            if process is not None and process.poll() is None:
                for client, address in cleanup:
                    try:
                        client.login(address, password)
                        client.request("DELETE", "/api/auth/me", {"password": password}, expected=204)
                    except Exception:
                        pass
            stop(process)

if __name__ == "__main__":
    main()
