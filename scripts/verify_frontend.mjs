// End-to-end checks use a fresh disposable CI account and database.
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
const { chromium } = await import(process.env.SONARA_PLAYWRIGHT_MODULE);
const browser = await chromium.launch({ headless: true });
const context = await browser.newContext({ viewport: { width: 1366, height: 900 } });
const page = await context.newPage();
const errors = [];
page.on('pageerror', error => errors.push(error.message));
const root = 'http://127.0.0.1:18080';
const email = 'browser-' + randomUUID() + '@sonara.test';
const password = 'Disposable-Browser-Test-2026';
async function visible(selector) { await page.locator(selector).waitFor({ state: 'visible' }); }
async function text(selector, expected) {
  await page.waitForFunction(({ selector, expected }) => document.querySelector(selector)?.textContent.includes(expected), { selector, expected });
}
async function idle() {
  await page.waitForFunction(() => !document.querySelector('#sign-out').disabled);
}
async function api(path, options = {}) {
  const response = await context.request.fetch(root + path, options);
  assert(response.ok(), path + ': ' + response.status());
  return response.status() === 204 ? null : await response.json();
}
async function write(path, method, data) {
  const csrf = await api('/api/auth/csrf');
  return api(path, { method, headers: { [csrf.headerName]: csrf.token }, ...(data === undefined ? {} : { data }) });
}
async function signup(address) {
  await page.getByLabel('Email', { exact: true }).fill(address);
  await page.getByLabel('Password', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Create account', exact: true }).click();
  await visible('#account'); await idle();
}
async function addSong(title) {
  await page.getByRole('button', { name: 'Add a song', exact: true }).click();
  await page.getByLabel('Title', { exact: true }).fill(title);
  await page.getByLabel('Artist', { exact: true }).fill('Fictional Artist');
  await page.getByLabel('Duration (seconds)', { exact: true }).fill('210');
  await page.getByRole('button', { name: 'Save song', exact: true }).click();
  await text('#message', 'Saved'); await idle();
}
try {
  await page.goto(root);
  await signup(email);
  await addSong('Fictional One'); await addSong('Fictional Two');
  for (let i = 0; i < 11; i++) await write('/api/songs', 'POST', { title: 'Extra fixture ' + i, artist: 'Fixture', genre: 'Test', durationSeconds: 180 });
  await page.getByRole('link', { name: 'Life soundtracks', exact: true }).click();
  await text('#playlist-message', '0 soundtracks');
  await page.getByRole('button', { name: 'Create a soundtrack', exact: true }).click();
  await page.getByLabel('Name', { exact: true }).fill('Fictional December');
  await page.getByLabel('What is this soundtrack for? (optional)', { exact: true }).fill('A private chapter\nSecond line');
  await page.getByLabel('From (optional)', { exact: true }).fill('2026-12-01');
  await page.getByLabel('Until (optional)', { exact: true }).fill('2026-11-30');
  await page.getByLabel('Cover', { exact: true }).selectOption('SAGE_LINES');
  await page.getByRole('button', { name: 'Save soundtrack', exact: true }).click();
  assert.equal(await page.locator('#playlist-end').evaluate(el => el.validity.valid), false);
  await page.getByLabel('Until (optional)', { exact: true }).fill('2026-12-31');
  await page.getByRole('button', { name: 'Save soundtrack', exact: true }).click();
  await text('#playlist-message', 'Saved'); await idle();
  await text('#playlist-detail-heading', 'Fictional December');
  assert((await page.locator('#detail-cover').getAttribute('src')).endsWith('sage-lines.svg'));
  await text('#picker-page', 'Page 1 of 2');
  await page.getByRole('button', { name: 'Next songs', exact: true }).click();
  await text('#picker-page', 'Page 2 of 2');
  await page.getByRole('button', { name: 'Previous songs', exact: true }).click();
  await text('#picker-page', 'Page 1 of 2');
  await page.getByRole('button', { name: 'Add Fictional One', exact: true }).click();
  await text('#track-message', 'Soundtrack saved'); await idle();
  assert.equal(await page.getByRole('button', { name: 'Already added Fictional One', exact: true }).isDisabled(), true);
  await page.getByRole('button', { name: 'Add Fictional Two', exact: true }).click();
  await idle(); await text('#playlist-tracks', 'Fictional Two');
  await page.getByRole('button', { name: 'Move Fictional Two up', exact: true }).click();
  await idle();
  await page.waitForFunction(() => document.querySelector('#playlist-tracks strong')?.textContent === 'Fictional Two');
  assert.deepEqual(await page.locator('#playlist-tracks strong').allTextContents(), ['Fictional Two', 'Fictional One']);
  assert.equal(await page.getByRole('button', { name: 'Move Fictional Two up', exact: true }).isDisabled(), true);
  await page.screenshot({ path: 'target/frontend-desktop.png', fullPage: true });
  await page.reload();
  await page.getByRole('button', { name: 'Open Fictional December', exact: true }).click();
  await text('#playlist-tracks', 'Fictional One');
  assert.deepEqual(await page.locator('#playlist-tracks strong').allTextContents(), ['Fictional Two', 'Fictional One']);
  await page.getByRole('button', { name: 'Edit details', exact: true }).click();
  await page.getByLabel('Name', { exact: true }).fill('<img src=x onerror=alert(1)>');
  await page.getByLabel('Cover', { exact: true }).selectOption('LAVENDER_DUSK');
  await page.getByRole('button', { name: 'Save soundtrack', exact: true }).click();
  await text('#playlist-message', 'Saved'); await idle();
  assert.equal(await page.locator('#playlist-detail-heading').textContent(), '<img src=x onerror=alert(1)>');
  assert.equal(await page.locator('#playlist-detail-heading img').count(), 0);
  assert((await page.locator('#detail-cover').getAttribute('src')).endsWith('lavender-dusk.svg'));
  assert.deepEqual(await page.locator('#playlist-tracks strong').allTextContents(), ['Fictional Two', 'Fictional One']);
  await page.getByRole('button', { name: 'Remove Fictional One from soundtrack', exact: true }).click();
  await text('#track-message', 'still in your Library'); await idle();
  assert.deepEqual(await page.locator('#playlist-tracks strong').allTextContents(), ['Fictional Two']);
  assert.equal((await api('/api/songs?q=Fictional%20One')).length, 1);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.getByRole('button', { name: 'Delete soundtrack', exact: true }).click();
  await visible('#playlist-delete-dialog');
  assert.equal(await page.locator('#keep-playlist').evaluate(el => el === document.activeElement), true);
  await page.screenshot({ path: 'target/frontend-phone.png', fullPage: true });
  assert(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
  await page.keyboard.press('Escape');
  assert.equal(await page.locator('#playlist-delete-dialog').isVisible(), false);
  await page.getByRole('button', { name: 'Delete soundtrack', exact: true }).click();
  await page.locator('#confirm-delete-playlist').click();
  await text('#playlist-message', 'Soundtrack deleted'); await idle();
  assert.equal((await api('/api/playlists')).length, 0);
  assert.equal((await api('/api/songs?size=100')).length, 13);
  // Bounded collection listing: a separate final page disappears after deletion.
  for (let i = 0; i < 13; i++) await write('/api/playlists', 'POST', { name: 'Page fixture ' + i });
  await page.getByRole('link', { name: 'Life soundtracks', exact: true }).click();
  await text('#playlist-page', 'Page 1 of 2');
  await page.getByRole('button', { name: 'Next soundtracks', exact: true }).click();
  await text('#playlist-page', 'Page 2 of 2');
  await page.getByRole('button', { name: 'Open Page fixture 12', exact: true }).click();
  await text('#playlist-detail-heading', 'Page fixture 12');
  await page.getByRole('button', { name: 'Delete soundtrack', exact: true }).click();
  await page.locator('#confirm-delete-playlist').click();
  await text('#playlist-message', 'Soundtrack deleted'); await idle();
  await text('#playlist-page', 'Page 1 of 1');
  await page.getByRole('link', { name: 'Settings', exact: true }).click();
  await text('#settings-email', email);
  await page.locator('#account-deletion summary').click();
  await page.getByLabel('Current password', { exact: true }).fill('Wrong-Password-2026');
  await page.locator('#delete-understood').check();
  await page.getByRole('button', { name: 'Permanently delete my account', exact: true }).click();
  await text('#account-message', 'Invalid email or password'); await idle();
  assert.equal(await page.locator('#settings').isVisible(), true);
  assert.equal(await page.locator('#delete-password').inputValue(), '');
  await page.getByRole('button', { name: 'Sign out', exact: true }).click();
  await visible('#auth');
  await signup('other-' + randomUUID() + '@sonara.test');
  await page.getByRole('link', { name: 'Life soundtracks', exact: true }).click();
  await text('#playlist-message', '0 soundtracks');
  await page.getByRole('link', { name: 'Your library', exact: true }).click();
  await text('#message', '0 songs');
  await page.getByRole('button', { name: 'Sign out', exact: true }).click();
  await visible('#auth');
  await page.getByLabel('Email', { exact: true }).fill(email);
  await page.getByLabel('Password', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Sign in', exact: true }).click();
  await visible('#account');
  await page.getByRole('link', { name: 'Settings', exact: true }).click();
  await page.locator('#account-deletion summary').click();
  await page.getByLabel('Current password', { exact: true }).fill(password);
  await page.locator('#delete-understood').check();
  await page.getByRole('button', { name: 'Permanently delete my account', exact: true }).click();
  await visible('#auth');
  assert.equal((await context.request.get(root + '/api/auth/me')).status(), 401);
  assert.equal(await page.locator('#playlist-list').textContent(), '');
  assert.equal(await page.locator('#playlist-tracks').textContent(), '');
  assert.deepEqual(errors, []);
  console.log('PASS: real-browser accounts, private navigation, songs, soundtrack CRUD/covers/dates, pagination, song membership/order, safe text, phone dialog and password-confirmed account deletion');
} finally {
  await browser.close();
}
