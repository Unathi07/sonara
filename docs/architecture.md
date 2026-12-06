# Architecture

## Current application

A single Spring Boot application exposes a REST API. Requests go to `SongController`, which delegates to `SongService`. The service uses `SongRepository` (a Spring Data JPA repository) to persist `Song` entities in PostgreSQL.

| Component | Location | Responsibility |
| --- | --- | --- |
| Application | sonara/src/main/java/com/sonara/SonaraApplication.java | Spring Boot entry point |
| Controller | sonara/src/main/java/com/sonara/controllers/SongController.java | HTTP routes, create/empty/not-found responses |
| Service | sonara/src/main/java/com/sonara/services/SongService.java | Song operations and update field mapping |
| Entity | sonara/src/main/java/com/sonara/models/Song.java | Persisted song metadata |
| Repository | sonara/src/main/java/com/sonara/models/SongRepository.java | JPA persistence |
| Configuration | sonara/src/main/resources/application.properties | Database connection, schema update and SQL logging |

There is currently no frontend, account model, playlist model, request DTO layer or shared exception handler.

## Decisions still to make

- Sprint 1: validation rules, DTOs, common errors, missing-delete semantics and test database strategy.
- Sprint 2: search matching, pagination contract and ordered playlist membership.
- Sprint 3: choose a small frontend stack after agreeing the first screens.
- Sprint 4: authentication method and ownership of the catalogue versus personal library.
- Sprint 5: migration tool and upgrade path for existing development data.
- Sprint 6: hosting, operational configuration and costs.

Keep controllers focused on HTTP, services on behaviour, repositories on storage. Record decisions when implementation issues start rather than presenting future components as already built.
