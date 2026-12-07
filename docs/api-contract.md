# Song API

Base URL for local development: `http://localhost:8080`. All song endpoints now require a session account and operate only on its personal library. Writes require CSRF. See [Accounts](accounts.md) and auth.http first; other owners' IDs return 404.

| Method | Path | Success | Missing song |
| --- | --- | --- | --- |
| GET | `/api/songs` | 200 with a paginated JSON array and count headers | Not applicable |
| GET | `/api/songs/{id}` | 200 with the song | 404 with an API error |
| POST | `/api/songs` | 201 with the saved song and generated ID | Not applicable |
| PUT | `/api/songs/{id}` | 200 with the updated song; ID unchanged | 404 with an API error |
| DELETE | `/api/songs/{id}` | 204 with no response body | 404 with an API error |

## Create and update requests

```json
{
  "title": "Fictional Demo",
  "artist": "Demo Artist",
  "genre": "Soul",
  "durationSeconds": 180
}
```

| Field | Rules |
| --- | --- |
| title | Required; nonblank text; at most 255 characters |
| artist | Required; nonblank text; at most 255 characters |
| genre | Optional text; at most 255 characters; omitted or null is allowed |
| durationSeconds | Required positive JSON integer, from 1 through 2147483647 |
| id | Response field only; including it in a request, even null, returns 400 |

Unknown request fields return 400 to catch misspellings. Fractional, quoted, boolean and out-of-range durations are rejected instead of being coerced. Values are stored as supplied; names are not automatically trimmed. An empty genre is allowed.

PUT replaces all four editable fields, so title, artist and durationSeconds are still required. Omitting genre on PUT clears it. PATCH is not implemented. Invalid input returns 400 before any database change, including when the target song ID does not exist. GET/PUT/DELETE of a valid numeric but absent ID return 404; a malformed or out-of-range ID returns 400.

Responses include the generated `id`, title, artist, genre and durationSeconds. POST does not currently include a Location header. Existing records are not rewritten or retrospectively validated by this change; updates must satisfy the new request rules. These text limits fit the current JPA string columns, so no schema migration is required.

## Errors

Errors handled by the API use the same JSON structure:

```json
{
  "status": 400,
  "message": "Invalid song details",
  "errors": {
    "title": "Title must not be blank",
    "durationSeconds": "Duration must be greater than zero"
  }
}
```

The errors object contains actionable messages keyed by field. It is empty for errors that do not belong to an individual validated field. Malformed JSON, missing bodies, invalid types, submitted IDs and unknown fields return 400 with guidance about the accepted request shape. Numeric conversion failures have a message keyed by the parameter (`id`, `page` or `size`).

A missing song returns:

```json
{
  "status": 404,
  "message": "Song with ID 123 was not found",
  "errors": {}
}
```

Deleting an existing unreferenced song returns 204; deleting it again returns 404. A song still in a playlist returns 409 and remains intact; remove its memberships first. Unsupported HTTP methods return 405 in the shared error format and retain the Allow header. Unexpected server failures return a generic 500 message; exception messages and stack traces are not sent to clients.

## Verification and remaining work

`SongValidationTests` exercises valid create/update, invalid input on both endpoints, ID protection, missing-song behaviour, deletion, malformed path IDs and the shared error contract against Testcontainers PostgreSQL. Validation tests roll back their changes. SongApiTests separately verifies committed CRUD operations, empty/multiple-song lists, unchanged unrelated records and failed-update preservation using SQL, with cleanup before and after each test. The setup walkthrough also checks invalid updates and ID rejection through the running HTTP server, then verifies persistence after restart.

Run `sh mvnw -B verify` from the Maven application directory with Docker running. The test database is created automatically; no `.env` or Compose database is needed. Use `.\mvnw.cmd -B verify` on Windows. The root `songs.http` provides manual examples; use IDs returned by your own create requests for successful read/update/delete calls.

See [Testing explained](testing.md) for isolation, CI reports and the separate Compose walkthrough. Playlist endpoints and their complete contract are documented in [Playlists](playlists.md). Session authentication and ownership (#9) are implemented on this branch; see [Accounts](accounts.md).

## Catalogue search and pagination

`GET /api/songs?q=night&genre=Soul&page=0&size=20`

- `q`: case-insensitive literal substring of title OR artist. `%`, `_` and `!` are literal characters, not wildcards. The complete text is matched; it is not split into words.
- `genre`: case-insensitive exact match after trimming stored and requested genre whitespace. Combines with `q` using AND. Null genres do not match a nonblank filter.
- Both filters are optional, trimmed, and limited to 255 characters after trimming. Blank filters are ignored. Matching follows PostgreSQL's lower-case rules for stored text; no accent folding is performed.
- `page`: zero-based integer, default 0, supported range 0-1000000.
- `size`: integer, default 20, supported range 1-100. Empty pagination values use defaults; malformed, fractional, overflowing or out-of-range values return 400 using the shared error structure.
- Results are always ordered by unique `id` ascending. The endpoint does not accept client-selected sorting. Pagination is deterministic for an unchanged catalogue; concurrent inserts/deletes can change later pages.
- The body remains an array of song objects. Existing clients must now request additional pages when their catalogue exceeds 20 songs.
- Response headers: `X-Total-Count` (all matching songs), `X-Total-Pages`, `X-Page` (requested index), and `X-Page-Size` (requested size). No matches have total pages 0. A page beyond the final result returns 200 with `[]` and the matching totals.

No schema change is required. Filtering and pagination run in PostgreSQL, rather than loading the full catalogue into Java. Leading-substring matching can scan a large catalogue; search indexing can be considered when measurements justify it.

`SongSearchTests` covers combined title/artist/genre matching, literal wildcards, blank/overlong filters, defaults and limits, stable duplicate-name ordering, empty results and invalid numeric input against isolated PostgreSQL.
