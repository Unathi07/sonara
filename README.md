# Sonara 🎵

**Remember what the music meant to you.**

Sonara is a personal music journal in development: a warm, private place to remember the songs, feelings and moments that matter to you. The responsive interface manages a private Library and life soundtracks. This branch adds independent dated reflections, optional ratings and personal notes; tags and richer journal search remain planned.

Built by [Unathi Makhubela](https://github.com/Unathi07) with Java, Spring Boot and PostgreSQL.

> **In development:** the song-management backend is implemented and tested. The Library, soundtrack and account screens are implemented. Dated private entries are added on this branch; tags, combined timeline search and Spotify export remain planned.

## What you can do today

The responsive screens and backend provide ways to:

- **Add songs** with their title, artist, genre and duration.
- **Search titles/artists, filter genre and browse bounded pages**, or retrieve a song by its ID.
- **Edit song details** as your collection changes.
- **Remove songs** from the catalogue.
- **Store song records in PostgreSQL** through Spring Data JPA and versioned Flyway migrations.
- **Register, sign in and manage a personal library**, with account-scoped songs/playlists and session/CSRF protection.
- **Create life-soundtrack playlists**, edit their context/date period and select an original cover preset.
- **Add, remove and reorder existing songs** in those collections without duplicating catalogue records.

**Keep independent dated reflections** on songs, with optional 1–5 star ratings and notes. Log the same song again without replacing earlier writing; edit or delete one reflection at a time. The Journal opens from the sidebar, and Log reflection starts from a Library song.

Sonara manages song information and private writing. Audio playback and streaming are outside the current version.

## Where Sonara is heading

The approved experience is a calm, homey music journal that works on a phone or desktop:

- **Log a song quickly** and write what it means to you.
- **Keep a dated diary**, including different reflections on the same song over time.
- **Rate entries and add your own tags**, such as Hopeful, Nostalgic or Home.
- **Find entries through songs, notes, tags and dates.**
- **Create life soundtracks** for a chapter of your life, an occasion or a mood.
- **Revisit real memories** once you have saved enough history, and keep recommendations in Listen later.
- **Export a user-built collection to Spotify** when account linking and developer access are available.

Private notes stay private. Later, selected story cards may be deliberately shared. Core journaling will work without Spotify; the integration is access-gated.

The backend implements owned playlists and account-scoped libraries. The responsive Library, soundtracks and account screens are implemented; this branch adds the private journal entry API/editor. Personal tags and a richer timeline/search remain planned. Read the [product plan](docs/product-plan.md), [approved design brief](docs/design-brief.md) and [delivery roadmap](docs/roadmap.md).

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

Playlists use `/api/playlists`, with append/remove/reorder membership endpoints. See the [playlist API and code walkthrough](docs/playlists.md) and executable IntelliJ examples in [playlists.http](playlists.http). Start with [auth.http](auth.http) and the [account/session guide](docs/accounts.md). This remains a local development API.

## Development status

The song API, request validation and Docker-managed setup are verified. [GitHub Actions](https://github.com/Unathi07/sonara/actions/runs/47826990961) passed 88 automated tests against isolated PostgreSQL and a live-server CRUD/restart walkthrough on Java 21/Linux. Tests create their own database with Docker; see [Testing explained](docs/testing.md). Windows commands are documented but have not been runtime-tested in CI.

The song API, owned playlists ([PR #28](https://github.com/Unathi07/sonara/pull/28)), Flyway migrations ([PR #29](https://github.com/Unathi07/sonara/pull/29)) and session accounts ([PR #30](https://github.com/Unathi07/sonara/pull/30)) are implemented. [Account verification](https://github.com/Unathi07/sonara/actions/runs/47848204385) passed 151 tests; runtime evidence and walkthrough results are recorded in the PR. Start with [auth.http](auth.http) and the [account/session guide](docs/accounts.md). The next product task is the responsive shell and Library (#7).

For progress and future work, see the [tracker](https://github.com/Unathi07/sonara/issues/1) and [roadmap](docs/roadmap.md).

## Explore the project

- [Product plan](docs/product-plan.md)
- [Approved design brief](docs/design-brief.md)
- [Architecture](docs/architecture.md)
- [Database design](docs/database-design.md)
- [Development guide](docs/development-guide.md)
- [Testing explained](docs/testing.md)
- [Contributing](CONTRIBUTING.md)
