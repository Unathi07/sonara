# Architecture

Accounts use Spring Security sessions, BCrypt and CSRF. Immutable authenticated account IDs scope every song/playlist operation; V2 adds owner columns and composite membership foreign keys. Legacy data stays unassigned until explicit offline assignment. See [Accounts](accounts.md).

## Current application

Flyway now owns schema creation/upgrades through numbered SQL under `src/main/resources/db/migration`. Hibernate validates after migrations. `DatabaseMigrations` refuses unknown unmanaged databases and requires an explicit, schema-checked adoption for the supported pre-Flyway song/playlist database. See [Migrations](migrations.md).

A single Spring Boot application exposes a REST API. Create/update requests are parsed into `SongRequest` and validated before `SongController` maps their editable fields to a `Song` and delegates to `SongService`. The service uses `SongRepository` (a Spring Data JPA repository) to persist `Song` entities in PostgreSQL.

| Component | Location | Responsibility |
| --- | --- | --- |
| Application | sonara/src/main/java/com/sonara/SonaraApplication.java | Spring Boot entry point |
| Controller | sonara/src/main/java/com/sonara/controllers/SongController.java | HTTP routes, @Valid request DTOs and editable-field mapping |
| Service | sonara/src/main/java/com/sonara/services/SongService.java | Song operations, transactional update/delete and missing-song exceptions |
| Request DTO | sonara/src/main/java/com/sonara/requests/SongRequest.java | Required names, text limits, optional genre and positive duration |
| Error handler | sonara/src/main/java/com/sonara/exceptions/ApiExceptionHandler.java | Shared ApiError responses for invalid input, missing songs and failures |
| JSON configuration | sonara/src/main/java/com/sonara/config/JsonConfig.java | Reject numeric and boolean values for text fields |
| Entity | sonara/src/main/java/com/sonara/models/Song.java | Persisted song metadata |
| Repository | sonara/src/main/java/com/sonara/models/SongRepository.java | JPA persistence |
| Configuration | sonara/src/main/resources/application.properties | Database connection, .env import, schema update and strict JSON settings |

The playlist feature in PR #28 adds `PlaylistController`, validated detail/membership/order request DTOs, transactional `PlaylistService`, playlist/membership repositories and explicit summary/detail response DTOs. `Playlist` stores collection details; `PlaylistSong` references a catalogue song and its position. Per-playlist row locks serialize mutations; database foreign keys and unique membership prevent dangling/duplicate references. Deleting a playlist removes membership only; deleting a referenced song returns 409. Three original SVG cover presets are bundled as static resources. See [Playlists](playlists.md) for the complete contract and code walkthrough.

There is currently no frontend or journal model; accounts and ownership are implemented on this branch. Requests cannot supply entity IDs. Missing-song reads, updates and deletes throw SongNotFoundException and return a shared 404 response. Playlist errors use the same response structure for 400/404/409 failures.

## Planned product and delivery decisions

- The approved product is a private music journal; its brand/screen requirements are in [design-brief.md](design-brief.md) and acceptance scope is in [product-plan.md](product-plan.md).
- Sprint 2: catalogue search/pagination and playlist foundations (#5/#6) are implemented.
- Sprint 3: Flyway migrations (#11) and session accounts/ownership (#9) are implemented. Release-wide checks remain in #24.
- Sprint 4: choose the frontend approach in #7 and build the responsive shell/library, account UI (#10) and life soundtracks (#8).
- Sprint 5: add owned dated entries (#16), personal tags (#19), timeline/search (#20) and quick capture (#25).
- Sprint 6: memories (#21), Listen later (#22) and access-gated Spotify export (#17).
- Sprint 7: verify the enabled release (#24), then prepare deployment/demo/docs (#12). Story cards (#23) are later.

Planned domains are Song/catalogue metadata, User/ownership, Playlist/ordered membership, JournalEntry, personal Tag/entry membership, ListenLaterItem and optional SpotifyConnection/ExportAttempt. Entry ratings and notes belong to the authenticated owner's dated entry, not a public Song entity. Multiple entries per user/song are valid. User-entered genre and personal tags are distinct.

A shared authenticated owner boundary applies to journal entries, tags, collections, inbox and external connections. Do not copy private text into unauthenticated catalogue responses, Spotify exports or routine analytics. Provider authorization/export is separate from core journaling and cannot be assumed available until its access gate is verified.

Keep controllers focused on HTTP, services on behaviour, repositories on storage. Record decisions when implementation issues start rather than presenting future components as already built.

## Test infrastructure

Database tests share a Spring-managed PostgreSQL Testcontainer through PostgresIntegrationTest and the test profile. Service connections override development datasource properties. Validation tests roll back data; committed API tests clean their isolated table before/after each test and verify stored fields using SQL. A standalone mocked-service test checks generic 500 responses. The GitHub workflow runs the suite before handing its tested jar to a separate Compose persistence job. Production application classes and schema are unchanged by this test infrastructure.
