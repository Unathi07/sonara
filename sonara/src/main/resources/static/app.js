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
let currentAccount = null;
let activeView = 'journal';
let entryPage = 0, entryPages = 0, entryVersion = 0;
let entrySong = null, editingEntryId = null, deletingEntry = null;
let choosingEntrySong = false, focusEntryDateOnView = false;
let entryBaseline = null, pendingEntryAction = null, entryLoading = false;
let playlistPage = 0, playlistPages = 0, playlistVersion = 0;
let detailVersion = 0, pickerVersion = 0, pickerPage = 0, pickerPages = 0;
let selectedPlaylist = null, editingPlaylistId = null;
const covers = { WARM_WAVES: 'warm-waves', LAVENDER_DUSK: 'lavender-dusk', SAGE_LINES: 'sage-lines' };

function message(text) { $('message').textContent = text; }
function signedIn(account) {
  currentAccount = account;
  $('auth').hidden = !!account;
  $('library').hidden = !account;
  $('account').hidden = !account;
  $('account-email').textContent = account?.email ?? '';
  $('settings-email').textContent = account?.email ?? '';
  $('soundtracks').hidden = $('settings').hidden = true;
  $('journal').hidden = true;
  if (!account) {
    requestVersion++; playlistVersion++; detailVersion++; pickerVersion++;
    entryVersion++; entryPage = 0; entryPages = 0; choosingEntrySong = false; entryLoading = false;
    pendingEntryAction = null; $('entry-draft-dialog').close(); $('retry-entries').hidden = true;
    $('entry-list').setAttribute('aria-busy', 'false');
    $('entry-list').replaceChildren(); closeEntryEditor(false); deletingEntry = null; $('entry-delete-dialog').close();
    for (const id of ['entry-message', 'entry-page', 'entry-delete-description', 'entry-delete-message']) $(id).textContent = '';
    $('playlist-list').replaceChildren(); $('playlist-tracks').replaceChildren(); $('picker-results').replaceChildren();
    $('playlist-detail').hidden = true; selectedPlaylist = null;
    $('playlist-detail-heading').textContent = ''; $('playlist-context-copy').textContent = '';
    $('playlist-period').textContent = ''; $('track-message').textContent = '';
    $('search-form').reset(); $('picker-form').reset();
    page = 0; playlistPage = 0; pickerPage = 0;
    closePlaylistEditor(); $('playlist-delete-dialog').close(); clearAccountDeletion();
    for (const id of ['playlist-message', 'playlist-delete-description', 'delete-description', 'playlist-page', 'picker-page']) $(id).textContent = '';
    $('songs').replaceChildren();
    closeSongEditor(false);
    closeDeleteDialog();
  }
}

