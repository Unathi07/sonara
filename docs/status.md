# Project status

Reviewed: 7 December 2026 (Africa/Johannesburg). Source baseline: `f16bd954adaa61ca5d5dfad1c28a1bff9f6aede3`.

## At a glance

**Current stage:** Sprint 1 backend foundation verified: reproducible setup, validation, isolated PostgreSQL tests and CI.
**Setup implementation:** [PR #13](https://github.com/Unathi07/sonara/pull/13) for [#2](https://github.com/Unathi07/sonara/issues/2); build and database walkthrough passed.
**Validation implementation:** [PR #14](https://github.com/Unathi07/sonara/pull/14) for [#3](https://github.com/Unathi07/sonara/issues/3); 66 tests and the live-server walkthrough passed.
**Testing implementation:** [PR #15](https://github.com/Unathi07/sonara/pull/15) for [#4](https://github.com/Unathi07/sonara/issues/4); 73 tests and both CI jobs passed.
**Next task:** [#5](https://github.com/Unathi07/sonara/issues/5) — Sprint 2 song search, filters and pagination.

The original review read source only. The [Developer setup run](https://github.com/Unathi07/sonara/actions/runs/47716489760) passed Compose startup, `sh mvnw -B verify`, song create/list/read/update/delete and persistence across app restart and database container recreation on Java 21/Linux. Windows commands are documented but not runtime-tested. The [validation run](https://github.com/Unathi07/sonara/actions/runs/47719002670) also passed all 65 song-validation cases plus the context-load test, and live-server ID rejection, failed-update preservation, deletion and restart checks. The [isolated-test run](https://github.com/Unathi07/sonara/actions/runs/47720809177) passed all 73 tests with zero failures/errors/skips and the separate Compose persistence walkthrough. Reports and logs were uploaded successfully. This completes the Sprint 1 acceptance checks; Windows remains documented but not runtime-tested.

| Area | Status | Evidence / remaining work |
| --- | --- | --- |
| Song metadata | Implemented in source | `Song`: ID, title, artist, genre, durationSeconds |
| Persistence | Configured in source | Compose PostgreSQL and shared .env settings verified; song survived app restart and container recreation |
| Song CRUD | Verified in setup walkthrough | GET/POST/PUT/DELETE and missing GET after deletion |
| Missing song IDs | Verified | Service throws SongNotFoundException; shared 404 for reads, updates and deletes |
| Manual requests | Updated | Root songs.http matches the validated contract and uses an explicit returned song ID; JSON bodies parsed, live API checked in CI |
| Build/startup | Verified on Linux | Java 21, Spring Boot 4.1.1; Maven verify and Compose setup check passed |
| Input validation | Verified | Request DTO and @Valid; required names, length limits, positive integer duration, ID protection and strict text types |
| Error handling | Verified for request/missing-song cases | Shared API errors; malformed requests return 400 and missing-song reads, updates and deletes return 404; generic server failures have a safe handler |
| Automated tests | Verified on Java 21/Linux | 73 tests: 65 validation cases, six committed API cases, isolated connection proof and safe-500 response; temporary PostgreSQL and split CI jobs passed |
| Search and playlists | Planned | No implementation yet |
| Frontend | Planned | No implementation yet |
| Accounts/ownership | Planned | Existing API is unauthenticated |
| Personal ratings/notes | Planned — #16 | Optional user-owned stars and private notes; depends on accounts/ownership, UI and migration work |
| Spotify playlist export | Planned — #17 | User-confirmed Sonara-to-Spotify export; developer access must be verified; no implementation yet |
| Schema migrations | Planned | Current config uses ddl-auto=update |
| Deployment | Planned | No deployment workflow found |

## Sprint 1: backend foundation complete

1. [#2](https://github.com/Unathi07/sonara/issues/2) — make setup reproducible.
2. [#3](https://github.com/Unathi07/sonara/issues/3) — validate input and settle API errors.
3. [#4](https://github.com/Unathi07/sonara/issues/4) — add meaningful tests and CI.

All three tasks have passing verification evidence. Next is Sprint 2, starting with #5. Source presence is different from verified behaviour: record both honestly.

## Keeping status useful from a phone

1. Open [tracker #1](https://github.com/Unathi07/sonara/issues/1) and choose the next unblocked issue.
2. Change its planning status to **In progress** when work starts.
3. Link the branch/PR and record check results or blockers in the issue.
4. Close the issue when its acceptance criteria are met and the implementation is merged.
5. Check its box in the tracker and update this page's current stage/next action.

Statuses: **Implemented in source** = code exists; **Ready** = dependencies met; **In progress** = actively being worked; **Blocked** = record the dependency/reason; **Done** = merged and verified; **Backlog** = planned but not started.

Future scope is provisional: search, playlists, a mobile interface and accounts are a proposed progression from the current API. No other collaborator or delivery dates are assumed.

## New product extensions

The user approved the warm-cream, charcoal and burnt-orange UI direction and requested personal song ratings/notes and Spotify export. These are captured in [the feature plan](personal-notes-and-spotify.md) and issues #16/#17. The Spotify flow exports playlists the user builds in Sonara; automatic song selection is not part of the agreed first version. Search task #5 remains next.
