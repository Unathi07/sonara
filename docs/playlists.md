# Playlist API and implementation walkthrough

Playlists are the backend foundation for Sonara's Life soundtracks. Each playlist belongs to the authenticated account and can reference only its songs. Session authentication/CSRF are required; see [Accounts](accounts.md) and auth.http. A collection has its own details and references catalogue songs. There is no playlist UI or private journal data in this change.

## Try the feature

Create two songs with the existing song API, then create a playlist:

```http
POST /api/playlists
Content-Type: application/json

{
  "name": "Late nights",
  "context": "Songs for quiet evenings",
  "startsOn": "2026-12-01",
  "endsOn": "2026-12-31",
  "coverPreset": "WARM_WAVES"
}
```

The server returns 201, a generated `id`, a Location header and an empty `songs` array. Use the returned playlist/song IDs rather than assuming they begin at 1.

| Method | Path | Request / result |
| --- | --- | --- |
| POST | `/api/playlists` | Create details; 201 with full playlist |
| GET | `/api/playlists?page=0&size=20` | 200 with metadata summaries and count headers |
| GET | `/api/playlists/{id}` | 200 with details and ordered song memberships |
| PUT | `/api/playlists/{id}` | Replace details; preserve membership; 200 |
| DELETE | `/api/playlists/{id}` | Delete collection and membership only; 204 |
| POST | `/api/playlists/{id}/songs` | `{"songId":12}` appends an existing song; 201 with full playlist |
| DELETE | `/api/playlists/{id}/songs/{songId}` | Remove membership and close the position gap; 204 |
| PUT | `/api/playlists/{id}/songs/order` | `{"songIds":[15,12]}` replaces the complete order; 200 with full playlist |

## Details and request rules

- `name` is required nonblank text, at most 120 characters before trimming. Duplicate playlist names are allowed; IDs distinguish collections.
- `context` is optional text, at most 500 characters before trimming. Names/context are stripped of surrounding whitespace; missing/null/blank context is stored as null.
- `startsOn` and `endsOn` are independent optional ISO calendar dates (`YYYY-MM-DD`). A missing endpoint represents an open period. If both exist, end must be on or after start. Equal dates are valid.
- `coverPreset` is optional; missing/null defaults to `WARM_WAVES`. Other accepted values are `LAVENDER_DUSK` and `SAGE_LINES`. Responses include a relative `coverUrl` pointing to an actual bundled original SVG. Preset names are case-sensitive; arbitrary URLs and uploads are not accepted.
- PUT replaces all details: name is required; omitted optional values clear the old values, and omitted cover resets to the default. It never replaces membership. PATCH is not implemented.
- Request IDs and counts must be whole JSON integers, not quoted/fractional/boolean values. Unknown fields and server-owned `id`/membership IDs return 400.
- List pagination follows the catalogue: default page 0/size 20, page 0–1000000 and size 1–100, ID ascending. Headers are `X-Total-Count`, `X-Total-Pages`, `X-Page`, `X-Page-Size`. The body is an array of summaries without `songs`; an out-of-range page returns `[]` with totals. Concurrent changes can affect later pages.
- Detail responses include up to 500 memberships. Each contains `membershipId`, zero-based `position`, and a nested `song` snapshot with ID/title/artist/genre/durationSeconds. List/detail shapes are deliberately different so listing collections does not load every song.

## Membership, ordering and deletion

A song can belong to many playlists but appears only once in any given playlist. Adding a duplicate returns 409. Each playlist holds at most 500 songs; appending beyond the limit returns 409. Appends go at the end. Removing a member compacts positions to 0, 1, 2, and so on. Removing an absent member returns 404, even if the song itself exists elsewhere.

Reordering requires every current song ID exactly once, in the desired order. Missing, extra or duplicate IDs return 400 without changing anything. An empty playlist accepts `{"songIds":[]}`. The membership IDs remain the same when songs move. Arrays are capped at 500; elements must be positive, non-null integer IDs.

Deleting a playlist removes only its membership rows and collection row. Catalogue songs remain available to other playlists and future journal entries. Deleting a catalogue song that still has memberships returns 409; remove its memberships first. The foreign key protects this rule even when requests race. There are no journal tables yet; no journal record is touched by playlist operations.

