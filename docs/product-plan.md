# Sonara product plan

Approved direction: 7 December 2026. This describes the intended product; only the song-management API and Sprint 1 engineering foundation are implemented today.

## Identity

**Sonara is a personal music journal.**

**Remember what the music meant to you.**

The experience should feel homey, thoughtful and easy to return to: a place to keep feelings, memories and life chapters attached to music. The primary audience to test is music lovers who already attach meaning to songs. An optional musician-specific workspace can be evaluated later; it is not part of the first release.

## Priorities

| Priority | Capability | Task |
| --- | --- | --- |
| Foundation | Song search/filter/pagination and ordered playlists | #5, #6 |
| Foundation | Versioned data changes and authenticated ownership | #11, #9 |
| Core | Approved phone/desktop shell, account screens and life soundtracks | #7, #10, #8 |
| Core | Dated private entries with optional stars and personal writing | #16 |
| Core | User-defined mood/memory tags | #19 |
| Core | Dated journal home and combined song/note/tag/date search | #20 |
| Core | A compact + Log a song flow | #25 |
| Enhancement | A memory to revisit / On this day | #21 |
| Enhancement | Listen later recommendations and user-pasted Spotify links | #22 |
| Access-gated enhancement | Export a user-built playlist into the owner's Spotify account | #17 |
| Release | Complete-flow checks, small user trial, deployable demo/docs | #24, #12 |
| Later | Explicitly selected shareable story cards | #23 |

These priorities are build choices, not proven demand. Validate the core with a small group before expanding further. [Roadmap](roadmap.md) defines order and dependencies.

## Core user flow

1. Sign in and open **Your journal**.
2. Choose **+ Log a song**, search the existing library, or add a song with the required metadata.
3. Choose the entry date (default now), optionally give 1–5 stars, write a thought and select personal tags.
4. Save, receive a clear confirmation and see the entry under its local calendar date.
5. Return later to search, edit one entry or log a new reflection on the same song.
6. Add catalogue songs to an owned **Life soundtrack** such as Late nights or December in Cape Town.

A blank first account gets a useful onboarding/empty state, not invented notes or simulated historic memories. Saving must retain drafts after recoverable failures and prevent double submissions.

## Data and privacy decisions

- JournalEntry is a user-owned record linked to a song, with its own ID, entry date, optional rating, note and server-managed audit timestamps. Allow multiple entries per user/song; do not impose the old single-note-per-song uniqueness assumption.
- Stars belong to an entry so historical opinions remain understandable. A song detail view must label the entry being edited; any summary/latest-rating rule must be explicit and tested.
- Personal tags belong to the owner and are attached to entries. They describe the user's associations; genres remain song metadata. Mood words are entered/chosen by the person, not inferred from their behavior.
- All private reads/writes derive ownership from the authenticated account. Private text is not exposed through catalogue endpoints or copied into Spotify playlist descriptions.
- Life soundtracks are owned playlists with ordered songs, optional context/date periods and original cover treatments. Deleting a collection does not delete songs or journal history.
- Unresolved Listen later links are inbox captures, not fake complete Song records. The current required song fields still apply when creating a catalogue song.
- Sharing is a later explicit preview/export action on selected fields. It does not change the underlying entry's private access controls.
- New tables/columns use migrations and isolated PostgreSQL tests. Public/private access and account deletion need cross-user/browser verification.

## Approved design

The latest desktop concept shows a dated journal feed, private entry cards, star ratings, lavender/sage tags, a memory card and life soundtracks. The phone concept shows a song detail/editor with Your rating, Your tags and What does this song mean to you?, ending with Only you can see this note and Save entry.

Keep warm cream surfaces, charcoal navigation, burnt-orange primary actions, gentle borders, original painterly abstract covers and readable typography. Preserve generous space around personal writing. The shell includes Journal, Library, Life soundtracks/Collections, Listen later and Settings as working features become available. See [design brief](design-brief.md) for screen-level requirements.

## Spotify boundary

The first integration is **Sonara playlist → reviewed track matches → Spotify playlist**. People choose the songs; automatic recommendations are not included. Connect Spotify in account settings/header, and Export to Spotify from the relevant collection. Both require a real authorized connection and verified API access.

Core journaling does not require Spotify or Premium. The Spotify development app has separate access requirements documented in [the integration plan](personal-notes-and-spotify.md); do not present those prototype limits as general public availability. Private notes, entry ratings and personal tags remain in Sonara.

## First-release checks

- The core flow works on phone and desktop with real backend data.
- A second account cannot read/edit another person's entries, tags, inbox or collections.
- Multiple dated entries preserve independent writing/ratings and survive restart.
- Search, filters, dates and pagination are predictable; empty/loading/failure/retry states are usable.
- Keyboard/screen-reader interaction, star controls, contrast and mobile touch targets work.
- All enabled capabilities have passing automated/browser checks and honest documentation.
- A small user trial examines first-entry completion, logging friction and whether people return to write another entry. Do not collect private note contents as analytics by default.
- The first version can be demonstrated and used without Spotify. Optional enhancements are included only when verified.