async function api(path, options = {}) {
  const response = await fetch(path, { credentials: 'same-origin', ...options });
  const body = response.status === 204 ? null : await response.json();
  if (!response.ok) {
    if (response.status === 401 && !path.endsWith('/login') && !(path === '/api/auth/me' && options.method === 'DELETE')) signedIn(null);
    const details = Object.values(body.errors ?? {}).join(' ');
    const error = new Error(details || body.message || 'Something went wrong. Please try again.');
    error.status = response.status;
    throw error;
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
    await showView();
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
      const log = actionButton('Log reflection', () => openEntryEditor(song));
      log.setAttribute('aria-label', `Log reflection on ${song.title}`);
      actions.append(log, edit, remove);
      copy.append(title, artist, details, actions); card.append(cover, copy); $('songs').append(card);
    });
    $('page-info').textContent = totalPages ? `Page ${page + 1} of ${totalPages}` : 'No songs';
    $('previous').disabled = page === 0;
    $('next').disabled = page + 1 >= totalPages;
    message(`${headers.get('X-Total-Count')} songs in this view.${choosingEntrySong ? ' Choose a song and select Log reflection, or add a song to your Library first.' : ''}`);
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
  document.querySelectorAll('#song-form input, #song-form button, #songs button, #delete-dialog button, #add-song, #sign-out, #soundtracks button, #soundtracks input, #soundtracks select, #soundtracks textarea, #playlist-delete-dialog button, #delete-account-form input, #delete-account-form button, #journal input, #journal textarea, #journal button, #entry-delete-dialog button, #entry-draft-dialog button')
    .forEach(control => control.disabled = pending);
  if (!pending) {
    $('entry-previous').disabled = entryLoading || entryPages === 0 || entryPage === 0;
    $('entry-next').disabled = entryLoading || entryPage + 1 >= entryPages;
    $('playlist-previous').disabled = playlistPage === 0;
    $('playlist-next').disabled = playlistPage + 1 >= playlistPages;
    $('picker-previous').disabled = pickerPage === 0;
    $('picker-next').disabled = pickerPage + 1 >= pickerPages;
    document.querySelectorAll('[data-unavailable="true"]').forEach(control => control.disabled = true);
    const route = location.hash.slice(1);
    if (currentAccount && ['journal', 'library', 'soundtracks', 'settings'].includes(route) && route !== activeView) showView();
  }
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
$('sign-out').addEventListener('click', () => requestEntryDiscard(signOut));
async function signOut() {
  setMutationPending(true);
  try {
    await refreshCsrf();
    await api('/api/auth/logout', { method: 'POST', headers: { [csrf.headerName]: csrf.token } });
    requestVersion++; signedIn(null); message('You’re signed out. See you soon.');
  } catch (error) { message(error.message); }
  finally { setMutationPending(false); }
}


