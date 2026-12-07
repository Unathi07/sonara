# Building Sonara's interface, one working step at a time

The first slice uses plain HTML, CSS and JavaScript, served by Spring Boot from `sonara/src/main/resources/static`. No separate frontend server or npm build is required. Start the backend normally and open http://localhost:8080. Existing database adoption still requires the documented backup/compatibility checks in migrations.md; this change does not run them on your database.

## Three files, three jobs

| File | Job | First concept to inspect |
| --- | --- | --- |
| index.html | Page structure, labelled forms and containers | An element's id lets JavaScript find it |
| styles.css | Colours, spacing, layout and narrow-screen rules | CSS variables name shared theme colours; Grid/Flexbox arrange elements |
| app.js | Events, session-aware API calls and safe rendering | addEventListener connects an interaction to a function; fetch calls Java |

For example, HTML's button with id `register` is found by `document.getElementById('register')`. JavaScript attaches a click listener and runs authenticate(true). That function reads the inputs, fetches a CSRF token and POSTs to the existing registration/login endpoints. CSS styles buttons independently from that behavior.

`async` functions can wait for network responses with `await`. URLSearchParams safely encodes search/form values. JSON.stringify converts a JavaScript object into JSON for the Java request DTO. The browser manages its HttpOnly session cookie; JavaScript keeps the CSRF token only in memory and refreshes it after login.

Library results come from the real /api/songs endpoint, with search/genre/page/size and count headers. textContent displays titles/artists as text rather than executable HTML. A request number ignores an older search response that arrives late. Empty/loading/failure states use real results; there are no invented songs or placeholder journal controls.

The theme follows the approved cream/charcoal/burnt-orange design with original decorative Sonara art. Labels, visible keyboard focus, a skip link, status announcements and a mobile layout are included. No animation is required. Full browser/keyboard verification remains pending; the integration test checks public assets and continued private API protection.

This is a focused first slice of #7, with a minimal entry form so the protected Library can be used. Song creation/editing/deletion, full account UX (#10), collection screens (#8) and browser acceptance checks remain to follow. Do not close #7 or #10 based on this slice alone.
