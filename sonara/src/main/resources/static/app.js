// The browser handles the session cookie. JavaScript keeps only the CSRF token in memory.
const $ = (id) => document.getElementById(id);
let csrf;
let page = 0;
let totalPages = 0;
let requestVersion = 0;

function message(text) { $('message').textContent = text; }
function signedIn(account) {
  $('auth').hidden = !!account;
  $('library').hidden = !account;
  $('account').hidden = !account;
  $('account-email').textContent = account?.email ?? '';
  if (!account) $('songs').replaceChildren();
}

async function api(path, options = {}) {
  const response = await fetch(path, { credentials: 'same-origin', ...options });
  const body = response.status === 204 ? null : await response.json();
  if (!response.ok) {
    if (response.status === 401 && !path.endsWith('/login')) signedIn(null);
    throw new Error(body.message ?? 'Something went wrong. Please try again.');
  }
  return { body, headers: response.headers };
}

async function refreshCsrf() { csrf = (await api('/api/auth/csrf')).body; }

async function authenticate(register = false) {
  if (!$('auth-form').reportValidity()) return;
  const email = $('email').value;
  const password = $('password').value;
  if (register && password.length < 12) { message('Use at least 12 characters for your new password.'); return; }
  $('auth-form').querySelectorAll('button').forEach(b => b.disabled = true);
  message(register ? 'Creating your space…' : 'Signing in…');
  try {
    await refreshCsrf();
    if (register) await api('/api/auth/register', { method: 'POST', headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token }, body: JSON.stringify({ email, password }) });
    const { body } = await api('/api/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded', [csrf.headerName]: csrf.token }, body: new URLSearchParams({ email, password }) });
    $('password').value = '';
    await refreshCsrf();
    signedIn(body);
    page = 0;
    await loadSongs();
  } catch (error) { message(error.message); }
  finally { $('auth-form').querySelectorAll('button').forEach(b => b.disabled = false); }
}

async function loadSongs() {
  const version = ++requestVersion;
  $('songs').setAttribute('aria-busy', 'true');
  $('previous').disabled = $('next').disabled = true;
  message('Finding your songs…');
  try {
    const query = new URLSearchParams({ q: $('query').value, genre: $('genre').value, page, size: 12 });
    const { body: songs, headers } = await api(`/api/songs?${query}`);
    if (version !== requestVersion) return; // Ignore an older search that finished late.
    totalPages = Number(headers.get('X-Total-Pages'));
    $('songs').replaceChildren();
    if (!songs.length) {
      const empty = document.createElement('p');
      empty.className = 'empty';
      empty.textContent = $('query').value || $('genre').value ? 'No songs match this search. Try another title, artist or genre.' : 'Your library is quiet for now. Saved songs will appear here.';
      $('songs').append(empty);
    }
    songs.forEach(song => {
      const card = document.createElement('article'); card.className = 'song-card';
      const cover = document.createElement('img'); cover.src = '/covers/warm-waves.svg'; cover.alt = ''; // Decorative original art, not album artwork.
      const copy = document.createElement('div'); copy.className = 'song-copy';
      const title = document.createElement('h3'); title.textContent = song.title;
      const artist = document.createElement('p'); artist.textContent = song.artist;
      const details = document.createElement('p');
      details.textContent = `${song.genre || 'Uncategorised'} · ${Math.floor(song.durationSeconds / 60)}:${String(song.durationSeconds % 60).padStart(2, '0')}`;
      copy.append(title, artist, details); card.append(cover, copy); $('songs').append(card);
    });
    $('page-info').textContent = totalPages ? `Page ${page + 1} of ${totalPages}` : 'No songs';
    $('previous').disabled = page === 0;
    $('next').disabled = page + 1 >= totalPages;
    message(`${headers.get('X-Total-Count')} songs in this view.`);
  } catch (error) { if (version === requestVersion) message(`${error.message} You can retry with Search.`); }
  finally { if (version === requestVersion) $('songs').setAttribute('aria-busy', 'false'); }
}

$('auth-form').addEventListener('submit', event => { event.preventDefault(); authenticate(); });
$('register').addEventListener('click', () => authenticate(true));
$('search-form').addEventListener('submit', event => { event.preventDefault(); page = 0; loadSongs(); });
$('previous').addEventListener('click', () => { if (page > 0) { page--; loadSongs(); } });
$('next').addEventListener('click', () => { if (page + 1 < totalPages) { page++; loadSongs(); } });
$('sign-out').addEventListener('click', async () => {
  $('sign-out').disabled = true;
  try {
    await refreshCsrf();
    await api('/api/auth/logout', { method: 'POST', headers: { [csrf.headerName]: csrf.token } });
    requestVersion++; signedIn(null); message('You’re signed out. See you soon.');
  } catch (error) { message(error.message); }
  finally { $('sign-out').disabled = false; }
});

try { signedIn((await api('/api/auth/me')).body); await refreshCsrf(); await loadSongs(); }
catch { signedIn(null); message('Sign in to open your library.'); }
