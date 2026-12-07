// The browser handles the session cookie. JavaScript keeps only the CSRF token in memory.
const $ = (id) => document.getElementById(id);
let csrf;
let page = 0;
let totalPages = 0;
let requestVersion = 0;
let editingSongId = null;
let deletingSong = null;
let deleteTrigger = null;
let mutationPending = false;

function message(text) { $('message').textContent = text; }
function signedIn(account) {
  $('auth').hidden = !!account;
  $('library').hidden = !account;
  $('account').hidden = !account;
  $('account-email').textContent = account?.email ?? '';
  if (!account) {
    $('songs').replaceChildren();
    closeSongEditor(false);
    closeDeleteDialog();
  }
}

async function api(path, options = {}) {
  const response = await fetch(path, { credentials: 'same-origin', ...options });
  const body = response.status === 204 ? null : await response.json();
  if (!response.ok) {
    if (response.status === 401 && !path.endsWith('/login')) signedIn(null);
    const details = Object.values(body.errors ?? {}).join(' ');
    throw new Error(details || body.message || 'Something went wrong. Please try again.');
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
    // Deleting the last song on a page can remove that page entirely.
    if (page > 0 && page >= totalPages) {
      page = Math.max(0, totalPages - 1);
      return await loadSongs();
    }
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
      const actions = document.createElement('div'); actions.className = 'actions';
      const edit = document.createElement('button'); edit.type = 'button'; edit.className = 'secondary'; edit.textContent = 'Edit';
      edit.setAttribute('aria-label', `Edit ${song.title}`);
      edit.disabled = mutationPending;
      edit.addEventListener('click', () => openSongEditor(song));
      const remove = document.createElement('button'); remove.type = 'button'; remove.className = 'secondary'; remove.textContent = 'Delete';
      remove.setAttribute('aria-label', `Delete ${song.title}`);
      remove.disabled = mutationPending;
      remove.addEventListener('click', () => openDeleteDialog(song, remove));
      actions.append(edit, remove);
      copy.append(title, artist, details, actions); card.append(cover, copy); $('songs').append(card);
    });
    $('page-info').textContent = totalPages ? `Page ${page + 1} of ${totalPages}` : 'No songs';
    $('previous').disabled = page === 0;
    $('next').disabled = page + 1 >= totalPages;
    message(`${headers.get('X-Total-Count')} songs in this view.`);
  } catch (error) { if (version === requestVersion) message(`${error.message} You can retry with Search.`); }
  finally { if (version === requestVersion) $('songs').setAttribute('aria-busy', 'false'); }
}

function closeSongEditor(restoreFocus = true) {
  editingSongId = null;
  $('song-editor').hidden = true;
  $('add-song').setAttribute('aria-expanded', 'false');
  $('song-form').reset();
  for (const id of ['song-title', 'song-artist']) $(id).setCustomValidity('');
  $('song-message').textContent = '';
  if (restoreFocus) $('add-song').focus();
}

function openSongEditor(song = null) {
  if (mutationPending) return;
  closeSongEditor(false);
  editingSongId = song?.id ?? null;
  $('song-editor-heading').textContent = song ? 'Edit your song' : 'Keep a song';
  $('save-song').textContent = song ? 'Save changes' : 'Save song';
  if (song) {
    $('song-title').value = song.title;
    $('song-artist').value = song.artist;
    $('song-genre').value = song.genre ?? '';
    $('song-duration').value = song.durationSeconds;
  }
  $('song-editor').hidden = false;
  $('add-song').setAttribute('aria-expanded', 'true');
  $('song-title').focus();
}

function setMutationPending(pending) {
  mutationPending = pending;
  document.querySelectorAll('#song-form input, #song-form button, #songs button, #delete-dialog button, #add-song, #sign-out')
    .forEach(control => control.disabled = pending);
}

function openDeleteDialog(song, trigger) {
  if (mutationPending) return;
  deletingSong = song;
  deleteTrigger = trigger;
  $('delete-description').textContent = `Delete “${song.title}” by ${song.artist} from your library? This cannot be undone.`;
  $('delete-message').textContent = '';
  $('delete-dialog').showModal();
}

function closeDeleteDialog() {
  $('delete-dialog').close();
  deletingSong = null;
  $('delete-message').textContent = '';
}

$('cancel-delete').addEventListener('click', closeDeleteDialog);
$('delete-dialog').addEventListener('cancel', event => {
  if (mutationPending) event.preventDefault();
});
$('delete-dialog').addEventListener('close', () => {
  deletingSong = null;
  if (!$('library').hidden) (deleteTrigger?.isConnected ? deleteTrigger : $('add-song')).focus();
  deleteTrigger = null;
});
$('confirm-delete').addEventListener('click', async () => {
  if (mutationPending || !deletingSong) return;
  const song = deletingSong;
  setMutationPending(true);
  $('delete-message').textContent = 'Deleting your song…';
  try {
    await refreshCsrf();
    await api(`/api/songs/${song.id}`, { method: 'DELETE', headers: { [csrf.headerName]: csrf.token } });
    if (editingSongId === song.id) closeSongEditor(false);
    closeDeleteDialog();
    await loadSongs();
    message(`Deleted “${song.title}”. ${$('message').textContent}`);
  } catch (error) {
    $('delete-message').textContent = error instanceof TypeError
      ? 'Could not confirm deletion. Close this dialog and search your library before trying again.' : error.message;
  } finally {
    setMutationPending(false);
    if ($('delete-dialog').open) $('cancel-delete').focus();
    else if (!$('library').hidden) $('add-song').focus();
  }
});

$('add-song').addEventListener('click', () => {
  if (mutationPending) return;
  if (!$('song-editor').hidden) { closeSongEditor(); return; }
  openSongEditor();
});
$('cancel-song').addEventListener('click', () => closeSongEditor());
$('song-form').addEventListener('submit', async event => {
  event.preventDefault();
  if (mutationPending) return;
  // Native required validation accepts spaces, so check trimmed text as well.
  for (const id of ['song-title', 'song-artist']) {
    $(id).setCustomValidity($(id).value.trim() ? '' : 'Enter a title or artist, rather than spaces.');
  }
  if (!$('song-form').reportValidity()) return;
  const song = {
    title: $('song-title').value.trim(),
    artist: $('song-artist').value.trim(),
    genre: $('song-genre').value.trim(),
    durationSeconds: Number($('song-duration').value)
  };
  const songId = editingSongId;
  setMutationPending(true);
  $('song-message').textContent = 'Saving your song…';
  try {
    await refreshCsrf();
    await api(songId === null ? '/api/songs' : `/api/songs/${songId}`, {
      method: songId === null ? 'POST' : 'PUT',
      headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token },
      body: JSON.stringify(song)
    });
    closeSongEditor(false);
    // Clear filters so the refreshed library includes the new song.
    $('search-form').reset();
    page = 0;
    await loadSongs();
    message(`Saved “${song.title}”. ${$('message').textContent}`);
  } catch (error) {
    $('song-message').textContent = error instanceof TypeError
      ? 'Could not confirm the save. Check your library before trying again; your details are still here.'
      : error.message;
  } finally {
    setMutationPending(false);
    if ($('song-editor').hidden && !$('library').hidden) $('add-song').focus();
  }
});
for (const id of ['song-title', 'song-artist']) {
  $(id).addEventListener('input', () => $(id).setCustomValidity(''));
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
