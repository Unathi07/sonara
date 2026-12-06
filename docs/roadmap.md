# Roadmap

The structure follows Finme's sprint issues, acceptance criteria and documentation workflow, adapted to Sonara's current Java code. Sprints are ordered work groups rather than fixed dates. Estimates in issues are relative planning points, not hours; review scope after each sprint.

| Sprint | Goal | Issues | Status |
| --- | --- | --- | --- |
| 1 | Reproducible, validated and tested song API | [#2](https://github.com/Unathi07/sonara/issues/2), [#3](https://github.com/Unathi07/sonara/issues/3), [#4](https://github.com/Unathi07/sonara/issues/4) | In progress; setup and validation verified, broader tests next |
| 2 | Searchable catalogue and playlists | [#5](https://github.com/Unathi07/sonara/issues/5), [#6](https://github.com/Unathi07/sonara/issues/6) | Backlog |
| 3 | Mobile-friendly library and playlist interface | [#7](https://github.com/Unathi07/sonara/issues/7), [#8](https://github.com/Unathi07/sonara/issues/8) | Backlog |
| 4 | Accounts and personal-library ownership | [#9](https://github.com/Unathi07/sonara/issues/9), [#10](https://github.com/Unathi07/sonara/issues/10) | Backlog |
| 5 | Migrations and release-quality verification | [#11](https://github.com/Unathi07/sonara/issues/11) | Backlog |
| 6 | Deployment preparation and portfolio demo | [#12](https://github.com/Unathi07/sonara/issues/12) | Backlog |

## Already present

Song entity/repository, service/controller separation, song CRUD, PostgreSQL configuration and manual request examples. These are existing source features, not evidence that Sprint 1 has passed.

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

Audio storage/streaming, recommendations, AI, provider APIs and paid services are outside this initial plan. Add an issue and clarify the use case before expanding scope.

## Sprint review

Demonstrate the completed flow, record checks and limitations, close only verified work, update [status](status.md) and [tracker #1](https://github.com/Unathi07/sonara/issues/1), then choose the next unblocked issue. There are no deadline promises or assumed weekly hours.