Missing playlists/songs return 404; invalid values/bodies return 400; duplicate/limit/data-integrity conflicts return 409. Errors use the shared `{status,message,errors}` shape without database details or traces. A valid but absent numeric path ID returns 404; malformed/overflowing IDs return 400. A reorder with IDs not matching the current membership returns 400 rather than looking up those unrelated songs.

## Follow one request through the code

Java paths below start at `sonara/src/main/java/com/sonara/`.

1. `controllers/PlaylistController.java` receives `POST /api/playlists/{id}/songs`. Spring converts JSON into `requests/PlaylistSongRequest.java`; `@Valid` rejects missing/nonpositive IDs before the service runs.
2. `services/PlaylistService.java` starts a transaction. `PlaylistRepository.findForUpdate` locks the existing playlist row, so two edits to that collection run one at a time. Different playlists use different locks.
3. The service loads the existing song and ordered memberships, rejects duplicates or a full playlist, then creates a `models/PlaylistSong.java` with the next position. It does not create or copy a catalogue song.
4. `models/PlaylistSongRepository.java` saves that membership. PostgreSQL enforces the foreign keys and unique `(playlist_id,song_id)` pair. The playlist/position index supports ordered reads; positions are maintained by the service under the playlist lock rather than a unique position constraint that would impede swaps.
5. `responses/PlaylistResponse.java` converts data into explicit response records, avoiding JPA back-references/proxy serialization. The transaction commits before the HTTP result is returned. Any failure rolls back the whole operation.

`models/Playlist.java` stores the collection's details. `requests/PlaylistRequest.java` defines editable fields. `requests/PlaylistOrderRequest.java` validates the proposed order. `models/CoverPreset.java` maps presets to the SVG files in `src/main/resources/static/covers/`.

`exceptions/PlaylistException.java` describes expected invalid/missing/conflicting operations. `ApiExceptionHandler.java` translates them into 400/404/409. The shared handler also maps database integrity conflicts to a safe 409. `SongService.deleteSong` flushes its delete inside the transaction so a referenced-song conflict is reported rather than dropping membership.

## Schema and verification

New tables are `playlist` (ID, name, context, starts_on, ends_on, cover_preset) and `playlist_song` (ID, playlist_id, song_id, position). Membership has non-null foreign keys, a unique playlist/song pair and an index on playlist/position. There is no cascade from membership to song and no change to existing song columns/data. Flyway V1/V2 manage the schema, followed by Hibernate validation. Legacy ownership follows the explicit policy in accounts.md. Do not treat this unauthenticated development schema updater as a deployment migration strategy.

`PlaylistApiTests` uses committed HTTP transactions and SQL checks on the suite's disposable PostgreSQL container. It covers CRUD, pagination, strict request validation, date rules, presets/assets, missing IDs, append/remove/reorder, membership IDs, duplicate/500-song limits, failed-operation preservation, deletion safety, and concurrent appends/duplicates. It removes membership before playlists/songs during test cleanup. The existing song tests remain part of the same Maven run.

`scripts/verify_setup.py` additionally exercises the running jar: create songs and a playlist, append/reorder, reject invalid/duplicate operations and referenced-song deletion, restart the app and recreate its database container while retaining the volume, verify details/order persisted, remove membership and delete the playlist while keeping songs.

Run `sh mvnw -B -ntp verify` with JDK 21/Docker from `sonara/`, or `.\mvnw.cmd -B -ntp verify` on Windows. No developer database is used by the Maven tests. See `docs/testing.md` for isolation and the separate disposable Compose walkthrough.

[Verification run](https://github.com/Unathi07/sonara/actions/runs/47838966646) passed on commit `535682c8ff4a9d166e1b76e7994053b25dec1f26`: 131 tests, zero failures/errors/skips (43 playlist cases and 88 existing cases), followed by the complete real-server Compose/restart walkthrough. Later documentation-only commits do not change that tested implementation. Local Docker was unavailable; Maven attempts in the Windows editing sandbox encountered cache/filesystem access errors. Java 21/Linux CI is the recorded runtime evidence; Windows runtime is not claimed verified.
