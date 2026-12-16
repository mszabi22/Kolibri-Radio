'use strict';

const $ = (s) => document.querySelector(s);
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

const state = {
  stations: [], favorites: [], tab: 'all', genre: null, q: '',
  queue: [], current: null, playing: false, buffering: false, title: '',
  lastStationId: null, volume: 0.8, resumeOnStart: false, updatedAt: 0, port: 0
};

const audio = new Audio();
audio.volume = state.volume;

const PLAY = '<svg viewBox="0 0 24 24" width="26" height="26"><path d="M8 5v14l11-7z" fill="currentColor"/></svg>';
const PAUSE = '<svg viewBox="0 0 24 24" width="26" height="26"><path d="M6 5h4v14H6zM14 5h4v14h-4z" fill="currentColor"/></svg>';
const HEART = (on) => `<svg viewBox="0 0 24 24" width="22" height="22"><path d="M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z" fill="${on ? 'currentColor' : 'none'}" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/></svg>`;

// ---------- tárolás ----------
function snapshot() {
  return {
    app: 'android.Radio', version: 1, updatedAt: state.updatedAt,
    favorites: state.favorites, lastStationId: state.lastStationId,
    resumeOnStart: state.resumeOnStart, volume: state.volume
  };
}
function save(touch = true) {
  if (touch) state.updatedAt = Date.now();
  window.radio.saveStore(snapshot());
}
function say(msg) {
  const el = $('#status'); el.textContent = msg;
  clearTimeout(say.t); say.t = setTimeout(() => (el.textContent = ''), 5000);
}

// ---------- szűrés és megjelenítés ----------
const isFav = (id) => state.favorites.some((f) => f.id === id);

function visible() {
  const q = state.q.trim().toLowerCase();
  const src = state.tab === 'fav' ? state.favorites : state.stations;
  return src.filter((s) =>
    (!state.genre || s.tags.includes(state.genre)) &&
    (!q || s.name.toLowerCase().includes(q) || s.tags.some((t) => Genres.label(t).toLowerCase().includes(q))));
}

function genreCounts() {
  const m = new Map();
  for (const s of state.stations) for (const t of s.tags) m.set(t, (m.get(t) || 0) + 1);
  return [...m.entries()].filter(([, n]) => n >= 2).sort((a, b) => b[1] - a[1]).slice(0, 30);
}

function renderGenres() {
  $('#genres').innerHTML = genreCounts().map(([t, n]) =>
    `<li><button data-genre="${esc(t)}" class="${state.genre === t ? 'on' : ''}"><span>${esc(Genres.label(t))}</span><small>${n}</small></button></li>`).join('');
}

function renderList() {
  const list = visible();
  $('#favCount').textContent = state.favorites.length ? `(${state.favorites.length})` : '';
  $('#list').innerHTML = list.map((s) => {
    const meta = [s.tags.slice(0, 3).map(Genres.label).join(' • '), s.bitrate ? s.bitrate + ' kbps' : ''].filter(Boolean).join('  ·  ');
    const fav = isFav(s.id);
    return `<li class="row ${state.current && state.current.id === s.id ? 'cur' : ''}" data-id="${esc(s.id)}">
      <div class="logo">${s.logo ? `<img src="${esc(s.logo)}" alt="" loading="lazy" onerror="this.remove()">` : ''}</div>
      <div><div class="r-name">${esc(s.name)}</div><div class="r-meta">${esc(meta)}</div></div>
      <button class="heart ${fav ? 'on' : ''}" data-fav="${esc(s.id)}" aria-label="${fav ? 'Eltávolítás a kedvencekből' : 'Kedvencekhez'}" aria-pressed="${fav}">${HEART(fav)}</button>
    </li>`;
  }).join('');
  const empty = $('#empty');
  if (!list.length) {
    empty.hidden = false;
    empty.textContent = state.tab === 'fav' && !state.favorites.length
      ? 'Még nincs kedvenc adód.\nKattints a szívre egy adó mellett.'
      : state.stations.length ? 'Nincs találat ezekkel a szűrőkkel.' : 'Az adólista letöltése…';
  } else empty.hidden = true;
}

