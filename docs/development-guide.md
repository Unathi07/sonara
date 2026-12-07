# Development guide

First run auth.http to register/sign in and refresh the CSRF token. Song/playlist APIs now require an account and operate only on that person's library. See [Accounts](accounts.md) for cookies, legacy ownership and deletion.

Database tables are managed by Flyway and then validated by Hibernate. Empty databases migrate automatically; a populated pre-migration database requires a backup and the explicit supported-schema adoption in [Migrations](migrations.md). Do not delete a database or enable Hibernate update to bypass a migration error.

These instructions are for developers running their own local copy. People using the future deployed Sonara website or app will not install Java, Docker or PostgreSQL.

## Requirements

- Git
- JDK 21: check both `java -version` and `JAVA_HOME`; the Maven Wrapper uses JAVA_HOME when set
- Docker Desktop running, or Docker Engine with Compose v2 supporting `up --wait`
- Network access for the Maven Wrapper, dependencies and PostgreSQL image

You do not need to install PostgreSQL separately or create the database manually. Docker Compose handles both. The Maven Wrapper supplies Maven; Spring Boot remains at the existing version, 4.1.1.

## First startup

```sh
git clone https://github.com/Unathi07/sonara.git
cd sonara/sonara
```

The first `sonara` is the repository; the second contains `pom.xml` and `compose.yaml`. Run all commands below from this second directory, including when launching the app from an IDE.

Copy the settings template once:

```sh
cp .env.example .env
```

In PowerShell, use `Copy-Item .env.example .env` instead. Open `.env` and replace the DB_PASSWORD placeholder with a long alphanumeric local password before starting the database. Keep this file out of Git; `.gitignore` already excludes it.

Both Compose and Spring read `.env`. It must use plain, unquoted `KEY=value` lines. Avoid quotes, dollar signs, backslashes, inline comments and `export` statements, because Compose and Java properties have different escaping rules. Normal shell/IDE environment values override the file: remove old DB_* overrides if you want to use the template values.

```sh
docker compose up -d --wait db
sh mvnw spring-boot:run
```

On Windows, replace `sh mvnw spring-boot:run` with `.\mvnw.cmd spring-boot:run`.

Compose creates the `sonara` database, sets the configured role/password and waits for PostgreSQL's readiness check. Spring connects using the same file and creates/updates the song table through Hibernate. Database migrations remain future work; use a disposable development database.

Call `http://localhost:8080/api/songs` with an HTTP client. An empty database returns `[]`. The app currently serves an API; the web interface is planned.

## Settings

| Setting | Default / purpose |
| --- | --- |
| DB_PASSWORD | Required; choose locally in `.env` |
| DB_NAME | `sonara` |
| DB_USER | `postgres` |
| DB_PORT | `5432`; change in `.env` if the host port is occupied |
| DB_HOST | App defaults to `localhost`; normally leave unset for Compose |

The database port is published only on `127.0.0.1`. Data lives in the Compose project's `postgres_data` volume, independently of its container. PostgreSQL is kept on major version 17; the image tag receives patch updates.

PostgreSQL applies the initial role, password and database name only when creating an empty data volume. Editing these settings after first startup does not modify an existing database. Restore the original settings, or deliberately reset a disposable database as described below.

## Stop and restart

Stop Sonara with Ctrl+C, then:

```sh
docker compose down
```

This removes the database container and network while keeping song data. To resume, run the same database and app startup commands; do not overwrite `.env`.

### Optional: reset disposable data

**This deletes every local song stored in this Compose database.** Use only when you deliberately want a fresh development database. Stop Sonara first:

```sh
docker compose down --volumes
docker compose up -d --wait db
```

The new database uses the current `.env` settings. Normal shutdown does not need `--volumes`.

## Verify the setup

With Docker running, build and run the isolated Java test suite:

```sh
sh mvnw -B verify
```

PowerShell: `.\mvnw.cmd -B verify`. You do not need `.env`, a separately installed PostgreSQL, or a running Compose database for this command. Testcontainers creates its own PostgreSQL 17 instance on a random host port. The shared test configuration supplies its connection directly, overriding development and environment database settings. Tests fail if Docker is unavailable; they never fall back to a personal database.

Existing validation tests roll back their data. SongApiTests runs without a surrounding test transaction, checks committed data using SQL, and clears its isolated test table before and after each test. The shared container stops when the Spring test context closes; it has no reusable development volume.

See [Testing explained](testing.md) for the files, examples and CI jobs. Maven writes test results to `target/surefire-reports/`.

For the separate developer-setup walkthrough, first prepare `.env` and start the disposable Compose database as above. With Python 3 installed:

```sh
python3 ../scripts/verify_setup.py
```

Windows: `py -3 ../scripts/verify_setup.py`. The script launches the built jar on port 18080, creates a fictional song, verifies list/get/update, checks invalid-update and submitted-ID rejection, stops the app, removes and recreates the database container without removing its volume, restarts the app, verifies the song persisted, deletes it, and checks that repeating the delete returns 404. It requires unset DB_* shell variables so it checks `.env` loading directly. Run it only with a disposable local database and no other Sonara process: it restarts the database container. It leaves the database running and writes application logs to `target/setup-smoke.log`.

The **Tests and developer setup** workflow first runs the isolated Java tests with no `.env` or Compose database. It then downloads the tested jar into a separate job and runs the Compose walkthrough. CI removes that job's own database volume at the end. Test reports and walkthrough logs are saved as downloadable artifacts for seven days.

For manual requests, open the repository's `songs.http` in an HTTP-capable IDE. Set the file's songId variable to the ID returned by your create request before running its get/update/delete examples.

## Troubleshooting

- **Docker not running / missing Compose:** start Docker Desktop, or check Engine access and `docker compose version`.
- **Java release 21 not supported:** point JAVA_HOME at a JDK 21 installation; check `sh mvnw -version` (Windows: `.\mvnw.cmd -version`).
- **Dependency download fails:** check network/proxy settings and capture the Maven error before changing dependency versions.
- **Port 5432 occupied:** change DB_PORT in `.env`, then run `docker compose up -d --wait db` again. Restart Sonara to read the new value.
- **Database not ready:** run `docker compose ps` and `docker compose logs db`. The startup command waits for readiness and fails if it times out.
- **Connection refused:** run from the Maven directory, check Compose is healthy and remove stale DB_HOST/DB_PORT shell or IDE overrides.
- **Password authentication failed:** check `.env` and stale DB_PASSWORD overrides. If you changed the password after first startup, the existing volume still uses the original one.
- **Port 8080 occupied:** stop the conflicting app or set SERVER_PORT in the launching shell/IDE. The smoke check independently uses 18080.
- **Root URL returns 404:** the current API endpoint is `/api/songs`; the website is not implemented yet.
- **Phone cannot open localhost:** localhost refers to the device running the app. This development setup does not publish a public site; GitHub planning/review still works from your phone.

Do not share `.env` or resolved `docker compose config` output, which can contain your password. Record exact commands and results in [setup issue #2](https://github.com/Unathi07/sonara/issues/2).
