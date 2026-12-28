'use strict';

const $ = (s) => document.querySelector(s);
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

const state = {
  stations: [], favorites: [], tab: 'all', genre: null, q: '',
  queue: [], current: null, playing: false, buffering: false, title: '',
  lastStationId: null, volume: 0.8, resumeOnStart: false, updatedAt: 0, port: 0,
  sleepEnds: 0,
  weather: { enabled: true, city: '' },
  alarm: { enabled: false, time: '07:00', days: [], stationId: null, station: null }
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
    resumeOnStart: state.resumeOnStart, volume: state.volume,
    weatherEnabled: state.weather.enabled, weatherCity: state.weather.city
  };
}
function save(touch = true) {
  if (touch) state.updatedAt = Date.now();
  window.radio.saveStore({ ...snapshot(), alarm: state.alarm });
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
  const reorder = state.tab === 'fav' && !state.genre && !state.q.trim() && state.favorites.length > 1;   // átrendezés csak szűrő nélkül
  $('#list').innerHTML = list.map((s) => {
    const meta = [s.tags.slice(0, 3).map(Genres.label).join(' • '), s.bitrate ? s.bitrate + ' kbps' : ''].filter(Boolean).join('  ·  ');
    const fav = isFav(s.id);
    const mv = reorder
      ? `<span class="mv"><button data-mv="up" aria-label="Feljebb" title="Feljebb">▲</button><button data-mv="down" aria-label="Lejjebb" title="Lejjebb">▼</button></span>`
      : '';
    return `<li class="row ${state.current && state.current.id === s.id ? 'cur' : ''}" data-id="${esc(s.id)}"${reorder ? ' draggable="true"' : ''}>
      <div class="logo">${s.logo ? `<img src="${esc(s.logo)}" alt="" loading="lazy" onerror="this.remove()">` : ''}</div>
      <div><div class="r-name">${esc(s.name)}</div><div class="r-meta">${esc(meta)}</div></div>
      <div class="acts">${mv}<button class="heart ${fav ? 'on' : ''}" data-fav="${esc(s.id)}" aria-label="${fav ? 'Eltávolítás a kedvencekből' : 'Kedvencekhez'}" aria-pressed="${fav}">${HEART(fav)}</button></div>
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

let lastReport = '';
function report() {
  const s = state.current;
  const r = { playing: state.playing || state.buffering, name: s ? s.name : '', title: state.title, sleepEnds: state.sleepEnds };
  const key = JSON.stringify(r);
  if (key !== lastReport) { lastReport = key; window.radio.reportState(r); }
}

function renderPlayer() {
  const s = state.current;
  report();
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
  document.title = state.playing && state.title ? `${state.title} – ${s.name}` : 'Kolibri Rádió';
  updateMediaSession();
}

function updateMediaSession() {
  if (!('mediaSession' in navigator) || !state.current) return;
  const s = state.current;
  navigator.mediaSession.metadata = new MediaMetadata({
    title: state.title || s.name, artist: s.name, album: 'Kolibri Rádió',
    artwork: s.logo ? [{ src: s.logo }] : []
  });
  navigator.mediaSession.playbackState = state.playing ? 'playing' : 'paused';
}

// ---------- lejátszás ----------
function play(s, ctx) {
  clearInterval(fadeInt); clearInterval(rampInt); audio.volume = state.volume;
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
window.radio.onCommand((c) => { if (c.startsWith('sleep:')) { c === 'sleep:off' ? cancelSleep() : startSleep(+c.slice(6)); } else if (c === 'about') openAbout(); else if (c === 'toggle') toggle(); else if (c === 'next') step(1); else if (c === 'prev') step(-1); });
window.radio.onTitle((t) => { state.title = t; renderPlayer(); });

// ---------- időjárás-előrejelzés ----------
function wxIcon(code) {
  const c = code == null ? 3 : code;
  const sun = '<circle cx="12" cy="12" r="4.2" fill="#FFB000"/><g stroke="#FFB000" stroke-width="1.8" stroke-linecap="round"><path d="M12 2.5v2.4M12 19.1v2.4M2.5 12h2.4M19.1 12h2.4M5.3 5.3l1.7 1.7M17 17l1.7 1.7M18.7 5.3L17 7M7 17l-1.7 1.7"/></g>';
  const cloud = (fill) => `<path d="M7 18.5h10a3.8 3.8 0 0 0 .5-7.6A5.4 5.4 0 0 0 7.1 9.6 4.5 4.5 0 0 0 7 18.5z" fill="${fill || '#9FB3D9'}"/>`;
  let body;
  if (c <= 1) body = sun;
  else if (c === 2) body = `<g transform="translate(-3 -3) scale(.75)">${sun}</g><g transform="translate(2 3) scale(.85)">${cloud('#C9D6F2')}</g>`;
  else if (c === 45 || c === 48) body = cloud() + '<path d="M5 20.5h14M7 22.5h10" stroke="#9FB3D9" stroke-width="1.6" stroke-linecap="round"/>';
  else if ((c >= 51 && c <= 67) || (c >= 80 && c <= 82)) body = cloud('#7F93BD') + '<path d="M9 20l-1 2.2M13 20l-1 2.2M17 20l-1 2.2" stroke="#4CC9F0" stroke-width="1.8" stroke-linecap="round"/>';
  else if ((c >= 71 && c <= 77) || c === 85 || c === 86) body = cloud() + '<g fill="#E8ECF4"><circle cx="9" cy="21" r="1.2"/><circle cx="13" cy="22" r="1.2"/><circle cx="17" cy="21" r="1.2"/></g>';
  else if (c >= 95) body = cloud('#6F82AD') + '<path d="M12.5 17.5l-2 3h2.6l-1.6 3.2 4.2-4.4h-2.6l1.4-1.8z" fill="#FFB000"/>';
  else body = cloud();
  return `<svg viewBox="0 0 24 24" width="26" height="26" aria-hidden="true">${body}</svg>`;
}
const num = (v, d = 0) => (typeof v === 'number' ? v.toLocaleString('hu-HU', { maximumFractionDigits: d }) : '–');
const deg = (v) => (typeof v === 'number' ? Math.round(v) + '°' : '–');
const dayLabel = (iso) => new Date(iso + 'T12:00:00').toLocaleDateString('hu-HU', { weekday: 'long', month: 'short', day: 'numeric' });
const shortDay = (iso) => new Date(iso + 'T12:00:00').toLocaleDateString('hu-HU', { month: 'short', day: 'numeric' });
const rain = (mm, prob) => `${num(mm, 1)} mm${typeof prob === 'number' ? ' · ' + prob + '%' : ''}`;

let fc = null, fcRange = 'today';

function dayRow(d) {
  return `<div class="fc-row"><div class="fc-day">${esc(dayLabel(d.date))}</div><div class="fc-ic" title="${esc(Weather.describe(d.code))}">${wxIcon(d.code)}</div>` +
    `<div class="fc-t"><b>${deg(d.tMax)}</b> <span>/ ${deg(d.tMin)}</span></div><div class="fc-p">${esc(rain(d.precip, d.prob))}</div></div>`;
}

function renderForecast() {
  const body = $('#fcBody'), note = $('#fcNote');
  document.querySelectorAll('.fc-tabs button').forEach((b) => b.classList.toggle('on', b.dataset.range === fcRange));
  if (!fc || fc.error) { body.innerHTML = ''; note.textContent = ''; return; }
  note.textContent = '';
  if (fcRange === 'today') {
    const t = fc.days[0];
    const locNow = new Date(Date.now() + (fc.utcOffset || 0) * 1000).toISOString().slice(0, 13) + ':00';
    let i = fc.hours.findIndex((h) => h.time >= locNow); if (i < 0) i = 0;
    const rows = []; for (let k = i; k < fc.hours.length && rows.length < 9; k += 3) rows.push(fc.hours[k]);
    body.innerHTML = `<div class="fc-sum"><b>${deg(t.tMax)} / ${deg(t.tMin)}</b><span>${esc(Weather.describe(t.code))} · csapadék ${esc(rain(t.precip, t.prob))} · szél ${num(t.wind)} km/h</span></div>` +
      rows.map((h) => `<div class="fc-row hr"><div class="fc-day">${esc(h.time.slice(11, 16))}</div><div class="fc-ic" title="${esc(Weather.describe(h.code))}">${wxIcon(h.code)}</div>` +
        `<div class="fc-t"><b>${deg(h.temp)}</b></div><div class="fc-p">${typeof h.prob === 'number' ? h.prob + '%' : ''}</div></div>`).join('');
    note.textContent = 'A következő 24 óra, 3 órás lépésekben.';
  } else if (fcRange === 'd3' || fcRange === 'w1') {
    body.innerHTML = fc.days.slice(0, fcRange === 'd3' ? 3 : 7).map(dayRow).join('');
  } else {
    body.innerHTML = fc.weeks.map((w) => `<div class="fc-row wk"><div class="fc-day">${esc(shortDay(w.from))} – ${esc(shortDay(w.to))}</div>` +
      `<div class="fc-t">≈ <b>${deg(w.tMax)}</b> <span>/ ${deg(w.tMin)}</span></div><div class="fc-p">≈ ${num(w.precip, 0)} mm</div></div>`).join('');
    note.textContent = fc.longRange
      ? 'Hosszú távú kilátás (ECMWF EC46): heti átlagos legmagasabb/legalacsonyabb hőmérséklet és csapadékösszeg. Egy-két hét után csak a tendenciát jelzi, nem pontos napi előrejelzés.'
      : 'A hosszú távú kilátás most nem érhető el, ezért a 16 napos előrejelzésből készült heti összesítés látszik.';
  }
}

async function openForecast() {
  fc = null; fcRange = 'today';
  $('#fcPlace').textContent = 'Betöltés…'; $('#fcBody').innerHTML = ''; $('#fcNote').textContent = '';
  document.querySelectorAll('.fc-tabs button').forEach((b) => b.classList.toggle('on', b.dataset.range === 'today'));
  if (!$('#forecastDlg').open) $('#forecastDlg').showModal();
  fc = await window.radio.getForecast(state.weather.city);
  $('#fcPlace').textContent = fc.error ? fc.error : (fc.place || '');
  renderForecast();
}
$('#weather').addEventListener('click', openForecast);
document.querySelectorAll('.fc-tabs button').forEach((b) => b.addEventListener('click', () => { fcRange = b.dataset.range; renderForecast(); }));

// ---------- időjárás ----------
let weatherTimer = null;
function showWeather(r) {
  const box = $('#weather');
  if (!r || r.error) { box.hidden = true; $('#wxStatus').textContent = r ? r.error : ''; return; }
  const text = [r.place, Weather.describe(r.code)].filter(Boolean).join(' · ');
  box.hidden = false;
  box.innerHTML = `<b>${r.temp} °C</b><span>${esc(text)}</span>`;
  $('#wxStatus').textContent = `Most: ${text ? text + ', ' : ''}${r.temp} °C`;
}
async function refreshWeather() {
  if (!state.weather.enabled) { showWeather(null); return; }
  showWeather(await window.radio.getWeather(state.weather.city));
}
function scheduleWeather() {
  clearInterval(weatherTimer);
  refreshWeather();
  if (state.weather.enabled) weatherTimer = setInterval(refreshWeather, 30 * 60000);
}
$('#settingsBtn').addEventListener('click', () => {
  $('#stResume').checked = state.resumeOnStart;
  $('#stWeather').checked = state.weather.enabled;
  $('#stCity').value = state.weather.city;
  showVersion();
  $('#settingsDlg').showModal();
});
$('#stResume').addEventListener('change', (e) => { state.resumeOnStart = e.target.checked; save(); });
$('#stWeather').addEventListener('change', (e) => { state.weather.enabled = e.target.checked; save(); scheduleWeather(); });
$('#stCity').addEventListener('change', (e) => { state.weather.city = e.target.value.trim(); save(); scheduleWeather(); });

// ---------- alkalmazás frissítése ----------
async function showVersion() {
  const info = await window.radio.appInfo();
  $('#upVersion').textContent = `Telepített verzió: ${info.version}`;
}
$('#upCheck').addEventListener('click', async () => {
  const btn = $('#upCheck'); btn.disabled = true;
  $('#upInstall').hidden = true; $('#upLink').hidden = true; $('#upNotes').hidden = true;
  $('#upStatus').textContent = 'Keresés a GitHubon…';
  const r = await window.radio.checkUpdate();
  btn.disabled = false;
  if (r.error) { $('#upStatus').textContent = r.error; return; }
  if (!r.newer) { $('#upStatus').textContent = `A legfrissebb verziót használod (${r.current}).`; return; }
  $('#upStatus').textContent = `Új verzió érhető el: ${r.latest}`;
  if (r.notes && r.notes.trim()) { $('#upNotes').textContent = r.notes.trim().slice(0, 1200); $('#upNotes').hidden = false; }
  if (r.canInstall) $('#upInstall').hidden = false;
  else { $('#upStatus').textContent += ' (az automatikus frissítés csak az AppImage-ből működik)'; $('#upLink').href = r.pageUrl; $('#upLink').hidden = false; }
});
$('#upInstall').addEventListener('click', async () => {
  $('#upInstall').hidden = true; $('#upCheck').disabled = true;
  $('#upProgress').value = 0; $('#upProgress').hidden = false;
  $('#upStatus').textContent = 'Letöltés…';
  const r = await window.radio.installUpdate();
  if (r.error) { $('#upStatus').textContent = r.error; $('#upProgress').hidden = true; $('#upCheck').disabled = false; $('#upInstall').hidden = false; return; }
  $('#upStatus').textContent = 'Kész, az app újraindul…';
});
window.radio.onUpdateProgress((p) => { $('#upProgress').value = p; $('#upStatus').textContent = `Letöltés… ${p}%`; });

// ---------- elalvás-időzítő ----------
let sleepInt = null, fadeInt = null, rampInt = null;

function fmt(ms) {
  const s = Math.max(0, Math.round(ms / 1000)), h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = s % 60;
  return (h ? h + ':' + String(m).padStart(2, '0') : m) + ':' + String(x).padStart(2, '0');
}
function renderSleep() {
  const on = state.sleepEnds > 0, left = state.sleepEnds - Date.now();
  $('#sleepBtn').classList.toggle('on', on);
  $('#sleepLeft').textContent = on ? fmt(left) : '';
  $('#sleepInfo').textContent = on ? `A zene ${fmt(left)} múlva elhalkul és leáll.` : 'A zene a kiválasztott idő múlva lassan elhalkul és leáll.';
  $('#sleepOff').hidden = !on;
  report();
}
function startSleep(min) {
  clearInterval(sleepInt);
  state.sleepEnds = Date.now() + min * 60000;
  sleepInt = setInterval(tickSleep, 1000);
  renderSleep();
}
function cancelSleep() { clearInterval(sleepInt); sleepInt = null; state.sleepEnds = 0; renderSleep(); }
function tickSleep() {
  if (Date.now() >= state.sleepEnds) { cancelSleep(); fadeOutAndPause(); } else renderSleep();
}
function fadeOutAndPause() {
  if (!state.playing && !state.buffering) return;
  clearInterval(fadeInt); clearInterval(rampInt);
  let i = 0;
  fadeInt = setInterval(() => {
    audio.volume = Math.max(0, state.volume * (1 - ++i / 20));
    if (i >= 20) { clearInterval(fadeInt); pause(); audio.volume = state.volume; }
  }, 150);
}
$('#sleepBtn').addEventListener('click', () => { renderSleep(); $('#sleepDlg').showModal(); });
document.querySelectorAll('#sleepDlg [data-min]').forEach((b) => b.addEventListener('click', () => { startSleep(+b.dataset.min); $('#sleepDlg').close(); }));
$('#sleepOff').addEventListener('click', () => { cancelSleep(); $('#sleepDlg').close(); });

// ---------- ébresztő ----------
function renderAlarmBtn() {
  const a = state.alarm;
  $('#alarmBtn').textContent = a.enabled ? `Ébresztő · ${a.time}` : 'Ébresztő';
  $('#alarmBtn').classList.toggle('on', a.enabled);
}
function renderAlarmNext() {
  const d = Alarm.nextAlarm(state.alarm);
  $('#alNext').textContent = d ? 'Következő ébresztés: ' + d.toLocaleString('hu-HU', { weekday: 'long', hour: '2-digit', minute: '2-digit' }) : '';
}
function pushAlarm() {
  save(false); window.radio.setAlarm(state.alarm);
  renderAlarmBtn(); renderAlarmNext();
}
function fillAlarmStations() {
  const favIds = new Set(state.favorites.map((f) => f.id));
  const opt = (s) => `<option value="${esc(s.id)}">${esc(s.name)}</option>`;
  let html = '<option value="">Válassz csatornát…</option>';
  if (state.favorites.length) html += `<optgroup label="Kedvencek">${state.favorites.map(opt).join('')}</optgroup>`;
  html += `<optgroup label="Összes adó">${state.stations.filter((s) => !favIds.has(s.id)).map(opt).join('')}</optgroup>`;
  const sel = $('#alStation'); sel.innerHTML = html; sel.value = state.alarm.stationId || '';
}
async function openAlarm() {
  const a = state.alarm;
  $('#alEnabled').checked = a.enabled; $('#alTime').value = a.time;
  document.querySelectorAll('#alDays button').forEach((b) => b.classList.toggle('on', a.days.includes(+b.dataset.d)));
  fillAlarmStations();
  $('#alAuto').checked = await window.radio.getAutostart();
  renderAlarmNext();
  $('#alarmDlg').showModal();
}
function readAlarm() {
  const id = $('#alStation').value || null;
  const st = id ? (state.favorites.find((f) => f.id === id) || state.stations.find((x) => x.id === id) || (state.alarm.station && state.alarm.station.id === id ? state.alarm.station : null)) : null;
  state.alarm = {
    enabled: $('#alEnabled').checked && !!st,
    time: $('#alTime').value || '07:00',
    days: [...document.querySelectorAll('#alDays button.on')].map((b) => +b.dataset.d),
    stationId: st ? st.id : null, station: st
  };
  if ($('#alEnabled').checked && !st) { $('#alEnabled').checked = false; $('#alNext').textContent = 'Az ébresztéshez előbb válassz csatornát.'; return; }
  pushAlarm();
}
$('#alarmBtn').addEventListener('click', openAlarm);
['#alEnabled', '#alTime', '#alStation'].forEach((q) => $(q).addEventListener('change', readAlarm));
document.querySelectorAll('#alDays button').forEach((b) => b.addEventListener('click', () => { b.classList.toggle('on'); readAlarm(); }));
$('#alAuto').addEventListener('change', async (e) => {
  const want = e.target.checked, got = await window.radio.setAutostart(want);
  e.target.checked = got;
  if (want && !got) $('#alNext').textContent = 'Az automatikus indítás csak a telepített AppImage-ből állítható be.';
});
window.radio.onAlarm(({ once, skipped }) => {
  if (once) { state.alarm.enabled = false; pushAlarm(); }
  const s = state.alarm.station;
  if (skipped || !s) return;
  play(s, state.favorites.some((f) => f.id === s.id) ? state.favorites : [s]);
  const target = state.volume; let t = 0;
  audio.volume = 0.02;                                         // egy perc alatt fokozatosan erősödik
  clearInterval(rampInt);
  rampInt = setInterval(() => { audio.volume = Math.min(target, target * ++t / 60); if (t >= 60) clearInterval(rampInt); }, 1000);
});

// ---------- események ----------
// ---------- kedvencek sorrendje (nyilak + húzás) ----------
function moveFav(id, delta) {
  const l = state.favorites, i = l.findIndex((f) => f.id === id), j = i + delta;
  if (i < 0 || j < 0 || j >= l.length) return;
  [l[i], l[j]] = [l[j], l[i]];
  save(); renderList();
}
function dropFav(dragId, targetId, after) {
  const l = state.favorites, from = l.findIndex((f) => f.id === dragId);
  if (from < 0 || dragId === targetId) return;
  const [item] = l.splice(from, 1);
  let to = l.findIndex((f) => f.id === targetId);
  if (after) to++;
  l.splice(to, 0, item);
  save(); renderList();
}
let dragId = null;
const clearDrop = () => document.querySelectorAll('.row.before, .row.after').forEach((r) => r.classList.remove('before', 'after'));
$('#list').addEventListener('dragstart', (e) => {
  const row = e.target.closest('.row'); if (!row) return;
  dragId = row.dataset.id; row.classList.add('dragging');
  e.dataTransfer.effectAllowed = 'move'; e.dataTransfer.setData('text/plain', dragId);
});
$('#list').addEventListener('dragover', (e) => {
  const row = e.target.closest('.row'); if (!dragId || !row) return;
  e.preventDefault(); clearDrop();
  const r = row.getBoundingClientRect();
  row.classList.add(e.clientY > r.top + r.height / 2 ? 'after' : 'before');
});
$('#list').addEventListener('drop', (e) => {
  const row = e.target.closest('.row'); if (!dragId || !row) return;
  e.preventDefault();
  const r = row.getBoundingClientRect();
  dropFav(dragId, row.dataset.id, e.clientY > r.top + r.height / 2);
});
$('#list').addEventListener('dragend', () => { dragId = null; clearDrop(); document.querySelectorAll('.row.dragging').forEach((r) => r.classList.remove('dragging')); });

$('#list').addEventListener('click', (e) => {
  const mv = e.target.closest('[data-mv]');
  if (mv) { e.stopPropagation(); moveFav(mv.closest('.row').dataset.id, mv.dataset.mv === 'up' ? -1 : 1); return; }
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
function setTab(t) {
  state.tab = t;
  document.querySelectorAll('.tabs button').forEach((x) => x.classList.toggle('on', x.dataset.tab === t));
  renderList();
}
document.querySelectorAll('.tabs button').forEach((b) => b.addEventListener('click', () => setTab(b.dataset.tab)));
$('#q').addEventListener('input', (e) => { state.q = e.target.value; renderList(); });
$('#toggle').addEventListener('click', toggle);
$('#prev').addEventListener('click', () => step(-1));
$('#next').addEventListener('click', () => step(1));
$('#vol').addEventListener('input', (e) => { clearInterval(rampInt); clearInterval(fadeInt); state.volume = audio.volume = +e.target.value; save(false); });
$('#refresh').addEventListener('click', () => loadStations(true));
async function openAbout() {
  const info = await window.radio.appInfo();
  $('#aboutVer').textContent = `${info.version} verzió`;
  $('#aboutRuntime').textContent = `Electron ${info.electron} · Chromium ${info.chrome.split('.')[0]}`;
  const d = $('#about'); if (!d.open) d.showModal();
}
$('#aboutBtn').addEventListener('click', openAbout);
document.querySelectorAll('dialog.dlg').forEach((d) => d.addEventListener('click', (e) => { if (e.target === d) d.close(); }));   // háttérkattintás bezár
$('#export').addEventListener('click', async () => { if (await window.radio.exportSettings(snapshot())) say('Beállítások elmentve.'); });
$('#import').addEventListener('click', async () => {
  const d = await window.radio.importSettings();
  if (!d) return;
  if (d.error) return say(d.error);
  state.favorites = Array.isArray(d.favorites) ? d.favorites : [];
  state.resumeOnStart = !!d.resumeOnStart;
  if (typeof d.weatherEnabled === 'boolean') state.weather.enabled = d.weatherEnabled;
  if (typeof d.weatherCity === 'string') state.weather.city = d.weatherCity;
  scheduleWeather();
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
  state.weather = { enabled: st.weatherEnabled !== false, city: st.weatherCity || '' };
  state.updatedAt = st.updatedAt || 0;
  if (st.alarm) state.alarm = Object.assign(state.alarm, st.alarm);
  window.radio.setAlarm(state.alarm); renderAlarmBtn();
  audio.volume = state.volume; $('#vol').value = state.volume;

  state.stations = await window.radio.cachedStations();     // azonnal a gyorsítótár…
  renderGenres();
  setTab(state.favorites.length ? 'fav' : 'all');            // alapnézet: a kedvencek (ha van)
  scheduleWeather();
  await loadStations(false);                                 // …közben frissítés
  if (state.resumeOnStart && state.lastStationId) {
    const s = state.stations.find((x) => x.id === state.lastStationId);
    if (s) play(s, state.stations);
  }
})();
