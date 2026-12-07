# Project status

Updated: 7 December 2026 (Africa/Johannesburg). Implementation includes the verified Sprint 1 backend and Sprint 2 song search; the approved product plan is now a personal music journal.

## At a glance

**Current stage:** Song/search API, playlists, migrations and session accounts/private-library ownership are implemented. The Library/account/soundtrack UI is merged in PR #31–#33. The current journal branch adds dated private entries; tags and richer timeline/search remain planned.
**Product:** Sonara - Remember what the music meant to you.
**Setup implementation:** [PR #13](https://github.com/Unathi07/sonara/pull/13) for [#2](https://github.com/Unathi07/sonara/issues/2); build and database walkthrough passed.
**Validation implementation:** [PR #14](https://github.com/Unathi07/sonara/pull/14) for [#3](https://github.com/Unathi07/sonara/issues/3); 66 tests and the live-server walkthrough passed.
**Testing implementation:** [PR #15](https://github.com/Unathi07/sonara/pull/15) for [#4](https://github.com/Unathi07/sonara/issues/4); 73 tests and both CI jobs passed.
**Next product task:** #7 — responsive journal shell and Library; account/playlist screens follow in #10/#8.
**Search implementation:** [PR #27](https://github.com/Unathi07/sonara/pull/27), merged after owner approval; [88 tests and both CI jobs passed](https://github.com/Unathi07/sonara/actions/runs/47826990961).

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
| Automated tests | Verified on Java 21/Linux | 88 tests: 15 search cases, 65 validation cases, six committed API cases, isolated connection proof and safe-500 response; temporary PostgreSQL and split CI jobs passed |
| Song search | Done — #5 | PR #27 merged; 15 new search cases, 88 total tests and Compose walkthrough passed |
| Playlists | Done - #6 | Verified and merged in PR #28 |
| Frontend | Implemented and verified | PR #31–#33; Library CRUD, life soundtracks, settings and CI browser checks |
| Accounts/ownership | Implemented and verified - #9 | PR #30; BCrypt, sessions/CSRF, private libraries, two-user tests and explicit legacy ownership policy |
| Core journal | Implemented on journal branch - #16; verification pending | Multiple private dated entries, ratings, notes, CRUD/editor and V3 migration |
| Personal tags/feed | Planned - #19, #20 | Owner-defined tags and date/song/note/tag search on the journal home |
| Quick logging | Planned - #25 | Compact + Log a song flow with draft/retry handling |
| Life soundtracks | Planned - #6, #8 | Owned ordered collections with optional context/date period and original covers |
| Memories / Listen later | Planned - #21, #22 | Real saved-entry resurfacing and unresolved recommendation/link inbox |
| Story cards | Later - #23 | Explicitly selected sharing; private entries remain private |
| Spotify playlist export | Planned - #17 | User-confirmed Sonara-to-Spotify export; developer access must be verified; no implementation yet |
| Schema migrations | Done - #11 | Flyway V1, guarded adoption, validation and 135-test verification; PR #29 merged |
| Deployment | Planned | No deployment workflow found |

## Sprint 1: backend foundation complete

1. [#2](https://github.com/Unathi07/sonara/issues/2) - make setup reproducible.
2. [#3](https://github.com/Unathi07/sonara/issues/3) - validate input and settle API errors.
3. [#4](https://github.com/Unathi07/sonara/issues/4) - add meaningful tests and CI.

All three tasks have passing verification evidence. Sprint 2 search (#5) is also complete. Next is playlist membership (#6). Source presence is different from verified behaviour: record both honestly.

## Keeping status useful from a phone

1. Open [tracker #1](https://github.com/Unathi07/sonara/issues/1) and choose the next unblocked issue.
2. Change its planning status to **In progress** when work starts.
3. Link the branch/PR and record check results or blockers in the issue.
4. Close the issue when its acceptance criteria are met and the implementation is merged.
5. Check its box in the tracker and update this page's current stage/next action.

Statuses: **Implemented in source** = code exists; **Ready** = dependencies met; **In progress** = actively being worked; **Blocked** = record the dependency/reason; **Done** = merged and verified; **Backlog** = planned but not started.

## Approved journal direction and delivery

The owner approved the second homey desktop/mobile concept: warm cream, charcoal and burnt orange; journal cards, personal stars/tags/notes, a mobile editor, life soundtracks, memories and Spotify export. See [product plan](product-plan.md), [design brief](design-brief.md) and [roadmap](roadmap.md).

Core journal entries/tags/timeline/quick logging are now first-release scope. Accounts/ownership and versioned migrations precede private data. #11 is migration setup; #24 owns release-wide verification, avoiding a dependency cycle. Spotify export remains access-gated and does not block an independent journal release. Listen later and memories are enhancements; selected story cards come later.

Playlists (#6), migrations (#11) and accounts (#9) are implemented and verified; the next planned implementation is #7. All new UI/journal capabilities are planned, not implemented. No dates, collaborators, hosting purchases or actual Spotify account connections are assumed by this plan.
