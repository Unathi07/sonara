# Database design

## Current schema from source

`Song` is a JPA entity without an explicit table name. Its default table mapping is `song`; inspect the actual database during the setup issue before treating generated DDL as verified.

| Java field | Java type | Source mapping |
| --- | --- | --- |
| id | Long | Primary key; GenerationType.IDENTITY |
| title | String | No explicit validation/nullability/length constraint |
| artist | String | No explicit validation/nullability/length constraint |
| genre | String | No explicit validation/nullability/length constraint |
| durationSeconds | Integer | No explicit positive/nullability constraint |

PostgreSQL connection: `jdbc:postgresql://localhost:5432/sonara`; username `postgres`; password from `DB_PASSWORD`.

The current application uses `spring.jpa.hibernate.ddl-auto=update`. No versioned migrations exist. SQL logging is enabled in the current development configuration.

## Planned changes

- Validate requests and add appropriate database constraints after auditing any existing data.
- Add playlists plus membership records with an explicit position and duplicate-song policy.
- Decide account/library ownership before introducing user IDs.
- Introduce versioned migrations with a documented baseline for existing databases before release.
- Use a disposable database for integration tests.

These are planning notes. No schema or stored data was changed by the organisation update.
