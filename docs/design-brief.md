# Approved design brief

Approved 7 December 2026 after the owner reviewed the second Sonara concept and described it as homey. This is the design target, not evidence that the frontend exists.

## Product feel

Warm, calm, personal and inviting. Writing should feel like keeping a private journal. Use plain, human labels and give entries room to breathe. Keep the interface focused on songs and personal meaning; infrastructure details, sprint names, test counts and database information belong in developer documentation.

| Element | Direction |
| --- | --- |
| Main surfaces | Warm cream/ivory |
| Navigation | Deep charcoal |
| Primary action | Burnt orange |
| Tags | Muted lavender and sage |
| Artwork | Original abstract painted/paper textures; no required photo uploads |
| Typography | Readable modern sans serif; clear title/body distinction |
| Components | Soft borders, restrained corners/shadows and generous spacing |
| Brand | Sonara wave mark; Remember what the music meant to you. |

Exact implementation tokens and frontend stack are chosen in #7 while preserving this direction. The concept's data is fictional; real accounts must never be prefilled with those personal notes or historic dates.

## Desktop journal home

- Charcoal sidebar with Sonara, Journal, Library, Life soundtracks, Listen later and Settings; owner identity below.
- Your journal heading and the product promise; prominent + Log a song. Connect Spotify is an optional account-link action, not a claim that an account is already linked.
- Search songs, notes or tags; personal-tag chips and a date control.
- Feed grouped into local dates, using Today and Yesterday when appropriate. Cards show original artwork treatment, song/artist, entry-specific stars, personal tags, writing, a lock/private indicator and Edit entry.
- Supporting A memory to revisit card only when a real eligible entry exists (#21).
- Life soundtrack cards show original covers, names and real song counts; Export to Spotify appears only when available for that collection (#17).

## Phone song/reflection editor

- A clear Back action, Sonara identity and a deliberate overflow menu.
- Song title/artist and useful metadata beside original artwork treatment.
- Your rating with five generous tap targets and clear filled/unfilled states; include an accessible way to clear the rating.
- Your tags with removable chips and Add tag.
- What does this song mean to you? above a comfortably sized text area.
- Only you can see this note near Save entry; visible pending/saved/failed states preserve unsaved text.
- Show whether the user is editing an existing dated entry or logging a new one. Repeated reflections must not silently replace past writing.
- Bottom navigation adapts to the connected Journal/Library/Collections views; Settings and Listen later remain reachable through the chosen responsive navigation.

## Library, collections and inbox

Library supports the real title/artist/genre/duration contract, search, filters and bounded pagination. Life soundtracks are user-curated collections for a life chapter, mood or occasion. Listen later holds recommendations/links until resolved or marked listened to. Use meaningful empty states rather than broken controls or mock records.

## Interaction requirements

Keyboard and screen-reader access, visible focus, sufficient contrast, large touch targets, responsive layout and reduced-motion behavior are part of acceptance. Show clear validation and recovery messages, a deliberate delete action and safe text rendering. Private note text is not shared/exported unless the user explicitly selects a later story-card action and reviews it.

No player bar, playback buttons, streaming controls or audio downloads are part of this concept. Original cover presets can make the UI feel musical without depending on provider artwork access. Spotify-sourced content, if displayed later, follows the integration's attribution/linkback requirements.

## Implementation mapping

- #7: shell, theme and Library.
- #10: account views and protected navigation.
- #8: Life soundtracks.
- #16: dated-entry data, stars, writing and editor.
- #19: personal tags.
- #20: journal home, timeline and search.
- #25: compact Log a song flow.
- #21/#22: memories and Listen later.
- #17: access-gated Spotify connect/export.
- #23: later opt-in story cards.

Use real backend records and feature-aware routes when building these screens. The concept intentionally illustrates the full direction; unavailable enhancements must not look functional in a shipped release.
