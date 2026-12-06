# Project status

Reviewed: 7 December 2026 (Africa/Johannesburg). Source baseline: `f16bd954adaa61ca5d5dfad1c28a1bff9f6aede3`.

## At a glance

**Current stage:** existing song API; preparing a reproducible, tested backend foundation.
**In progress:** [#2](https://github.com/Unathi07/sonara/issues/2) — Docker Compose developer setup and verification.
**Next action:** verify the Compose startup, Java 21 build and database-backed CRUD/restart walkthrough in the setup PR.

The original review read source only. The setup PR adds Compose-managed PostgreSQL, shared local settings and a GitHub Actions walkthrough; verification results will be recorded before completion. No sprint is marked complete.

| Area | Status | Evidence / remaining work |
| --- | --- | --- |
| Song metadata | Implemented in source | `Song`: ID, title, artist, genre, durationSeconds |
| Persistence | Configured in source | JPA repository; Compose database and shared .env settings added in setup PR; verification pending |
| Song CRUD | Implemented in source | GET/POST/PUT/DELETE under /api/songs |
| Missing get/update IDs | Implemented in source | Controller returns 404 when service returns empty Optional |
| Manual requests | Present | Root songs.http; not executed during review |
| Build/startup | In progress | Java 21, Spring Boot 4.1.1; Compose startup and CI walkthrough in setup PR |
| Input validation | Planned | Dependency exists, but no request constraints or @Valid use |
| Error handling | Partial | No shared error contract; missing-delete policy is not explicit |
| Automated tests | Minimal | Generated contextLoads test; setup PR adds CI smoke check; broader API/service coverage remains #4 |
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
