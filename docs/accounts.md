# Accounts and private libraries

Sonara uses Spring Security form login and server-side sessions. Passwords are salted BCrypt hashes with work factor 12. Passwords/hashes are never returned; password request records redact their toString. Account responses contain only the signed-in person's ID/email.

## API and browser flow

| Method | Path | Contract |
| --- | --- | --- |
| GET | /api/auth/csrf | Public; returns token, headerName, parameterName and establishes the CSRF session |
| POST | /api/auth/register | JSON email/password, with CSRF; 201 account details; does not sign in |
| POST | /api/auth/login | Form-encoded email/password, with CSRF; 200 account details and authenticated session |
| GET | /api/auth/me | Current account details; 401 when signed out |
| POST | /api/auth/logout | CSRF required; invalidate session/delete cookie; 204 |
| DELETE | /api/auth/me | JSON password confirmation, authenticated session and CSRF; delete that account/data and sign out; 204 |

Registration requires a valid email (max 254 characters, no surrounding whitespace) and a nonblank password of 12–72 characters, at most 72 UTF-8 bytes. Email is lowercased; password whitespace is preserved. Duplicate case variants return a generic 409. Invalid login credentials have the same generic 401 whether the email exists or not. Unknown fields, including ownerId/userId/id, return 400.

Fetch /api/auth/csrf first and send the returned named header on registration/login and every POST/PUT/DELETE. Login is form encoded; other bodies are JSON. After login, fetch a fresh token: the session ID rotates and the previous CSRF token is cleared. After logout, fetch a new token before a later login. Missing/invalid CSRF returns safe JSON 403. Keep the token in memory and let the browser manage its cookie; do not put credentials/session identifiers in localStorage or URL queries.

Browser fetch uses credentials: 'same-origin'. No permissive cross-origin CORS policy is enabled. Cookies are HttpOnly and SameSite=Strict; sessions expire after 30 minutes of inactivity. Local HTTP uses non-Secure cookies; set SONARA_SECURE_COOKIES=true when serving behind HTTPS. Sessions are in memory and do not survive an app restart, so sign in again; account/library data persist.

Run auth.http first, then songs.http/playlists.http. The examples use fictional local credentials and store only the CSRF token in client variables. There are no bootstrap/default user accounts. The interface, email verification/recovery, distributed sessions, operational abuse controls and public deployment remain later work.

## Ownership and legacy data

All song/playlist operations resolve the current authenticated immutable account ID and query only that owner's records, including filtered/paginated totals. Other owners' IDs return 404 for direct and indirect membership requests. Request fields cannot choose an owner.

V2 creates app_user and adds owner_id columns. Composite membership foreign keys enforce that non-null owners agree with both parent playlist and song. New API records always receive the current owner. The session principal holds the immutable account ID rather than a reusable email; deleting/re-registering an email cannot revive an older session.

Existing owner-NULL records are preserved but inaccessible to every account. The first signup never claims them. After a backup and with the app stopped, explicitly assign the remaining legacy library to an existing selected account:

    psql [your connection options] -v owner_email='your-existing-account@example.com' -f scripts/assign_legacy_owner.sql

The operator-only script verifies exactly one matching account, updates only unassigned rows in a transaction and rolls back inconsistent memberships. It leaves already-owned data untouched. No developer database has been assigned or migrated by this task. The saved artist schema still has the compatibility limits described in migrations.md.

## Deletion policy

DELETE /api/auth/me requires the current password and CSRF. In one transaction it deletes only that account's memberships, playlists, songs, then the account. It preserves other owners and unassigned legacy data. The current session is invalidated; any other session is rejected on its next library/account operation because the immutable account ID no longer exists. Reusing the email cannot change that result.

Journal entries follow the same owner boundary and are deleted before songs during account deletion. V4 personal tags follow the owner boundary through composite foreign keys; deleting an entry or tag removes its memberships, and deleting an account removes its tags. Inbox/provider tables remain future work and must preserve this child-before-parent order.

## Private journal API

`/api/entries` supports POST and bounded GET listing (`page=0`, `size=20`, maximum 100; optional owned `songId` and combined journal filters). `/api/entries/{id}` supports GET, PUT replacement and DELETE. Mutations require the session and CSRF token. Bodies contain `songId`, optional `entryDate` (ISO YYYY-MM-DD), optional whole-star `rating` (1–5) and optional `note` (maximum 2,000 UTF-16 code units, matching the browser/Java limits). Null or omitted rating means unrated; null/blank note clears writing. A nonblank note retains whitespace and line breaks. PUT replaces the editable reflection fields. For tag selection, optional `tagIds` is an exception: omitted/null preserves the existing selection, while `[]` clears it.