function clearAccountDeletion() {
  $('delete-account-form').reset(); $('account-deletion').open = false; $('account-message').textContent = '';
}
async function showView() {
  const route = location.hash.slice(1);
  activeView = ['journal', 'library', 'soundtracks', 'settings'].includes(route) ? route : 'journal';
  requestVersion++; playlistVersion++; detailVersion++; pickerVersion++;
  for (const view of ['journal', 'library', 'soundtracks', 'settings']) $(view).hidden = !currentAccount || view !== activeView;
  document.querySelectorAll('nav a').forEach(link => {
    if (link.hash === '#' + activeView) link.setAttribute('aria-current', 'page');
    else link.removeAttribute('aria-current');
  });
  if (activeView !== 'settings') clearAccountDeletion();
  if (!currentAccount) { message('Sign in to open your space.'); return; }
  message('');
  if (activeView !== 'library') choosingEntrySong = false;
  if (activeView === 'journal') {
    if (focusEntryDateOnView && !$('entry-editor').hidden) $('entry-date').focus();
    focusEntryDateOnView = false;
    await loadEntries();
  }
  if (activeView === 'library') await loadSongs();
  if (activeView === 'soundtracks') {
    await loadPlaylists();
    if (selectedPlaylist) await openPlaylist(selectedPlaylist.id, false);
  }
}
window.addEventListener('hashchange', () => { if (!mutationPending) showView(); });
document.querySelectorAll('nav a').forEach(link => link.addEventListener('click', event => {
  if (mutationPending) event.preventDefault();
  else if (link.hash === location.hash) { event.preventDefault(); showView(); }
}));
function element(tag, text, className = '') {
  const node = document.createElement(tag);
  if (text !== undefined) node.textContent = text;
  if (className) node.className = className;
  return node;
}
function actionButton(label, handler, unavailable = false) {
  const button = element('button', label, 'secondary'); button.type = 'button';
  button.dataset.unavailable = String(unavailable); button.disabled = mutationPending || unavailable;
  button.addEventListener('click', handler); return button;
}
function coverPath(preset) { return '/covers/' + (covers[preset] ?? covers.WARM_WAVES) + '.svg'; }
function updateCoverPreview() {
  $('cover-preview').src = coverPath($('playlist-cover').value);
  $('cover-preview').alt = $('playlist-cover').selectedOptions[0].textContent + ' cover preview';
}
$('playlist-cover').addEventListener('change', updateCoverPreview);
async function loadPlaylists() {
  const version = ++playlistVersion;
  $('playlist-message').textContent = 'Finding your soundtracks…';
  $('playlist-previous').disabled = $('playlist-next').disabled = true;
  try {
    const { body, headers } = await api('/api/playlists?page=' + playlistPage + '&size=12');
    if (version !== playlistVersion) return;
    playlistPages = Number(headers.get('X-Total-Pages'));
    if (playlistPage > 0 && playlistPage >= playlistPages) { playlistPage = Math.max(0, playlistPages - 1); return await loadPlaylists(); }
    $('playlist-list').replaceChildren();
    if (!body.length) $('playlist-list').append(element('p', 'No soundtracks yet. Create one for a chapter, a mood or a moment.', 'empty'));
    body.forEach(playlist => {
      const card = element('article', undefined, 'song-card'), image = element('img'), copy = element('div', undefined, 'song-copy');
      image.src = coverPath(playlist.coverPreset); image.alt = '';
      copy.append(element('h3', playlist.name), element('p', playlist.context ?? ''), actionButton('Open ' + playlist.name, () => openPlaylist(playlist.id)));
      card.append(image, copy); $('playlist-list').append(card);
    });
    $('playlist-page').textContent = playlistPages ? 'Page ' + (playlistPage + 1) + ' of ' + playlistPages : 'No soundtracks';
    $('playlist-message').textContent = headers.get('X-Total-Count') + ' soundtracks in your space.';
    $('playlist-previous').disabled = mutationPending || playlistPage === 0;
    $('playlist-next').disabled = mutationPending || playlistPage + 1 >= playlistPages;
  } catch (error) { if (version === playlistVersion) $('playlist-message').textContent = error.message + ' Reopen Life soundtracks to retry.'; }
}
$('playlist-previous').addEventListener('click', () => { if (playlistPage > 0) { playlistPage--; loadPlaylists(); } });
$('playlist-next').addEventListener('click', () => { if (playlistPage + 1 < playlistPages) { playlistPage++; loadPlaylists(); } });
function closePlaylistEditor() {
  editingPlaylistId = null; $('playlist-editor').hidden = true; $('playlist-form').reset();
  $('playlist-name').setCustomValidity(''); $('playlist-end').setCustomValidity(''); $('playlist-form-message').textContent = '';
}
function openPlaylistEditor(playlist = null) {
  if (mutationPending) return;
  closePlaylistEditor(); editingPlaylistId = playlist?.id ?? null;
  $('playlist-editor-heading').textContent = playlist ? 'Edit your soundtrack' : 'Create a soundtrack';
  $('playlist-name').value = playlist?.name ?? ''; $('playlist-context').value = playlist?.context ?? '';
  $('playlist-start').value = playlist?.startsOn ?? ''; $('playlist-end').value = playlist?.endsOn ?? '';
  $('playlist-cover').value = playlist?.coverPreset ?? 'WARM_WAVES';
  updateCoverPreview(); $('playlist-editor').hidden = false; $('playlist-name').focus();
}
$('new-playlist').addEventListener('click', () => openPlaylistEditor());
$('edit-playlist').addEventListener('click', () => { if (selectedPlaylist) openPlaylistEditor(selectedPlaylist); });
$('cancel-playlist').addEventListener('click', () => { closePlaylistEditor(); $('new-playlist').focus(); });
for (const id of ['playlist-name', 'playlist-start', 'playlist-end']) $(id).addEventListener('input', () => {
  $('playlist-name').setCustomValidity(''); $('playlist-end').setCustomValidity('');
});
$('playlist-form').addEventListener('submit', async event => {
  event.preventDefault(); if (mutationPending) return;
  $('playlist-name').setCustomValidity($('playlist-name').value.trim() ? '' : 'Give your soundtrack a name.');
  $('playlist-end').setCustomValidity($('playlist-start').value && $('playlist-end').value && $('playlist-end').value < $('playlist-start').value ? 'Choose an end date on or after the start date.' : '');
  if (!$('playlist-form').reportValidity()) return;
  const id = editingPlaylistId;
  const details = { name: $('playlist-name').value.trim(), context: $('playlist-context').value.trim(), startsOn: $('playlist-start').value || null, endsOn: $('playlist-end').value || null, coverPreset: $('playlist-cover').value };
  setMutationPending(true); $('playlist-form-message').textContent = 'Saving your soundtrack…';
  try {
    await refreshCsrf();
    const { body } = await api(id === null ? '/api/playlists' : '/api/playlists/' + id, { method: id === null ? 'POST' : 'PUT', headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token }, body: JSON.stringify(details) });
    closePlaylistEditor(); selectedPlaylist = body; renderPlaylist();
    playlistPage = 0; await loadPlaylists(); pickerPage = 0; await loadPicker();
    $('playlist-message').textContent = 'Saved “' + body.name + '”.';
  } catch (error) { $('playlist-form-message').textContent = error instanceof TypeError ? 'Could not confirm the save. Check your soundtracks before retrying; your details are still here.' : error.message; }
  finally { setMutationPending(false); if ($('playlist-editor').hidden && currentAccount && activeView === 'soundtracks') $('playlist-detail-heading').focus(); }
});
async function openPlaylist(id, focus = true) {
  if (mutationPending) return;
  const version = ++detailVersion; $('track-message').textContent = ''; $('playlist-message').textContent = 'Opening your soundtrack…';
  try {
    const { body } = await api('/api/playlists/' + id);
    if (version !== detailVersion) return;
    selectedPlaylist = body; renderPlaylist(); pickerPage = 0; await loadPicker();
    if (version !== detailVersion) return;
    $('playlist-message').textContent = '';
    if (focus) $('playlist-detail-heading').focus();
  } catch (error) { if (version === detailVersion) { $('playlist-message').textContent = error.message; if (error.status === 404) { selectedPlaylist = null; $('playlist-detail').hidden = true; } } }
}
function renderPlaylist() {
  if (!selectedPlaylist || !currentAccount) return;
  const playlist = selectedPlaylist;
  $('playlist-detail').hidden = false; $('playlist-detail-heading').textContent = playlist.name;
  $('detail-cover').src = coverPath(playlist.coverPreset); $('playlist-context-copy').textContent = playlist.context ?? '';
  $('playlist-period').textContent = [playlist.startsOn ? 'From ' + playlist.startsOn : '', playlist.endsOn ? 'Until ' + playlist.endsOn : ''].filter(Boolean).join(' · ');
  $('playlist-tracks').replaceChildren();
  if (!playlist.songs.length) $('playlist-tracks').append(element('li', 'Your soundtrack is quiet for now. Add a song below.'));
  playlist.songs.forEach((track, index) => {
    const row = element('li'), actions = element('div', undefined, 'actions');
    const up = actionButton('Move up', () => moveTrack(index, -1), index === 0); up.setAttribute('aria-label', 'Move ' + track.song.title + ' up');
    const down = actionButton('Move down', () => moveTrack(index, 1), index === playlist.songs.length - 1); down.setAttribute('aria-label', 'Move ' + track.song.title + ' down');
    const remove = actionButton('Remove from soundtrack', () => changeTracks('remove', track.song.id)); remove.setAttribute('aria-label', 'Remove ' + track.song.title + ' from soundtrack');
    actions.append(up, down, remove); row.append(element('strong', track.song.title), element('p', track.song.artist), actions); $('playlist-tracks').append(row);
  });
}
$('close-playlist').addEventListener('click', () => {
  detailVersion++; pickerVersion++; selectedPlaylist = null; $('playlist-detail').hidden = true; closePlaylistEditor(); $('soundtracks-heading').focus();
});
async function loadPicker() {
  if (!selectedPlaylist) return;
  const id = selectedPlaylist.id, version = ++pickerVersion;
  $('picker-previous').disabled = $('picker-next').disabled = true;
  try {
    const query = new URLSearchParams({ q: $('picker-query').value, page: pickerPage, size: 12 });
    const { body, headers } = await api('/api/songs?' + query);
    if (version !== pickerVersion || selectedPlaylist?.id !== id) return;
    pickerPages = Number(headers.get('X-Total-Pages'));
    if (pickerPage > 0 && pickerPage >= pickerPages) { pickerPage = Math.max(0, pickerPages - 1); return await loadPicker(); }
    const added = new Set(selectedPlaylist.songs.map(track => track.song.id)); $('picker-results').replaceChildren();
    if (!body.length) $('picker-results').append(element('p', 'No songs found. Add a song in your Library or try another search.', 'empty'));
    body.forEach(song => {
      const row = element('div', undefined, 'picker-row'), copy = element('div'); copy.append(element('strong', song.title), element('p', song.artist));
      const add = actionButton(added.has(song.id) ? 'Added' : 'Add', () => changeTracks('add', song.id), added.has(song.id));
      add.setAttribute('aria-label', (added.has(song.id) ? 'Already added ' : 'Add ') + song.title);
      row.append(copy, add); $('picker-results').append(row);
    });
    $('picker-page').textContent = pickerPages ? 'Page ' + (pickerPage + 1) + ' of ' + pickerPages : 'No songs';
    $('picker-previous').disabled = mutationPending || pickerPage === 0;
    $('picker-next').disabled = mutationPending || pickerPage + 1 >= pickerPages;
  } catch (error) { if (version === pickerVersion) $('track-message').textContent = error.message + ' Use Find songs to retry.'; }
}
$('picker-form').addEventListener('submit', event => { event.preventDefault(); pickerPage = 0; loadPicker(); });
$('picker-previous').addEventListener('click', () => { if (pickerPage > 0) { pickerPage--; loadPicker(); } });
$('picker-next').addEventListener('click', () => { if (pickerPage + 1 < pickerPages) { pickerPage++; loadPicker(); } });
async function changeTracks(action, songId, order = null) {
  if (mutationPending || !selectedPlaylist) return;
  const id = selectedPlaylist.id; setMutationPending(true); $('track-message').textContent = 'Saving your soundtrack…';
  try {
    await refreshCsrf();
    const path = action === 'order' ? '/api/playlists/' + id + '/songs/order' : '/api/playlists/' + id + '/songs' + (action === 'remove' ? '/' + songId : '');
    const options = { method: action === 'order' ? 'PUT' : action === 'remove' ? 'DELETE' : 'POST', headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token } };
    if (action !== 'remove') options.body = JSON.stringify(action === 'order' ? { songIds: order } : { songId });
    const result = await api(path, options); selectedPlaylist = result.body ?? (await api('/api/playlists/' + id)).body;
    renderPlaylist(); await loadPicker();
    $('track-message').textContent = action === 'remove' ? 'Removed from this soundtrack. The song is still in your Library.' : 'Soundtrack saved.';
  } catch (error) { $('track-message').textContent = error.message + ' Reopen this soundtrack to refresh before trying again.'; }
  finally { setMutationPending(false); if (currentAccount && activeView === 'soundtracks') $('playlist-detail-heading').focus(); }
}
function moveTrack(index, direction) {
  if (!selectedPlaylist || mutationPending) return;
  const order = selectedPlaylist.songs.map(track => track.song.id), next = index + direction;
  if (next < 0 || next >= order.length) return;
  [order[index], order[next]] = [order[next], order[index]]; changeTracks('order', null, order);
}
$('delete-playlist').addEventListener('click', () => {
  if (!selectedPlaylist || mutationPending) return;
  $('playlist-delete-description').textContent = 'Delete “' + selectedPlaylist.name + '”? This removes the soundtrack and its song list. Your songs stay in your Library.';
  $('playlist-delete-message').textContent = ''; $('playlist-delete-dialog').showModal();
});
$('keep-playlist').addEventListener('click', () => $('playlist-delete-dialog').close());
$('playlist-delete-dialog').addEventListener('cancel', event => { if (mutationPending) event.preventDefault(); });
$('confirm-delete-playlist').addEventListener('click', async () => {
  if (!selectedPlaylist || mutationPending) return;
  const id = selectedPlaylist.id; setMutationPending(true); $('playlist-delete-message').textContent = 'Deleting your soundtrack…';
  try {
    await refreshCsrf(); await api('/api/playlists/' + id, { method: 'DELETE', headers: { [csrf.headerName]: csrf.token } });
    selectedPlaylist = null; detailVersion++; pickerVersion++; $('playlist-detail').hidden = true;
    closePlaylistEditor(); $('playlist-delete-dialog').close(); await loadPlaylists();
    $('playlist-message').textContent = 'Soundtrack deleted. Your songs are still in your Library.';
  } catch (error) { $('playlist-delete-message').textContent = error.message; }
  finally { setMutationPending(false); if ($('playlist-delete-dialog').open) $('keep-playlist').focus(); else if (currentAccount) $('new-playlist').focus(); }
});
$('account-deletion').addEventListener('toggle', () => {
  if (!$('account-deletion').open && !mutationPending) { $('delete-account-form').reset(); $('account-message').textContent = ''; }
});
$('delete-account-form').addEventListener('submit', async event => {
  event.preventDefault(); if (mutationPending || !$('delete-account-form').reportValidity()) return;
  setMutationPending(true); $('account-message').textContent = 'Deleting your account…';
  try {
    await refreshCsrf();
    await api('/api/auth/me', { method: 'DELETE', headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token }, body: JSON.stringify({ password: $('delete-password').value }) });
    signedIn(null); history.replaceState(null, '', '#library'); await showView();
    message('Your account and music data have been deleted.');
  } catch (error) {
    if (error.status === 401) {
      try { await api('/api/auth/me'); } catch { message('Your session ended. Sign in again.'); }
    }
    if (currentAccount) $('account-message').textContent = error.message;
  } finally { $('delete-password').value = ''; setMutationPending(false); }
});

