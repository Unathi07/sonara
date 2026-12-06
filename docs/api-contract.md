# Current song API

Base URL for local development: `http://localhost:8080`. Source: `SongController` and `SongService`. Runtime responses have not been exercised during this planning review.

| Method | Path | Behaviour in source |
| --- | --- | --- |
| GET | /api/songs | Return all songs (200); no pagination |
| GET | /api/songs/{id} | Return song (200), or 404 when absent |
| POST | /api/songs | Save supplied song; return 201 with saved entity |
| PUT | /api/songs/{id} | Replace title, artist, genre and duration; 200 or 404 |
| DELETE | /api/songs/{id} | Delegate to repository; controller returns 204 on success |

Example create/update body:

```json
{
  "title": "Best Part",
  "artist": "Daniel Caesar",
  "genre": "R&B",
  "durationSeconds": 210
}
```

Responses serialize song metadata including the generated `id`. Source does not currently declare a Location header on creation.

## Current limitations

- No request DTOs, validation annotations or @Valid use.
- No explicitly implemented authentication/ownership.
- No standard error payload.
- Missing-delete behaviour is delegated to the repository and needs an explicit tested policy.
- No search, filters, pagination or playlists.
- `songs.http` is a manual example file, not an automated test suite. Its zero-duration example must be revisited when positive-duration validation is added.

## Planned contract updates

[#3](https://github.com/Unathi07/sonara/issues/3) defines request rules and errors. [#5](https://github.com/Unathi07/sonara/issues/5) defines search/pagination. [#6](https://github.com/Unathi07/sonara/issues/6) defines playlist endpoints. [#9](https://github.com/Unathi07/sonara/issues/9) defines authentication and ownership. Update this document alongside those implementations.
