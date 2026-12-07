# Roadmap

Updated 7 December 2026 to the owner's approved music-journal concept. Sprints are ordered work groups with no fixed dates or promised weekly hours. Existing issue numbers are retained; the scope of #11 is now migration foundations, with release-wide quality checks moved to #24.

**Product:** a personal music journal. **Promise:** Remember what the music meant to you. **Design:** homey warm cream, charcoal and burnt orange with lavender/sage tags and original abstract artwork.

| Sprint | Outcome | Issues in delivery order | Status |
| --- | --- | --- | --- |
| 1 | Reproducible, validated and tested song API | #2, #3, #4 | Complete; 73 tests and both CI jobs passed |
| 2 | Searchable catalogue and ordered playlists | #5, #6 | Complete; PR #27/#28 merged |
| 3 | Migrations, accounts and personal-library ownership | #11, #9 | Implemented and verified; PR #29/#30 |
| 4 | Approved responsive shell, account screens and life soundtracks | #7, #10, #8 | Backlog |
| 5 | Core private journal: dated entries, stars, notes, tags, feed and fast logging | #16, #19, #20, #25 | Backlog — first journal release scope |
| 6 | Memories and Listen later; optional Spotify export | #21, #22; #17 after its access gate | Backlog — enhancements; Spotify is not a core-release blocker |
| 7 | Complete-flow verification and deployment/demo preparation | #24, #12 | Backlog |
| Later | Explicitly selected story cards | #23 | Optional; outside the first journal release |

Issue links: [GitHub tracker #1](https://github.com/Unathi07/sonara/issues/1) contains a clickable checklist for every task.

## Order and dependencies

1. Keep verified foundation/search/playlists/migrations/accounts (#2–#6, #11, #9) complete. Next implement the approved responsive shell/Library in #7.
2. Introduce migrations #11 against the supported song/playlist schema before account migrations #9. #11 no longer depends on future UI or end-to-end release work, which avoids blocking private journal data on release hardening.
3. Build the homey shell/library #7, connect account screens #10, then life soundtracks #8. Only ship routes/controls when their data flows are connected.
4. Implement private dated entries #16, personal tags #19, the searchable timeline #20 and quick capture #25. These are the product's core, not post-release add-ons.
5. Enhance the owner's own journal with memories #21 and a Listen later inbox #22. Spotify export #17 follows owned playlists and verified developer access; it may be deferred without blocking core journaling.
6. Verify the enabled product in #24 before release preparation #12. Optional features included in a release must also pass their checks; unavailable features must not masquerade as working controls.
7. Evaluate opt-in story cards #23 after the core experience has been tried by a small group.

## First journal release

A person can sign in, find or manually add a song, log a dated private entry, optionally rate it or add a note, attach personal tags, browse/search their timeline and organise songs into owned life soundtracks. Their history persists across devices/restarts, and other accounts cannot access it.

Private journal entries may repeat a song over time. Each entry keeps its own date/rating/note; editing one does not silently overwrite all previous reflections. Personal tags are independent of genre. User-provided Spotify links may be saved to the later inbox without inventing imported metadata; automatic Spotify lookup is separately access-gated.

## Scope and design references

- [Product plan](product-plan.md): priorities, user flows, private data and release boundaries.
- [Design brief](design-brief.md): the approved desktop journal and mobile reflection editor.
- [Personal notes and Spotify](personal-notes-and-spotify.md): entry semantics, account linking/export and dated access requirements.
- [Status](status.md): verified implementation versus planned work.

Audio hosting/streaming, automatic Spotify recommendations, AI-based mood inference, a public social feed and additional provider integrations are outside this approved plan. A songwriter workspace remains an idea for later evaluation, not a current commitment.

## Sprint review

Demonstrate real behavior, record checks/limitations, close only verified work, update the tracker/status and choose the next unblocked task. A design image or acceptance checklist alone does not make a feature implemented. Deploying or purchasing hosting is separate from planning and build preparation.
