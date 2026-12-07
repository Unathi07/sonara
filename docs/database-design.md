# Database design

Flyway V2 adds app_user (identity ID, normalized unique email, BCrypt hash, created_at), owner foreign keys on songs/playlists/memberships, indexes and composite ownership constraints. Legacy owner-NULL records remain intact and inaccessible until explicit assignment. See [Accounts](accounts.md).

## Current schema from source

`Song` is a JPA entity without an explicit table name. Its default table mapping is `song`, exercised by the passing PostgreSQL integration suite. Request validation lives in SongRequest; those API constraints are separate from the current entity mapping.

| Java field | Java type | Source mapping |
| --- | --- | --- |
| id | Long | Primary key; GenerationType.IDENTITY |
| title | String | No explicit validation/nullability/length constraint |
| artist | String | No explicit validation/nullability/length constraint |
| genre | String | No explicit validation/nullability/length constraint |
| durationSeconds | Integer | No explicit positive/nullability constraint |

Development defaults are PostgreSQL on localhost:5432, database sonara and user postgres; the datasource reads configurable DB_HOST/DB_PORT/DB_NAME/DB_USER and required DB_PASSWORD, with optional local .env settings. Tests receive a separate Testcontainers service connection and test-only schema lifecycle.

The application now uses Flyway V1 for the supported song/playlist schema and `spring.jpa.hibernate.ddl-auto=validate`. Existing unmanaged databases require explicit verified adoption; see [Migrations](migrations.md). SQL logging is enabled in the current development configuration.

## Playlist schema and future journal domains

Playlist foundations are implemented, verified and merged in PR #28. They add:

| Table | Columns / constraints |
| --- | --- |
| `playlist` | Identity ID; required name (120); optional context (500), starts_on/ends_on; required cover_preset (32) |
| `playlist_song` | Identity membership ID; required playlist/song foreign keys and zero-based position; unique `(playlist_id,song_id)`; index `(playlist_id,position)` |

The membership relationships do not cascade deletion to songs. Playlist mutations lock their playlist row; appends/removals/reorders keep contiguous positions. Positions are indexed but not unique so swapping order does not create transient uniqueness conflicts. Direct song deletion is rejected with 409 while memberships exist. API limits/details and schema reasoning are in [Playlists](playlists.md). Existing song rows/columns are preserved; the supported development schema will be baselined by #11.

The following journal domains remain planned:

| Domain | Planned purpose / rule |
| --- | --- |
| JournalEntry | Owner, song reference, its own entry ID/date, optional rating/note and audit timestamps; multiple entries per user/song are allowed |
| Personal Tag / entry membership | Owner-defined names and many-to-many entry tags; distinct from song genre; documented normalisation/duplicate policy |
| ListenLaterItem | Private unresolved recommendation or validated user-pasted Spotify link; not a complete Song until required metadata is resolved |
| SpotifyConnection / ExportAttempt | Optional per-owner credentials/progress and remote playlist/match identifiers, separate from private journal text |

Do not place a unique constraint on user/song for journal entries; repeated dated reflections are part of the approved product. Editing an entry must not overwrite another entry's note/rating. Personal tag uniqueness is per owner, and membership constraints prevent duplicate tag attachment.

Flyway V1/V2 manage the supported catalogue/playlist/account schema; Hibernate validates it. Future journal/tag/inbox tables require new migrations, explicit account deletion policy and isolated PostgreSQL upgrade checks. Release-wide browser/accessibility checks remain in #24. No deployment or developer database migration is implied.

Actual constraints, indexes and API contracts are added with each implementation PR. This planning update does not change the runtime schema or stored data.