Each saved reflection has its own ID, and multiple reflections on one song are allowed. Entry dates are calendar dates without time-zone conversion; the UI sends today in the device's local calendar by default. An API request omitting the date defaults to the server's UTC calendar date. Supported years are 0001–9999. Server-created `createdAt`/`updatedAt` timestamps are UTC instants; clients cannot provide them or ownership. Listing orders by entryDate descending, then ID descending for stable same-day pagination. Editing preserves createdAt and updates updatedAt.

Songs referenced by entries are protected from deletion: delete their journal entries deliberately first. Deleting an entry preserves its song, other reflections and playlists. Account deletion removes that account's entries as part of the existing transaction. Private notes/ratings are not part of song or playlist responses and are not exported to Spotify.

## Personal tags and journal filters

Tags are private descriptions of journal entries, separate from song genres. Every endpoint resolves the authenticated account; requests cannot supply ownership.

- GET /api/tags lists tags ordered by case-folded name then ID, with the same pagination headers as entries (default page 0, size 20; maximum size 100).
- POST /api/tags takes `{"name":"Hopeful"}` and returns 201. GET/PUT/DELETE /api/tags/{id} read, rename or remove that tag. PUT takes the same name body. DELETE returns 204 and unlinks the tag without deleting reflections or songs.
- GET /api/entries/{id}/tags lists the selected tags. PUT replaces all selections atomically with `{"tagIds":[1,2]}`; an empty array clears selection. The maximum is 20 distinct positive tag IDs per entry. A nonexistent or other-owner entry/tag returns 404; an invalid selection returns 400 and leaves prior selections intact.
- Tag names strip leading/trailing Java whitespace, preserve internal spacing and spelling, and accept 1–60 UTF-16 code units without control characters. Duplicate names within an account compare using PostgreSQL lower() in the database collation and return 409. Different accounts may use the same name.
- Tags and memberships are stored by Flyway V4. Composite foreign keys enforce the same owner at both ends even if an application check fails. Renaming a tag preserves its ID and membership; deleting a tag or entry unlinks only the relevant membership. Existing notes, dates, ratings and songs are unchanged.
- The journal editor and tag manager use these endpoints. Entry GET/list responses include `tags` (array of ID/name pairs). POST/PUT entries may include `tagIds`; saving tags and the reflection is atomic. A failed selection leaves the original note/rating unchanged. GET /api/entries also accepts optional `q` (literal case-insensitive substring of title, artist, note or tag name; max 200), inclusive `from`/`until` ISO calendar dates, and repeated `tagId` parameters (all selected owned tags must match). Filters combine with AND and keep date/ID ordering and bounded pagination. Browser/Java CI verification is pending on this draft.

## Follow the code

- config/SecurityConfig: BCrypt, email lookup, immutable principal, CSRF, JSON login/logout/security errors.
- controllers/AccountController: CSRF, registration, current account and password-confirmed deletion. Spring Security's filter handles login/logout.
- services/AccountService: hash/register/duplicate handling and transactional account deletion.
- security/CurrentAccount: resolve the authenticated ID against the database for each operation.
- Song/playlist services/repositories: scoped queries and server-controlled owner assignment.
- db/migration/V2__accounts_and_library_ownership.sql: account/owner schema and membership ownership constraints.

AccountSecurityTests uses real login sessions/filters without a default authenticated principal. It checks password/response safety, CSRF/session rotation/logout, invalid/duplicate/concurrent registration, two-user direct/indirect access, owner injection, database constraints, legacy quarantine and account deletion/stale-session rejection even after email reuse. Existing song/playlist tests use an isolated fixture principal plus CSRF and keep their original behavior checks. Migration tests check V2 preservation/explicit assignment. The real-server walkthrough checks cookies, two-user isolation, logout, login after restart and data persistence.

References: [Spring form login](https://docs.spring.io/spring-security/reference/7.1/servlet/authentication/passwords/form.html), [CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html), [password storage](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html).

## Recorded verification

[Run 47848204385](https://github.com/Unathi07/sonara/actions/runs/47848204385) passed all 151 tests on implementation commit b9a60ed812219c1aaad218154210b53e7d60e952, including 15 real-session security cases, 43 playlist cases, five migration cases and all existing song checks. The PR records the real-server job outcome and final-commit verification. Subsequent documentation changes do not alter the implementation. The Windows host disconnected; no live developer database was adopted or assigned, and IntelliJ synchronization is pending reconnection.
