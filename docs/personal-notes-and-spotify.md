# Personal song reflections and Spotify export

Planning updated: 7 December 2026. These features were requested by the owner and are **planned, not implemented**. They extend the approved warm-cream, charcoal and burnt-orange desktop/mobile concept. Sprint 1 remains complete; search task #5 is still next.

## Personal ratings and notes — #16

Each signed-in person can keep their own view of a song:

- Optional 1–5 whole-star rating, which can be changed or cleared.
- Optional note about their feelings, memories, favourite details or personal interpretation. Proposed default limit: 2,000 characters, revisable during implementation.
- Either field can be saved on its own. Unrated is distinct from a low rating.
- Notes and ratings belong to the user/song relationship, rather than the shared song entity. Other users cannot read or edit them.

On desktop, selecting a song opens a detail panel; mobile opens a full-width detail view. Under title/artist/genre/duration, show **Your rating** and **What does this song mean to you?**, with a private-note indicator and Save/Edit/Delete controls. Star controls need keyboard and screen-reader support.

Example demo content: song “Let me be”, artist “Unathi”, rating 4/5, note “Reminds me of late-night guitar sessions.” This is illustrative content, not a recorded user rating or note.

A future implementation should add a user-owned reflection record, unique per user/song, with a nullable validated rating, note and update timestamp. Add an actual schema migration, ownership checks on every endpoint, validation and cross-user isolation tests. Authenticated accounts, library UI and the migration approach are dependencies; personal text must not be placed on unauthenticated public song endpoints.

Issue: https://github.com/Unathi07/sonara/issues/16

## Spotify export — #17

The user clarified the first version: **make playlists in Sonara, then export them to Spotify**. Automatic recommendations or selection based on ratings are not part of this task.

The intended flow is:

1. Use **Connect Spotify** in account settings and complete Spotify's own authorization screen.
2. Open a Sonara playlist and select **Export to Spotify**.
3. Preview the Spotify track matches in playlist order. Display title, artist/version and Spotify links; let the user resolve ambiguous matches or skip unavailable songs.
4. Confirm the playlist name and export. Personal ratings and note text stay in Sonara and are not copied into the Spotify playlist description.
5. Show the resulting Spotify playlist link, plus any unmatched/failed items and a clear retry option.

The existing personal-note UI can remain usable without linking Spotify. Disconnecting Spotify should remove stored Spotify credentials/data as required, while independently user-authored Sonara notes remain under Sonara's own account controls.

### Technical direction

Use OAuth authorization code with PKCE/state protection and per-user session ownership. Keep refresh/access tokens protected server-side and out of Git, logs and ordinary API responses. Request only the scopes required for the chosen export visibility. The initial default is `public=false`; this controls profile visibility and must not be presented as a guarantee of access confidentiality.

Match user-selected local songs to approved Spotify track URIs through supported APIs; do not silently substitute a different recording. Persist a confirmed match separately from user-authored reflection data. Create a playlist with `POST /v1/me/playlists` and add the approved URIs through `POST /v1/playlists/{playlist_id}/items`, retaining order in batches of up to 100. Recheck these APIs for the registered app before implementation.

Track the remote playlist ID and completed export batches. Double clicks, retries and partial failures must not silently create duplicate playlists or append the same batch twice. Test denied consent, expired/revoked tokens, unmatched tracks, forbidden API access, rate/quota limits and partial completion using a stub Spotify API; perform live account verification only after the app and user access are set up.

### Feasibility and access requirements

The documented create/add-item endpoints make the proposed export technically feasible. A registered-app proof is still required before calling the feature working. As checked on 7 December 2026, development mode requires the app owner to have Spotify Premium and permits up to five allowlisted users. Broader distribution requires Spotify approval and must not be promised for the personal prototype.

Spotify policy requires transparent, necessary-data use, privacy information, disconnect/data deletion and attribution/linkbacks when displaying Spotify-sourced content. Our design must satisfy the applicable terms; documenting an API does not itself guarantee app approval or legal compliance. Keep Sonara's independent personal-note value and avoid implying Spotify endorsement.

Issue: https://github.com/Unathi07/sonara/issues/17

## Delivery order

Keep the current search/playlists work next, then library/account UI and ownership. Add personal reflections after the required ownership/migration foundations. Add Spotify authorization/export after owned playlists exist and the app's developer access has been confirmed. These extensions have no fixed dates and are not marked in progress merely because this plan exists.

## Official references checked

- [Create playlist](https://developer.spotify.com/documentation/web-api/reference/create-playlist)
- [Add playlist items](https://developer.spotify.com/documentation/web-api/reference/add-items-to-playlist)
- [OAuth with PKCE](https://developer.spotify.com/documentation/web-api/tutorials/code-pkce-flow)
- [Development/extended quota modes](https://developer.spotify.com/documentation/web-api/concepts/quota-modes)
- [Spotify developer policy](https://developer.spotify.com/policy)
