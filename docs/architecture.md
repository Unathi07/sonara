# Architecture

## Current application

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

There is currently no frontend, account model or playlist model. Requests cannot supply entity IDs. Missing-song reads, updates and deletes throw SongNotFoundException and return a shared 404 response.

## Decisions still to make

- Sprint 1: broader test coverage and test database isolation strategy (#4); request rules and error behaviour are documented in the API contract.
- Sprint 2: search matching, pagination contract and ordered playlist membership.
- Sprint 3: choose a small frontend stack after agreeing the first screens.
- Sprint 4: authentication method and ownership of the catalogue versus personal library.
- Sprint 5: migration tool and upgrade path for existing development data.
- Sprint 6: hosting, operational configuration and costs.

Keep controllers focused on HTTP, services on behaviour, repositories on storage. Record decisions when implementation issues start rather than presenting future components as already built.
