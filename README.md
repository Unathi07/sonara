# Sonara 🎵

**A home for your music library.**

Sonara is a music-library application for people who want to keep track of their songs and organise their collection. It stores details such as a song's title, artist, genre and duration, with a planned web interface for browsing the library and building playlists.

Built by [Unathi Makhubela](https://github.com/Unathi07) with Java, Spring Boot and PostgreSQL.

> **In development:** the song-management backend is implemented. The web interface, search and playlists are planned.

## What you can do today

The current backend provides an API to:

- **Add songs** with their title, artist, genre and duration.
- **Browse your catalogue** or retrieve a song by its ID.
- **Edit song details** as your collection changes.
- **Remove songs** from the catalogue.
- **Store song records in PostgreSQL** through Spring Data JPA.

Sonara currently manages song information. Audio playback and streaming are outside the current version.

## Where Sonara is heading

The planned experience is a responsive music library that is comfortable to use on a phone or desktop:

- Search by song title or artist, filter by genre and browse larger collections.
- Create playlists, add or remove songs, and arrange their order.
- Manage songs and playlists through a web interface.
- Sign in to an account with access to your own library.
- Rate songs and keep private notes about what they mean to you.
- Connect Spotify and export playlists you build in Sonara, subject to developer access requirements.

These features are planned and are not available in the current API. See the [personal notes and Spotify feature plan](docs/personal-notes-and-spotify.md) for the new extensions and Spotify access limits.

## Built with

| Technology | Role |
| --- | --- |
| Java 21 | Application language |
| Spring Boot | REST API and application framework |
| Spring Data JPA | Data access and persistence |
| PostgreSQL | Song storage |
| Maven Wrapper | Build and dependency management |

## Run locally

These instructions are for developers running a local copy. People using the future deployed website will simply open Sonara.

You will need Git, JDK 21 and Docker with Compose v2. Start Docker Desktop (or Docker Engine) first. Docker creates and manages PostgreSQL for you.

1. Clone the repository and enter the Maven application directory:

   ```sh
   git clone https://github.com/Unathi07/sonara.git
   cd sonara/sonara
   ```

2. Copy the local settings template, then open `.env` and replace the password placeholder with a long alphanumeric password. Keep the values unquoted.

   macOS / Linux: `cp .env.example .env`

   PowerShell: `Copy-Item .env.example .env`

3. Start the database. This command downloads PostgreSQL, creates the database and waits until it is ready:

   ```sh
   docker compose up -d --wait db
   ```

4. Start the application from the same directory. It reads `.env` automatically.

   **Windows / PowerShell:**

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

   **macOS / Linux:**

   ```sh
   sh mvnw spring-boot:run
   ```

5. Use an HTTP client to call `http://localhost:8080/api/songs`. The repository includes examples in [songs.http](songs.http).

When finished, stop Sonara with Ctrl+C and run `docker compose down`. Your songs stay in a Docker volume for the next startup.

The current version is an API; it does not serve a website yet. See the [development guide](docs/development-guide.md) for configuration, test commands and troubleshooting.

## Try the API

Create a song with `POST /api/songs` and a JSON body:

```json
{
  "title": "Best Part",
  "artist": "Daniel Caesar",
  "genre": "R&B",
  "durationSeconds": 210
}
```

| Method | Endpoint | Action |
| --- | --- | --- |
| GET | `/api/songs` | List songs |
| GET | `/api/songs/{id}` | Get one song |
| POST | `/api/songs` | Add a song |
| PUT | `/api/songs/{id}` | Update a song |
| DELETE | `/api/songs/{id}` | Delete a song |

Use the ID returned when creating a song for subsequent requests. See the [API notes](docs/api-contract.md) for response behaviour and current limitations.

## Development status

The song API, request validation and Docker-managed setup are verified. [GitHub Actions](https://github.com/Unathi07/sonara/actions/runs/47720809177) passed 73 automated tests against isolated PostgreSQL and a live-server CRUD/restart walkthrough on Java 21/Linux. Tests create their own database with Docker; see [Testing explained](docs/testing.md). Windows commands are documented but have not been runtime-tested in CI.

Sprint 1 is complete. Search, filters and pagination are next, followed by playlists. The current backend is intended for local development; authentication and the web interface remain planned.

For progress and future work, see the [tracker](https://github.com/Unathi07/sonara/issues/1) and [roadmap](docs/roadmap.md).

## Explore the project

- [Architecture](docs/architecture.md)
- [Database design](docs/database-design.md)
- [Development guide](docs/development-guide.md)
- [Testing explained](docs/testing.md)
- [Contributing](CONTRIBUTING.md)
