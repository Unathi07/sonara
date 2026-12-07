# Testing explained

AccountSecurityTests exercises actual sessions/CSRF and two-user access rules. Behavior tests now supply a test-only account and CSRF; migration tests also verify V2 and explicit legacy assignment. The real-server script verifies auth/cookie flags, another user's denial and login again after restart.

## Run the tests

From the Maven application directory (`sonara/` inside the repository), with JDK 21 and Docker running:

```sh
sh mvnw -B verify
```

Windows PowerShell: `.\mvnw.cmd -B verify`.

No `.env`, database password or running Compose database is required for these tests. The first run downloads Maven/dependencies and the PostgreSQL image. Docker is required for the database tests: they fail instead of silently skipping checks or connecting elsewhere when Docker is unavailable.

## How the database stays separate

`PostgresTestConfiguration` creates a PostgreSQL 17 container named internally by Testcontainers, with a `sonara_test` database, generated credentials and a random host port. It does not mount the developer's Compose volume, and reuse is disabled.

`@ServiceConnection` tells Spring to use that container's JDBC connection ahead of database properties from `.env`, the shell or the test profile. The test profile has deliberately unusable fallback credentials/URL so forgetting the container configuration does not select a developer database. The connection test verifies that the real JDBC connection uses the container's database and mapped port.

All database test classes extend PostgresIntegrationTest. This supplies the test profile, MockMvc and shared configuration. Spring can cache the application context and container across these classes. Spring starts the container before the application beans and stops it after those beans are destroyed; it is not stopped prematurely between test classes.

Validation tests use transaction rollback. The committed API tests have no outer test transaction: each API operation must commit before a separate SQL query checks it. They delete test rows before and after each test. These tests run sequentially; do not enable parallel database execution without providing separate schemas or instances.

## What each file does

| File | Purpose |
| --- | --- |
| `sonara/pom.xml` | Test-only Spring Boot/Testcontainers dependencies; existing BOM manages compatible versions |
| `support/PostgresTestConfiguration.java` | Temporary PostgreSQL bean and automatic connection |
| `support/PostgresIntegrationTest.java` | Shared integration-test annotations and configuration |
| `src/test/resources/application-test.properties` | Test-only schema lifecycle and unusable fallback connection |
| `SonaraApplicationTests.java` | Prove the application is connected to the test container |
| `SongValidationTests.java` | Existing input/ID/error checks, now on isolated PostgreSQL |
| `SongApiTests.java` | Empty/multiple-song lists, committed CRUD, unrelated-record preservation and failed-operation checks |
| `SongApiErrorTests.java` | Simulated unexpected service failure returns a generic 500 without internal details |
| `SongSearchTests.java` | Literal title/artist matching, genre filters, stable pagination and query validation |
| `PlaylistApiTests.java` | Committed playlist/membership CRUD, date/JSON rules, covers, order/limits, deletion safety and concurrent appends/duplicates |

Java test paths above are under `sonara/src/test/java/com/sonara/` unless explicitly stated. Playlist tests clean membership rows before playlist/song rows. Test classes are sequential; the dedicated concurrency case starts two requests against one playlist and verifies their committed result.

## Example: prove an update was saved

A test creates a fictional song through POST, captures its generated ID, sends PUT with a new title/artist/genre/duration, and then reads the row with JdbcTemplate. The SQL query checks all edited fields in PostgreSQL. The test then fetches the song again through GET, deletes it, and checks both the database and the missing-song response.

This catches problems that checking only an HTTP status or a Java object could miss, such as reporting success without persisting the edit.

## GitHub Actions

The workflow is `.github/workflows/developer-setup.yml` and appears as **Tests and developer setup** in GitHub.

1. **Isolated PostgreSQL tests:** install Java 21, restore Maven caches, run Maven verify with Testcontainers and upload test reports. The job intentionally supplies unusable SPRING_DATASOURCE_* values and does not create `.env`; passing proves that container connection details take priority. Only Maven's initial distribution download is retried. A failed test suite is not retried automatically.
2. **Compose startup and restart persistence:** after tests succeed, download the exact tested jar, create disposable `.env` settings, start a separate Compose database, and run the real-server walkthrough. That script checks valid and invalid requests and data persistence after app restart/container recreation. Cleanup removes only this CI run's Compose volume.

The second job uses the tested jar instead of building a different copy. Reports and application walkthrough logs are downloadable from the run's Artifacts section for seven days; the jar is retained for one day. Review the job logs if dependency/image downloads fail before tests start. Application behavior is checked on Java 21/Linux; Windows commands are documented but not runtime-tested in CI.

For the Compose walkthrough on your own machine, follow the separate setup steps in the development guide and use a disposable development database. Its persistence checks deliberately recreate the Compose database container while retaining its volume; they are separate from the isolated Maven test suite.

The playlist feature extends the real-server script with collection creation, append/reorder, duplicate rejection, referenced-song deletion protection, restart persistence for details/order, membership removal/compaction and collection deletion that preserves catalogue songs. See [Playlists](playlists.md) for the code walkthrough and contract. Current branch results are recorded in the feature PR; the older verified run below records the earlier baseline.

## Verified result

Playlist feature [run 47838966646](https://github.com/Unathi07/sonara/actions/runs/47838966646) passed on commit `535682c8ff4a9d166e1b76e7994053b25dec1f26`: 131 tests, zero failures/errors/skips, including 43 playlist cases. The second job passed real-server song/playlist behavior and preserved collection details and membership order across application restart/database-container recreation. This includes duplicate rejection, referenced-song protection and collection deletion preserving songs. Local Docker was unavailable; local Windows Maven attempts encountered cache/filesystem access errors, so no Windows runtime success is claimed. The earlier baseline follows for history.

[GitHub Actions run](https://github.com/Unathi07/sonara/actions/runs/47720809177) passed on Java 21 / Ubuntu:

- `sh mvnw -B -ntp verify`: 73 tests, zero failures, errors or skips (65 validation, six committed API, one isolated-connection and one safe-500 case).
- Test job used no `.env` or Compose database and deliberately unusable environment datasource values; the service connection selected temporary PostgreSQL successfully.
- The second job downloaded the tested jar and passed real-server CRUD, invalid-update preservation, ID rejection, repeat-delete 404 and restart persistence checks.
- Test reports, the tested jar and walkthrough logs were uploaded; the Compose database and volume were cleaned up.

Local YAML/XML parsing, manual JSON-example parsing, dependency-scope checks, diff checks and Python compilation also passed. The editing workspace has a Java 21 runtime without a compiler and no Docker, so runtime verification used GitHub Actions. Windows commands have not been runtime-tested.
