"""Exercise a built Sonara against a disposable Compose database (Python 3).

Run from sonara/ after `docker compose up -d --wait db` and `sh mvnw verify`.
This restarts the app and recreates the database container, preserving its volume.
It creates/removes fictional songs and a playlist. Never point it at a shared database.
"""

import json
import os
from pathlib import Path
import subprocess
import time
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen
from uuid import uuid4


BASE_URL = "http://127.0.0.1:18080/api/songs"


def request(method, path="", payload=None, expected=200, resource="songs"):
    data = None if payload is None else json.dumps(payload).encode()
    req = Request(BASE_URL.removesuffix("songs") + resource + path, data=data, method=method,
                  headers={"Content-Type": "application/json"})
    try:
        response = urlopen(req, timeout=5)
    except HTTPError as error:
        response = error
    with response:
        body = response.read()
        if response.code != expected:
            raise AssertionError(f"{method} {path}: expected {expected}, got {response.code}: {body!r}")
        return json.loads(body) if body else None


def start(log):
    process = subprocess.Popen(
        ["java", "-jar", "target/sonara-0.0.1-SNAPSHOT.jar", "--server.port=18080"],
        stdout=log, stderr=subprocess.STDOUT,
    )
    deadline = time.monotonic() + 90
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise RuntimeError("Sonara exited during startup; see target/setup-smoke.log")
        try:
            request("GET")
            return process
        except (URLError, TimeoutError, AssertionError):
            time.sleep(0.5)
    stop(process)
    raise RuntimeError("Sonara did not become ready within 90 seconds")


def stop(process):
    if process is not None and process.poll() is None:
        process.terminate()
        try:
            process.wait(timeout=20)
        except subprocess.TimeoutExpired:
            process.kill()
            process.wait()


def main():
    # Prove that the application reads .env itself, rather than shell exports.
    if not Path(".env").is_file():
        raise RuntimeError("Prepare .env in the Maven application directory first")
    for key in ("DB_PASSWORD", "DB_NAME", "DB_USER", "DB_PORT", "DB_HOST"):
        if key in os.environ:
            raise RuntimeError(f"Unset {key} to verify the documented .env setup")
    try:
        urlopen(BASE_URL, timeout=1)
    except URLError:
        pass
    else:
        raise RuntimeError("Port 18080 already has an app; stop it before this check")
    process = None
    song_id = None
    extra_song_id = None
    playlist_id = None
    with Path("target/setup-smoke.log").open("w") as log:
        try:
            process = start(log)
            song = {"title": f"Setup demo {uuid4().hex}", "artist": "Fictional Artist",
                    "genre": "Demo", "durationSeconds": 180}
            created = request("POST", payload=song, expected=201)
            song_id = created["id"]
            assert {key: created[key] for key in song} == song
            assert request("GET", f"/{song_id}") == created
            assert any(item["id"] == song_id for item in request("GET", "?q=" + song["title"].replace(" ", "%20")))
            invalid = dict(song, title=" ", durationSeconds=0)
            error = request("PUT", f"/{song_id}", invalid, expected=400)
            assert error["status"] == 400 and "title" in error["errors"]
            assert request("GET", f"/{song_id}") == created
            request("POST", payload=dict(song, id=song_id), expected=400)
            request("PUT", f"/{song_id}", dict(song, id=song_id), expected=400)
            print("PASS: invalid updates leave data intact; client-supplied IDs rejected", flush=True)
            song["title"] += " updated"
            updated = request("PUT", f"/{song_id}", song)
            assert {key: updated[key] for key in song} == song
            assert request("GET", f"/{song_id}") == updated
            print("PASS: create, list, read and update", flush=True)
            extra_song_id = request("POST", payload=dict(song, title="Second fictional demo"), expected=201)["id"]
            collection = request("POST", payload={"name": "Setup soundtrack", "context": "Fictional demo",
                                 "startsOn": "2026-01-01", "endsOn": "2026-01-31",
                                 "coverPreset": "SAGE_LINES"}, expected=201, resource="playlists")
            playlist_id = collection["id"]
            collection_path = f"/{playlist_id}"
            for item in (song_id, extra_song_id):
                request("POST", collection_path + "/songs", {"songId": item}, expected=201, resource="playlists")
            request("POST", collection_path + "/songs", {"songId": song_id}, expected=409, resource="playlists")
            request("DELETE", f"/{song_id}", expected=409)
            ordered = request("PUT", collection_path + "/songs/order", {"songIds": [extra_song_id, song_id]}, resource="playlists")
            assert [item["song"]["id"] for item in ordered["songs"]] == [extra_song_id, song_id]
            request("PUT", collection_path + "/songs/order", {"songIds": [song_id]}, expected=400, resource="playlists")
            assert request("GET", collection_path, resource="playlists") == ordered
            print("PASS: playlist create, append, reorder, duplicate and deletion protection", flush=True)
            stop(process)
            process = None
            subprocess.run(["docker", "compose", "down"], check=True)
            subprocess.run(["docker", "compose", "up", "-d", "--wait", "db"], check=True)
            process = start(log)
            assert request("GET", f"/{song_id}") == updated
            assert request("GET", collection_path, resource="playlists") == ordered
            print("PASS: songs, playlist details and order survive app restart and database container recreation", flush=True)
            request("DELETE", collection_path + f"/songs/{extra_song_id}", expected=204, resource="playlists")
            remaining = request("GET", collection_path, resource="playlists")["songs"]
            assert len(remaining) == 1 and remaining[0]["position"] == 0 and remaining[0]["song"]["id"] == song_id
            request("DELETE", collection_path, expected=204, resource="playlists")
            request("GET", collection_path, expected=404, resource="playlists")
            playlist_id = None
            assert request("GET", f"/{song_id}") == updated
            request("GET", f"/{extra_song_id}")
            request("DELETE", f"/{extra_song_id}", expected=204)
            extra_song_id = None
            print("PASS: removing/deleting playlist keeps catalogue songs", flush=True)
            request("DELETE", f"/{song_id}", expected=204)
            request("GET", f"/{song_id}", expected=404)
            error = request("DELETE", f"/{song_id}", expected=404)
            assert error["status"] == 404 and "trace" not in error
            assert all(item["id"] != song_id for item in request("GET"))
            song_id = None
            print("PASS: delete and missing-song response", flush=True)
        finally:
            if process is not None and process.poll() is None:
                if playlist_id is not None:
                    try:
                        request("DELETE", f"/{playlist_id}", expected=204, resource="playlists")
                    except Exception:
                        pass
                for item in (song_id, extra_song_id):
                    if item is not None:
                        try:
                            request("DELETE", f"/{item}", expected=204)
                        except Exception:
                            pass
            stop(process)


if __name__ == "__main__":
    main()