function renderPlayer() {
  const s = state.current;
  window.radio.reportState({ playing: state.playing || state.buffering, name: s ? s.name : '', title: state.title });
  $('#player').hidden = !s;
  if (!s) return;
  $('#nowName').textContent = s.name;
  $('#nowTitle').textContent = state.buffering ? 'Csatlakozás…' : (state.title || (state.playing ? 'Élő adás' : 'Szünet'));
  const logo = $('#nowLogo');
  logo.style.visibility = s.logo ? 'visible' : 'hidden';
  logo.onerror = () => { logo.style.visibility = 'hidden'; };
  if (s.logo) logo.src = s.logo; else logo.removeAttribute('src');
  const t = $('#toggle');
  t.innerHTML = state.buffering ? '<span class="spin"></span>' : (state.playing ? PAUSE : PLAY);
  t.setAttribute('aria-label', state.playing ? 'Szünet' : 'Lejátszás');
  const i = state.queue.findIndex((x) => x.id === s.id);
  $('#needle').style.left = (state.queue.length > 1 ? (i / (state.queue.length - 1)) * 100 : 50) + '%';
  $('#prev').hidden = $('#next').hidden = state.queue.length < 2;
  document.title = state.playing && state.title ? `${state.title} – ${s.name}` : 'android.Radio';
  updateMediaSession();
}

function updateMediaSession() {
  if (!('mediaSession' in navigator) || !state.current) return;
  const s = state.current;
  navigator.mediaSession.metadata = new MediaMetadata({
    title: state.title || s.name, artist: s.name, album: 'android.Radio',
    artwork: s.logo ? [{ src: s.logo }] : []
  });
  navigator.mediaSession.playbackState = state.playing ? 'playing' : 'paused';
}

// ---------- lejátszás ----------
function play(s, ctx) {
  state.queue = ctx.length ? ctx.slice(0, 500) : [s];
  state.current = s; state.title = ''; state.buffering = true; state.playing = false;
  state.lastStationId = s.id; save(false);
  audio.src = `http://127.0.0.1:${state.port}/stream?url=${encodeURIComponent(s.url)}`;
  audio.play().catch(() => { state.buffering = false; state.title = 'Nem sikerült lejátszani ezt az adást'; renderPlayer(); });
  renderList(); renderPlayer();
}

function pause() {                       // élő adásnál megszakítjuk a kapcsolatot, folytatáskor újra élőben indul
  audio.pause(); audio.removeAttribute('src'); audio.load();
  state.playing = false; state.buffering = false; renderPlayer();
}
function toggle() { if (!state.current) return; (state.playing || state.buffering) ? pause() : play(state.current, state.queue); }
function step(d) {
  if (state.queue.length < 2) return;
  const i = state.queue.findIndex((x) => x.id === state.current.id);
  play(state.queue[(i + d + state.queue.length) % state.queue.length], state.queue);
}

audio.addEventListener('playing', () => { state.playing = true; state.buffering = false; renderPlayer(); });
audio.addEventListener('waiting', () => { if (audio.src) { state.buffering = true; renderPlayer(); } });
audio.addEventListener('error', () => {
  if (!audio.getAttribute('src')) return;
  state.playing = false; state.buffering = false; state.title = 'Az adás nem elérhető'; renderPlayer();
});
window.radio.onCommand((c) => { if (c === 'about') openAbout(); else if (c === 'toggle') toggle(); else if (c === 'next') step(1); else if (c === 'prev') step(-1); });
window.radio.onTitle((t) => { state.title = t; renderPlayer(); });

