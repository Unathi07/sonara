# Roadmap

The structure follows Finme's sprint issues, acceptance criteria and documentation workflow, adapted to Sonara's current Java code. Sprints are ordered work groups rather than fixed dates. Estimates in issues are relative planning points, not hours; review scope after each sprint.

| Sprint | Goal | Issues | Status |
| --- | --- | --- | --- |
| 1 | Reproducible, validated and tested song API | [#2](https://github.com/Unathi07/sonara/issues/2), [#3](https://github.com/Unathi07/sonara/issues/3), [#4](https://github.com/Unathi07/sonara/issues/4) | Complete; 73 isolated tests and both CI jobs passed |
| 2 | Searchable catalogue and playlists | [#5](https://github.com/Unathi07/sonara/issues/5), [#6](https://github.com/Unathi07/sonara/issues/6) | Ready to begin with #5 |
| 3 | Mobile-friendly library and playlist interface | [#7](https://github.com/Unathi07/sonara/issues/7), [#8](https://github.com/Unathi07/sonara/issues/8) | Backlog |
| 4 | Accounts and personal-library ownership | [#9](https://github.com/Unathi07/sonara/issues/9), [#10](https://github.com/Unathi07/sonara/issues/10) | Backlog |
| 5 | Migrations and release-quality verification | [#11](https://github.com/Unathi07/sonara/issues/11) | Backlog |
| 6 | Deployment preparation and portfolio demo | [#12](https://github.com/Unathi07/sonara/issues/12) | Backlog |

## Already present

Song entity/repository, service/controller separation, validated song CRUD and shared errors, Compose developer setup, isolated Testcontainers PostgreSQL tests and a two-job GitHub Actions workflow. [Sprint 1 verification](https://github.com/Unathi07/sonara/actions/runs/47720809177) passed all 73 tests and the live-server restart walkthrough.

## Order and dependencies

- Verify build and PostgreSQL before relying on API behaviour.
- Settle validation/errors before automating the API contract.
- Search and playlists depend on a tested song API.
- The library UI depends on the song/search contract; playlist UI also needs playlist endpoints.
- Account UI depends on backend authentication and ownership.
- Versioned migrations and end-to-end checks precede a release.
- Hosting is selected after the release candidate is ready.

## Scope assumptions

The current product is a library of song metadata. Search, ordered playlists, frontend and accounts are proposed next stages, not existing commitments. Frontend technology and authentication approach are intentionally undecided until their issues start. Start with a local personal library; re-evaluate catalogue ownership when accounts are designed.

User-requested extensions now include [private ratings/notes (#16)](https://github.com/Unathi07/sonara/issues/16) and [Spotify playlist export (#17)](https://github.com/Unathi07/sonara/issues/17). These are backlog features after the relevant library/playlist UI and accounts/ownership foundations; they do not change the next task, #5. Spotify export also requires verified developer access.

| Extension | User outcome | Dependencies / gate |
| --- | --- | --- |
| #16 Personal ratings and notes | Optional 1–5 stars and private personal reflections for each song | Library UI, accounts/ownership and migrations |
| #17 Spotify export | Export a user-built Sonara playlist into the connected Spotify account | Playlists/UI, accounts/ownership and Spotify developer access |

See [the feature plan](personal-notes-and-spotify.md) for the agreed export flow, UI additions, privacy rules and current access limits. Audio storage/streaming, automatic recommendations, AI and additional music-provider integrations remain outside the agreed scope.

## Sprint review

Demonstrate the completed flow, record checks and limitations, close only verified work, update [status](status.md) and [tracker #1](https://github.com/Unathi07/sonara/issues/1), then choose the next unblocked issue. There are no deadline promises or assumed weekly hours.
