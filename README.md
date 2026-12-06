# Sonara 🎵

A Java music-library project by Unathi Makhubela. Sonara currently has a Spring Boot API for storing song metadata in PostgreSQL. Search, playlists and a mobile-friendly interface are planned extensions.

## Start here

- **Where we are:** [Project status](docs/status.md)
- **What comes next:** [Progress tracker #1](https://github.com/Unathi07/sonara/issues/1)
- **The longer plan:** [Sprint roadmap](docs/roadmap.md)
- **Next task:** [#2](https://github.com/Unathi07/sonara/issues/2) — verify the Java and PostgreSQL setup

## Current progress

- [x] Song model and repository
- [x] Service/controller layers
- [x] Create, list, get, update and delete API implementation
- [x] PostgreSQL configuration and manual HTTP requests
- [ ] Verify a clean build and database-backed walkthrough
- [ ] Request validation, consistent errors and automated API coverage
- [ ] Search, playlists and frontend

Checked items mean the implementation exists in source. They do not claim a passing runtime test. The planning review inspected commit `f16bd954adaa61ca5d5dfad1c28a1bff9f6aede3`; no application tests were run during that review.

## Stack and layout

Java 21, Spring Boot (the POM declares 4.1.1), Spring Data JPA, PostgreSQL and Maven Wrapper. Build compatibility still needs verification.

| Path | Purpose |
| --- | --- |
| `sonara/` | Maven application |
| `sonara/src/main/java/com/sonara/` | Controllers, services, models and repository |
| `sonara/src/main/resources/application.properties` | Application/database configuration |
| `sonara/src/test/` | Generated context-load test |
| `songs.http` | Manual API request examples |
| `docs/` | Status, roadmap, setup and design notes |

## Run and learn

Follow the [development guide](docs/development-guide.md) to configure Java and PostgreSQL. The application expects a local `sonara` database and `DB_PASSWORD`. There is no deployed app or frontend in this repository yet.

Read the [API contract](docs/api-contract.md), [architecture](docs/architecture.md) and [database design](docs/database-design.md) for the current implementation.

## Working together

Use one issue and one focused branch at a time. Open a pull request with the result and checks, then update the issue and status notes. See [CONTRIBUTING.md](CONTRIBUTING.md).

The plan uses six ordered sprints with no fixed deadlines. Future features are proposals that can change as the project develops. The initial scope is song metadata; audio upload, streaming and external music-provider integrations need a separate product decision.
