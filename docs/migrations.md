# Versioned database changes

Migration foundations are merged in PR #29 (135 tests and restart verification). V2 now adds accounts/ownership; existing rows stay unassigned until the operator-only assignment in [Accounts](accounts.md).

Sonara uses Flyway SQL migrations and Hibernate `ddl-auto=validate`. Flyway applies each numbered SQL file once and records its checksum; Hibernate checks the resulting tables instead of editing them. Never edit an applied migration: add the next version. Automatic clean/repair and automatic baseline-on-migrate are disabled.

## Fresh database

Follow the normal Docker/.env setup and start the app. V1 creates the song/playlist/membership schema and its constraints/index. No adoption flag is needed for an empty schema. Tests run the same migrations on disposable PostgreSQL; they no longer ask Hibernate to create/drop tables.

## Adopt an existing local database

Stop the app, make a PostgreSQL backup outside the repository and confirm it can be restored to a separate disposable database. Do not delete the database or its Docker volume to bypass an error. A rollback after a migration means restoring that backup with the matching earlier application version; there is no automatic down migration.

The supported unmanaged schema is exactly the three tables from merged PR #28: `song`, `playlist`, `playlist_song`. Column names/types/lengths/nullability/identity generation, primary keys, membership foreign keys and unique playlist/song membership are checked before adoption. Unknown tables, the saved artist-model schema, altered columns and missing constraints are rejected before any baseline is recorded. Already-managed databases follow Flyway history/checksum validation.

For that supported schema only, opt in for one startup from the Maven application directory:

```powershell
$env:SONARA_ADOPT_LEGACY = 'true'
.\mvnw.cmd spring-boot:run
# After stopping the app, remove the one-time flag:
Remove-Item Env:SONARA_ADOPT_LEGACY
```

macOS/Linux: `SONARA_ADOPT_LEGACY=true sh mvnw spring-boot:run`.

The guard verifies the schema, records baseline version 0, then applies V1. V1 uses `CREATE TABLE IF NOT EXISTS` and creates the ordering index if needed; existing rows, IDs, identity sequences and memberships stay in place. Subsequent normal starts do not require the flag. An unsupported schema requires an explicit reviewed conversion; do not force a higher baseline or enable Hibernate update to bypass it.

The artist work preserved on `local/artist-work-20261207` already explored Flyway, but its V2 changes Song to an artist relationship and drops the text artist column. That migration is not compatible with the currently supported API and is not copied into this baseline. The branch remains preserved for a separate integration decision.

## Verification and future changes

`DatabaseMigrationTests` checks fresh setup/restart, explicit existing-data adoption, unchanged fixture song/playlist/order values and continuing identity generation. It rejects unknown artist tables, incompatible columns and missing uniqueness before adoption. Each case uses a generated schema in Testcontainers PostgreSQL and drops only that test schema.

Account/ownership changes in #9 must be V2 or later. Existing unowned data must have a documented owner-assignment policy before it becomes accessible through authenticated endpoints. No developer database is changed by CI and no deployment is performed by this work.

Reference: [Spring Boot database initialization](https://docs.spring.io/spring-boot/how-to/data-initialization.html).
