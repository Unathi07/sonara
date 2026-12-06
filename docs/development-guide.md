# Development guide

These steps describe the current source configuration. Completing and verifying a clean setup is [#2](https://github.com/Unathi07/sonara/issues/2); the planning review did not execute the application.

## Requirements

- Git
- JDK 21 (confirm `java -version` and JAVA_HOME)
- Local PostgreSQL server reachable at localhost:5432
- Network access for the Maven Wrapper and dependencies

The POM currently declares Spring Boot 4.1.1. Verify dependency resolution before changing that version. The wrapper chooses its Maven version through `sonara/.mvn/wrapper/maven-wrapper.properties`.

## Clone

```sh
git clone https://github.com/Unathi07/sonara.git
cd sonara/sonara
```

The first `sonara` is the repository; the second is the Maven application directory containing `pom.xml`.

## Prepare PostgreSQL

Create an empty local development database named `sonara` using your PostgreSQL administration tool. The committed configuration uses the `postgres` role. Set `DB_PASSWORD` to that local role's password in your shell or IDE environment. Never commit the actual value.

PowerShell:

```powershell
$env:DB_PASSWORD = "<your-local-postgres-password>"
.\mvnw.cmd spring-boot:run
```

Linux/macOS:

```sh
export DB_PASSWORD='<your-local-postgres-password>'
sh mvnw spring-boot:run
```

Use a disposable development database. Hibernate currently updates its schema automatically. There is no .env loader configured: a .env file alone will not set the application's environment.

## Manual walkthrough

Open the root `songs.http` in an HTTP-capable IDE, or call the API with an HTTP client. Create a song, capture its returned ID, then use that ID for get/update/delete; the file's hard-coded IDs are examples. Confirm persisted data after restarting.

## Tests

From the Maven directory, with the development database environment configured:

```powershell
.\mvnw.cmd test
```

Or:

```sh
sh mvnw test
```

Only a generated Spring context-load test exists today. It uses the application configuration and can require a reachable database; it does not prove song CRUD works. Isolated integration tests and CI are tracked in [#4](https://github.com/Unathi07/sonara/issues/4).

## Common blockers

- **Java mismatch:** check JAVA_HOME and that the running JDK is 21.
- **Dependency resolution:** capture the Maven error and verify the declared version/repositories.
- **Database connection refused:** start PostgreSQL; check port and database name.
- **Password authentication failed:** set DB_PASSWORD in the same shell/IDE process that launches Java.
- **Port 8080 unavailable:** stop the conflicting process or use a temporary SERVER_PORT environment value.
- **Cannot open the app on a phone:** this repository has an API, no public/mobile UI yet. Planning and code review can happen through chat and GitHub; a browser-accessible app requires the frontend and deployment work.

Record the exact commands, results and unresolved limitations in the setup issue.