function localToday() {
  const date = new Date();
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
}
function updateNoteCount() { $('entry-note-count').textContent = `${$('entry-note').value.length} / 2000 characters`; }
$('entry-note').addEventListener('input', updateNoteCount);
// Keep the original form state in memory only. A changed draft may be discarded only deliberately.
function entryDraftState() {
  return { date: $('entry-date').value, rating: document.querySelector('[name="entry-rating"]:checked')?.value ?? '',
    note: $('entry-note').value };
}
function entryDraftChanged() {
  return entryBaseline !== null && JSON.stringify(entryDraftState()) !== JSON.stringify(entryBaseline);
}
function requestEntryDiscard(action) {
  if (mutationPending || pendingEntryAction) return;
  if (!entryDraftChanged()) { action(); return; }
  pendingEntryAction = action;
  $('entry-draft-dialog').showModal();
  $('keep-entry-draft').focus();
}
function keepEntryDraft() {
  pendingEntryAction = null; $('entry-draft-dialog').close();
  if (!currentAccount || $('entry-editor').hidden) return;
  if (activeView !== 'journal') { focusEntryDateOnView = true; location.hash = 'journal'; }
  else $('entry-note').focus();
}
$('keep-entry-draft').addEventListener('click', keepEntryDraft);
$('entry-draft-dialog').addEventListener('cancel', event => { event.preventDefault(); keepEntryDraft(); });
$('discard-entry-draft').addEventListener('click', () => {
  const action = pendingEntryAction; pendingEntryAction = null; $('entry-draft-dialog').close();
  if (currentAccount && action) action();
});
window.addEventListener('beforeunload', event => {
  if (currentAccount && entryDraftChanged() && !mutationPending) { event.preventDefault(); event.returnValue = ''; }
});
function closeEntryEditor(restoreFocus = true) {
  entryBaseline = null; editingEntryId = null; entrySong = null; focusEntryDateOnView = false; $('entry-editor').hidden = true;
  $('entry-form').reset(); $('entry-song-copy').textContent = ''; $('entry-form-message').textContent = ''; updateNoteCount();
  if (restoreFocus && currentAccount) $('journal-heading').focus();
}
function openEntryEditor(song, entry = null) {
  if (mutationPending) return;
  // Clicking the current entry resumes its draft, rather than resetting it.
  if (entry && entry.id === editingEntryId && entrySong) {
    if (activeView !== 'journal') { focusEntryDateOnView = true; location.hash = 'journal'; }
    else $('entry-note').focus();
    return;
  }
  requestEntryDiscard(() => openEntryEditorNow(song, entry));
}
function openEntryEditorNow(song, entry) {
  closeEntryEditor(false); entrySong = song; editingEntryId = entry?.id ?? null;
  $('entry-editor-heading').textContent = entry ? 'Edit this reflection' : 'Log a new reflection';
  $('save-entry').textContent = entry ? 'Save changes to entry' : 'Save entry';
  $('entry-song-copy').textContent = `${song.title} · ${song.artist}`;
  $('entry-date').value = entry?.entryDate ?? localToday();
  document.querySelectorAll('[name="entry-rating"]').forEach(radio => radio.checked = radio.value === String(entry?.rating ?? ''));
  $('entry-note').value = entry?.note ?? ''; updateNoteCount();
  entryBaseline = entryDraftState();
  $('entry-editor').hidden = false;
  if (activeView !== 'journal') {
    focusEntryDateOnView = true;
    location.hash = 'journal';
  } else $('entry-date').focus();
}
$('new-entry').addEventListener('click', () => requestEntryDiscard(() => {
  closeEntryEditor(false); choosingEntrySong = true; location.hash = 'library';
}));
$('cancel-entry').addEventListener('click', () => requestEntryDiscard(() => closeEntryEditor()));
$('entry-form').addEventListener('submit', async event => {
  event.preventDefault(); if (mutationPending || !entrySong || !$('entry-form').reportValidity()) return;
  const id = editingEntryId;
  const rating = document.querySelector('[name="entry-rating"]:checked').value;
  const details = { songId: entrySong.id, entryDate: $('entry-date').value, rating: rating ? Number(rating) : null, note: $('entry-note').value };
  setMutationPending(true); $('entry-form-message').textContent = 'Saving your reflection…';
  try {
    await refreshCsrf();
    await api(id === null ? '/api/entries' : `/api/entries/${id}`, { method: id === null ? 'POST' : 'PUT', headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token }, body: JSON.stringify(details) });
    closeEntryEditor(false); entryPage = 0; await loadEntries();
    $('entry-message').textContent = `Your reflection is saved. ${$('entry-message').textContent}`;
  } catch (error) {
    $('entry-form-message').textContent = error instanceof TypeError
      ? 'Could not confirm the save. Your writing is still here. Check your journal before trying again.' : error.message;
  } finally { setMutationPending(false); if ($('entry-editor').hidden && currentAccount && activeView === 'journal') $('journal-heading').focus(); }
});
function reflectionLabel(entry) {
  // IDs are immutable and distinguish even identical song/date/time pairs.
  return `on ${entry.song.title} from ${entry.entryDate}, by ${entry.song.artist}, reflection ${entry.id}`;
}
function loggedTime(entry) {
  const created = new Date(entry.createdAt);
  return entry.createdAt && !Number.isNaN(created.getTime())
    ? new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'medium' }).format(created) : '';
}
$('retry-entries').addEventListener('click', () => { if (!mutationPending) loadEntries(); });
async function loadEntries() {
  const version = ++entryVersion;
  entryLoading = true; entryPages = 0;
  $('entry-list').replaceChildren(); $('entry-list').setAttribute('aria-busy', 'true');
  $('entry-page').textContent = ''; $('retry-entries').hidden = true;
  $('entry-message').textContent = 'Opening your journal…';
  $('entry-previous').disabled = $('entry-next').disabled = true;
  try {
    const { body, headers } = await api(`/api/entries?page=${entryPage}&size=12`);
    if (version !== entryVersion) return;
    entryPages = Number(headers.get('X-Total-Pages'));
    if (entryPage > 0 && entryPage >= entryPages) { entryPage = Math.max(0, entryPages - 1); return await loadEntries(); }
    $('entry-list').replaceChildren();
    if (!body.length) $('entry-list').append(element('p', 'Your journal is waiting for its first song. Choose Log a song to keep a reflection.', 'empty'));
    body.forEach(entry => {
      const card = element('article', undefined, 'entry-card');
      const date = element('time', entry.entryDate); date.dateTime = entry.entryDate;
      const actions = element('div', undefined, 'actions');
      const label = reflectionLabel(entry), logged = loggedTime(entry);
      const edit = actionButton('Edit entry', () => openEntryEditor(entry.song, entry)); edit.setAttribute('aria-label', 'Edit entry ' + label);
      const remove = actionButton('Delete entry', () => {
        if (mutationPending) return; deletingEntry = entry;
        const draftWarning = editingEntryId === entry.id && entryDraftChanged() ? ' Unsaved changes to this reflection will be discarded.' : '';
        $('entry-delete-description').textContent = `Delete your reflection ${label}${logged ? ' (logged ' + logged + ')' : ''}? This cannot be undone. The song stays in your Library.${draftWarning}`;
        $('entry-delete-message').textContent = ''; $('entry-delete-dialog').showModal();
      }); remove.setAttribute('aria-label', 'Delete entry ' + label);
      actions.append(edit, remove);
      card.append(date, element('h3', entry.song.title), element('p', entry.song.artist));
      if (logged) card.append(element('p', 'Logged ' + logged, 'hint'));
      card.append(element('p', entry.rating === null ? 'Unrated' : `${entry.rating} / 5 stars`), element('p', entry.note ?? '', 'preserve-lines'), element('p', 'Private · Only you can see this note.', 'hint'), actions);
      $('entry-list').append(card);
    });
    $('entry-page').textContent = entryPages ? `Page ${entryPage + 1} of ${entryPages}` : 'No entries';
    $('entry-message').textContent = `${headers.get('X-Total-Count')} entries in your journal.`;
    $('entry-previous').disabled = mutationPending || entryPage === 0;
    $('entry-next').disabled = mutationPending || entryPage + 1 >= entryPages;
  } catch (error) {
    if (version === entryVersion && currentAccount) {
      entryPages = 0; $('entry-list').replaceChildren(); $('entry-page').textContent = '';
      $('entry-message').textContent = `Could not load reflections. ${error.message}`;
      $('retry-entries').hidden = false; $('retry-entries').disabled = mutationPending;
    }
  } finally {
    if (version === entryVersion) { entryLoading = false; $('entry-list').setAttribute('aria-busy', 'false'); }
  }
}
$('entry-previous').addEventListener('click', () => { if (entryPage > 0) { entryPage--; loadEntries(); } });
$('entry-next').addEventListener('click', () => { if (entryPage + 1 < entryPages) { entryPage++; loadEntries(); } });
$('keep-entry').addEventListener('click', () => { deletingEntry = null; $('entry-delete-dialog').close(); });
$('entry-delete-dialog').addEventListener('cancel', event => { if (mutationPending) event.preventDefault(); else deletingEntry = null; });
$('confirm-delete-entry').addEventListener('click', async () => {
  if (!deletingEntry || mutationPending) return;
  const id = deletingEntry.id; setMutationPending(true); $('entry-delete-message').textContent = 'Deleting your reflection…';
  try {
    await refreshCsrf(); await api(`/api/entries/${id}`, { method: 'DELETE', headers: { [csrf.headerName]: csrf.token } });
    deletingEntry = null; $('entry-delete-dialog').close();
    if (editingEntryId === id) closeEntryEditor(false);
    await loadEntries(); $('entry-message').textContent = `Reflection deleted. Your song is still in your Library. ${$('entry-message').textContent}`;
  } catch (error) { $('entry-delete-message').textContent = error.message; }
  finally { setMutationPending(false); if ($('entry-delete-dialog').open) $('keep-entry').focus(); else if (currentAccount) $('journal-heading').focus(); }
});

try { signedIn((await api('/api/auth/me')).body); await refreshCsrf(); await showView(); }
catch { signedIn(null); message('Sign in to open your space.'); }