// ---------- események ----------
$('#list').addEventListener('click', (e) => {
  const fav = e.target.closest('[data-fav]');
  if (fav) {
    e.stopPropagation();
    const id = fav.dataset.fav;
    if (isFav(id)) state.favorites = state.favorites.filter((f) => f.id !== id);
    else { const s = state.stations.find((x) => x.id === id); if (s) state.favorites.push(s); }
    save(); renderList(); return;
  }
  const row = e.target.closest('.row');
  if (row) {
    const list = visible();
    const s = list.find((x) => x.id === row.dataset.id);
    if (s) play(s, list);
  }
});
$('#genres').addEventListener('click', (e) => {
  const b = e.target.closest('[data-genre]'); if (!b) return;
  state.genre = state.genre === b.dataset.genre ? null : b.dataset.genre;
  renderGenres(); renderList();
});
document.querySelectorAll('.tabs button').forEach((b) => b.addEventListener('click', () => {
  state.tab = b.dataset.tab;
  document.querySelectorAll('.tabs button').forEach((x) => x.classList.toggle('on', x === b));
  renderList();
}));
$('#q').addEventListener('input', (e) => { state.q = e.target.value; renderList(); });
$('#toggle').addEventListener('click', toggle);
$('#prev').addEventListener('click', () => step(-1));
$('#next').addEventListener('click', () => step(1));
$('#vol').addEventListener('input', (e) => { state.volume = audio.volume = +e.target.value; save(false); });
$('#refresh').addEventListener('click', () => loadStations(true));
async function openAbout() {
  const info = await window.radio.appInfo();
  $('#aboutVer').textContent = `${info.version} verzió`;
  $('#aboutRuntime').textContent = `Electron ${info.electron} · Chromium ${info.chrome.split('.')[0]}`;
  const d = $('#about'); if (!d.open) d.showModal();
}
$('#aboutBtn').addEventListener('click', openAbout);
$('#about').addEventListener('click', (e) => { if (e.target.id === 'about') e.target.close(); });   // kattintás a háttérre bezárja
$('#export').addEventListener('click', async () => { if (await window.radio.exportSettings(snapshot())) say('Beállítások elmentve.'); });
$('#import').addEventListener('click', async () => {
  const d = await window.radio.importSettings();
  if (!d) return;
  if (d.error) return say(d.error);
  state.favorites = Array.isArray(d.favorites) ? d.favorites : [];
  state.resumeOnStart = !!d.resumeOnStart;
  state.lastStationId = d.lastStationId || null;
  save(); renderList(); say(`Betöltve: ${state.favorites.length} kedvenc.`);
});
document.addEventListener('keydown', (e) => {
  if (e.key === 'F1') { e.preventDefault(); openAbout(); return; }
  if (e.target.tagName === 'INPUT' && e.target.type !== 'range') return;
  if (e.code === 'Space') { e.preventDefault(); toggle(); }
});
if ('mediaSession' in navigator) {
  navigator.mediaSession.setActionHandler('play', () => { if (!state.playing) toggle(); });
  navigator.mediaSession.setActionHandler('pause', () => { if (state.playing || state.buffering) toggle(); });
  navigator.mediaSession.setActionHandler('previoustrack', () => step(-1));
  navigator.mediaSession.setActionHandler('nexttrack', () => step(1));
}

// ---------- indulás ----------
async function loadStations(force) {
  if (force) say('Adólista frissítése…');
  const fresh = await window.radio.fetchStations();
  if (fresh) { state.stations = fresh; if (force) say(`${fresh.length} adó betöltve.`); }
  else if (force) say('Nem sikerült frissíteni, a mentett lista marad.');
  renderGenres(); renderList();
}

(async function init() {
  state.port = await window.radio.proxyPort();
  const st = await window.radio.loadStore();
  state.favorites = st.favorites || [];
  state.lastStationId = st.lastStationId || null;
  state.volume = typeof st.volume === 'number' ? st.volume : 0.8;
  state.resumeOnStart = !!st.resumeOnStart;
  state.updatedAt = st.updatedAt || 0;
  audio.volume = state.volume; $('#vol').value = state.volume;

  state.stations = await window.radio.cachedStations();     // azonnal a gyorsítótár…
  renderGenres(); renderList();
  await loadStations(false);                                 // …közben frissítés
  if (state.resumeOnStart && state.lastStationId) {
    const s = state.stations.find((x) => x.id === state.lastStationId);
    if (s) play(s, state.stations);
  }
})();
