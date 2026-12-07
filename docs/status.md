# Project status

Reviewed: 7 December 2026 (Africa/Johannesburg). Source baseline: `f16bd954adaa61ca5d5dfad1c28a1bff9f6aede3`.

## At a glance

**Current stage:** reproducible setup, song request validation and shared API errors verified; continuing Sprint 1.
**Setup implementation:** [PR #13](https://github.com/Unathi07/sonara/pull/13) for [#2](https://github.com/Unathi07/sonara/issues/2); build and database walkthrough passed.
**Validation implementation:** [PR #14](https://github.com/Unathi07/sonara/pull/14) for [#3](https://github.com/Unathi07/sonara/issues/3); 66 tests and the live-server walkthrough passed.
**In progress:** [#4](https://github.com/Unathi07/sonara/issues/4) — Testcontainers isolation, committed API coverage and CI reports; verification pending.

The original review read source only. The [Developer setup run](https://github.com/Unathi07/sonara/actions/runs/47716489760) passed Compose startup, `sh mvnw -B verify`, song create/list/read/update/delete and persistence across app restart and database container recreation on Java 21/Linux. Windows commands are documented but not runtime-tested. The [validation run](https://github.com/Unathi07/sonara/actions/runs/47719002670) also passed all 65 song-validation cases plus the context-load test, and live-server ID rejection, failed-update preservation, deletion and restart checks. Sprint 1 still includes #4; no sprint is marked complete.

| Area | Status | Evidence / remaining work |
| --- | --- | --- |
| Song metadata | Implemented in source | `Song`: ID, title, artist, genre, durationSeconds |
| Persistence | Configured in source | Compose PostgreSQL and shared .env settings verified; song survived app restart and container recreation |
| Song CRUD | Verified in setup walkthrough | GET/POST/PUT/DELETE and missing GET after deletion |
| Missing get/update IDs | Implemented in source | Controller returns 404 when service returns empty Optional |
| Manual requests | Present | Root songs.http; not executed during review |
| Build/startup | Verified on Linux | Java 21, Spring Boot 4.1.1; Maven verify and Compose setup check passed |
| Input validation | Verified | Request DTO and @Valid; required names, length limits, positive integer duration, ID protection and strict text types |
| Error handling | Verified for request/missing-song cases | Shared API errors; malformed requests return 400 and missing-song reads, updates and deletes return 404; generic server failures have a safe handler |
| Automated tests | In progress | Existing validation cases moved to Testcontainers; committed API tests, connection isolation proof, safe-500 test and split CI jobs added; verification pending |
| Search and playlists | Planned | No implementation yet |
| Frontend | Planned | No implementation yet |
| Accounts/ownership | Planned | Existing API is unauthenticated |
| Schema migrations | Planned | Current config uses ddl-auto=update |
| Deployment | Planned | No deployment workflow found |

## This sprint: backend foundation

1. [#2](https://github.com/Unathi07/sonara/issues/2) — make setup reproducible.
2. [#3](https://github.com/Unathi07/sonara/issues/3) — validate input and settle API errors.
3. [#4](https://github.com/Unathi07/sonara/issues/4) — add meaningful tests and CI.

Complete these before starting the next sprint. Source presence is different from verified behaviour: record both honestly.

## Keeping status useful from a phone

1. Open [tracker #1](https://github.com/Unathi07/sonara/issues/1) and choose the next unblocked issue.
2. Change its planning status to **In progress** when work starts.
3. Link the branch/PR and record check results or blockers in the issue.
4. Close the issue when its acceptance criteria are met and the implementation is merged.
5. Check its box in the tracker and update this page's current stage/next action.

Statuses: **Implemented in source** = code exists; **Ready** = dependencies met; **In progress** = actively being worked; **Blocked** = record the dependency/reason; **Done** = merged and verified; **Backlog** = planned but not started.

Future scope is provisional: search, playlists, a mobile interface and accounts are a proposed progression from the current API. No other collaborator or delivery dates are assumed.
