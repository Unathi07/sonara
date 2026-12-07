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

## Planned data model (not implemented)

Playlist foundations are implemented and verified in PR #28, pending review/merge. They add:

| Table | Columns / constraints |
| --- | --- |
| `playlist` | Identity ID; required name (120); optional context (500), starts_on/ends_on; required cover_preset (32) |
| `playlist_song` | Identity membership ID; required playlist/song foreign keys and zero-based position; unique `(playlist_id,song_id)`; index `(playlist_id,position)` |

The membership relationships do not cascade deletion to songs. Playlist mutations lock their playlist row; appends/removals/reorders keep contiguous positions. Positions are indexed but not unique so swapping order does not create transient uniqueness conflicts. Direct song deletion is rejected with 409 while memberships exist. API limits/details and schema reasoning are in [Playlists](playlists.md). Existing song rows/columns are preserved; the supported development schema will be baselined by #11.

The following ownership/journal domains remain planned:

| Domain | Planned purpose / rule |
| --- | --- |
| User / library ownership | Authentication-derived ownership; migration policy for existing catalogue data |
| Playlist / membership | Owned life soundtracks, optional context/date period, explicit song position and duplicate policy |
| JournalEntry | Owner, song reference, its own entry ID/date, optional rating/note and audit timestamps; multiple entries per user/song are allowed |
| Personal Tag / entry membership | Owner-defined names and many-to-many entry tags; distinct from song genre; documented normalisation/duplicate policy |
| ListenLaterItem | Private unresolved recommendation or validated user-pasted Spotify link; not a complete Song until required metadata is resolved |
| SpotifyConnection / ExportAttempt | Optional per-owner credentials/progress and remote playlist/match identifiers, separate from private journal text |

Do not place a unique constraint on user/song for journal entries; repeated dated reflections are part of the approved product. Editing an entry must not overwrite another entry's note/rating. Personal tag uniqueness is per owner, and membership constraints prevent duplicate tag attachment.

Introduce versioned migrations in #11 against the supported song/playlist schema, before #9 account/ownership migrations and #16 journal tables. Define data preservation, ownership assignment and deletion policies explicitly. Verify fresh installs/upgrades on isolated PostgreSQL. Release-wide browser/accessibility/performance checks are in #24, after the journal UI exists; they are not a dependency of migration foundations.

Actual constraints, indexes and API contracts are added with each implementation PR. This planning update does not change the runtime schema or stored data.
