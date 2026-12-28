const { app, BrowserWindow, ipcMain, dialog, net, shell, Tray, Menu, nativeImage } = require('electron');
const os = require('os');
const { execFile, spawn } = require('child_process');
const path = require('path');
const fs = require('fs');
// Az adatmappa a régi néven marad, így az átnevezés nem viszi el a beállításokat és a kedvenceket
app.setPath('userData', path.join(app.getPath('appData'), 'android.Radio'));

const Genres = require('./genres');
const Alarm = require('./alarm');
const Weather = require('./weather');
const { createUpdater } = require('./update');
const { createProxy } = require('./icy-proxy');

// Médiabillentyűk és MPRIS (a környezet médiavezérlői) Linuxon
app.commandLine.appendSwitch('lang', 'hu');                       // magyar nyelvű beépített elemek (24 órás időválasztó)
app.commandLine.appendSwitch('enable-features', 'MediaSessionService,HardwareMediaKeyHandling');
// AppImage-ben a chrome-sandbox nem kap SUID-jogot; az app csak saját, helyi tartalmat tölt be.
if (process.platform === 'linux') app.commandLine.appendSwitch('no-sandbox');

const UA = 'Kolibri-Radio-desktop/1.0 (https://github.com/mszabi22/Kolibri-Radio)';
const SERVERS = ['de1', 'de2', 'fr1', 'nl1', 'at1'].map((s) => `https://${s}.api.radio-browser.info`);
const QUERY = '/json/stations/search?countrycode=HU&hidebroken=true&order=clickcount&reverse=true&limit=1000';

const userFile = (n) => path.join(app.getPath('userData'), n);
let win = null;
let tray = null;
let quitting = false;
let proxyPort = 0;
let playerState = { playing: false, name: '', title: '', sleepEnds: 0 };
const startHidden = process.argv.includes('--hidden');

function normalize(list) {
  const seen = new Set();
  const out = [];
  for (const o of list) {
    const name = (o.name || '').trim();
    const url = (o.url_resolved || o.url || '').trim();
    if (!name || !url || seen.has(name.toLowerCase())) continue;
    if (o.hls === 1 && !url.endsWith('.m3u8')) continue;
    seen.add(name.toLowerCase());
    const tags = [...new Set(String(o.tags || '').split(',').map(Genres.normalize).filter(Boolean))].slice(0, 8);
    out.push({ id: o.stationuuid, name, url, logo: /^http/.test(o.favicon || '') ? o.favicon : null, tags, bitrate: o.bitrate || 0 });
  }
  return out;
}

async function fetchStations() {
  for (const base of SERVERS) {
    try {
      const r = await net.fetch(base + QUERY, { headers: { 'User-Agent': UA } });
      if (!r.ok) continue;
      const list = normalize(await r.json());
      if (list.length) { fs.writeFileSync(userFile('stations.json'), JSON.stringify(list)); return list; }
    } catch (_) { /* következő tükörszerver */ }
  }
  return null;
}

function readJson(file, fallback) {
  try { return JSON.parse(fs.readFileSync(file, 'utf8')); } catch (_) { return fallback; }
}

ipcMain.handle('stations:cached', () => readJson(userFile('stations.json'), []));
ipcMain.handle('stations:fetch', () => fetchStations());
ipcMain.handle('app:info', () => ({ version: app.getVersion(), electron: process.versions.electron, chrome: process.versions.chrome }));
const weatherService = Weather.createService({ fetch: (u, o) => net.fetch(u, o) });
ipcMain.handle('weather:get', (_e, city) => weatherService.get(city));
ipcMain.handle('weather:forecast', (_e, city) => weatherService.getForecast(city));
// ---------- önfrissítés (GitHub) ----------
const updater = createUpdater({ fetch: (u, o) => net.fetch(u, o) });
let lastCheck = null;
let updating = false;

/** Amelyik AppImage-et cseréljük: a rendszerbe telepített másolat, ennek hiányában a futó fájl. */
function updateTarget() {
  const installed = path.join(dataHome(), 'android-radio', 'android.Radio.AppImage');
  if (fs.existsSync(installed)) return installed;
  return process.env.APPIMAGE || null;
}

ipcMain.handle('update:check', async () => {
  try {
    lastCheck = await updater.check(app.getVersion());
    return { ...lastCheck, canInstall: !!updateTarget() };
  } catch (e) { return { error: 'Nem sikerült a keresés: ' + (e.message || e) }; }
});

ipcMain.handle('update:install', async () => {
  const target = updateTarget();
  if (updating) return { error: 'A frissítés már folyamatban van.' };
  if (!target) return { error: 'A frissítés csak az AppImage-ből működik.' };
  if (!lastCheck || !lastCheck.newer || !lastCheck.asset) return { error: 'Előbb keress frissítést.' };
  updating = true;
  try {
    const tmp = target + '.new';
    await updater.download(lastCheck, tmp, (p) => { if (win && !win.isDestroyed()) win.webContents.send('update:progress', p); });
    fs.chmodSync(tmp, 0o755);
    fs.renameSync(tmp, target);          // a futó példány a régi fájlt használja tovább, az új a következő indításkor él
    // Rövid várakozás után új példányt indítunk (a régi addigra kilép és elengedi az egypéldányos zárat)
    spawn('/bin/sh', ['-c', 'sleep 2; exec "$0"', target], { detached: true, stdio: 'ignore' }).unref();
    quitting = true;
    setTimeout(() => app.quit(), 300);
    return { ok: true };
  } catch (e) {
    updating = false;
    return { error: e.message || String(e) };
  }
});

ipcMain.handle('proxy:port', () => proxyPort);
ipcMain.handle('store:load', () => readJson(userFile('settings.json'), {}));
ipcMain.handle('store:save', (_e, data) => { fs.writeFileSync(userFile('settings.json'), JSON.stringify(data)); return true; });

ipcMain.handle('settings:export', async (_e, data) => {
  const r = await dialog.showSaveDialog(win, {
    title: 'Beállítások mentése', defaultPath: 'android-radio-settings.json',
    filters: [{ name: 'JSON', extensions: ['json'] }]
  });
  if (r.canceled || !r.filePath) return false;
  fs.writeFileSync(r.filePath, JSON.stringify(data, null, 2));
  return true;
});

ipcMain.handle('settings:import', async () => {
  const r = await dialog.showOpenDialog(win, { title: 'Beállítások betöltése', properties: ['openFile'], filters: [{ name: 'JSON', extensions: ['json'] }] });
  if (r.canceled || !r.filePaths[0]) return null;
  const data = readJson(r.filePaths[0], null);
  return data && data.app === 'android.Radio' ? data : { error: 'Ez nem Kolibri Rádió beállításfájl.' };
});

function createWindow() {
  win = new BrowserWindow({
    width: 1080, height: 720, minWidth: 760, minHeight: 520,
    backgroundColor: '#0C1428', title: 'Kolibri Rádió', icon: path.join(__dirname, 'icon.png'),
    autoHideMenuBar: true, show: false,
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false, backgroundThrottling: false }
  });
  win.setMenu(null);
  win.once('ready-to-show', () => { if (!(startHidden && tray)) win.show(); });
  // A bezárás a tálcára teszi az appot (a zene szól tovább); kilépés: tálca menü → Kilépés.
  win.on('close', (e) => { if (!quitting && tray) { e.preventDefault(); win.hide(); } });
  win.loadFile(path.join(__dirname, 'renderer', 'index.html'));
  win.webContents.setWindowOpenHandler(({ url }) => { shell.openExternal(url); return { action: 'deny' }; });
}

// ---------- tálca ----------
const send = (cmd) => { if (win && !win.isDestroyed()) win.webContents.send('cmd', cmd); };
function showWindow() { if (win) { win.show(); win.focus(); } }
function toggleWindow() { if (win && win.isVisible() && win.isFocused()) win.hide(); else showWindow(); }

function updateTray() {
  if (!tray) return;
  const { playing, name, title, sleepEnds } = playerState;
  tray.setToolTip(name ? (title ? `${name} – ${title}` : name) : 'Kolibri Rádió');
  tray.setContextMenu(Menu.buildFromTemplate([
    { label: 'Megnyitás / elrejtés', click: toggleWindow },
    { type: 'separator' },
    { label: playing ? 'Szünet' : 'Lejátszás', enabled: !!name, click: () => send('toggle') },
    { label: 'Előző adó', enabled: !!name, click: () => send('prev') },
    { label: 'Következő adó', enabled: !!name, click: () => send('next') },
    { type: 'separator' },
    { type: 'separator' },
    {
      label: sleepEnds ? `Elalvás-időzítő (kikapcsol: ${new Date(sleepEnds).toLocaleTimeString('hu-HU', { hour: '2-digit', minute: '2-digit' })})` : 'Elalvás-időzítő',
      submenu: [15, 30, 45, 60, 90].map((m) => ({ label: `${m} perc`, click: () => send('sleep:' + m) }))
        .concat([{ type: 'separator' }, { label: 'Időzítő törlése', enabled: !!sleepEnds, click: () => send('sleep:off') }])
    },
    { label: 'Névjegy', click: () => { showWindow(); send('about'); } },
    { label: 'Kilépés', click: () => { quitting = true; app.quit(); } }
  ]));
}

function createTray() {
  try {
    const img = nativeImage.createFromPath(path.join(__dirname, 'icon.png')).resize({ width: 24, height: 24 });
    tray = new Tray(img);
    tray.on('click', toggleWindow);
    updateTray();
  } catch (_) { tray = null; }
}

// ---------- ébresztő (a főfolyamatban, hogy az ablak elrejtve is működjön) ----------
let alarm = null;
let alarmNext = null;
ipcMain.on('alarm:set', (_e, a) => { alarm = a; alarmNext = Alarm.nextAlarm(a); });
setInterval(() => {          // a falióra-időt hasonlítjuk, így altatás/felébresztés után is pontos
  if (!alarmNext) return;
  const late = Date.now() - alarmNext.getTime();
  if (late < 0) return;
  const once = !(alarm.days && alarm.days.length);
  alarmNext = once ? null : Alarm.nextAlarm(alarm, new Date());
  if (win && !win.isDestroyed() && !win.isVisible()) win.showInactive();
  if (win && !win.isDestroyed()) win.webContents.send('alarm', { once, skipped: late > 10 * 60 * 1000 });     // 10 percnél régebbi (átaludt) ébresztést nem játszunk le
}, 10000);

// ---------- indítás a rendszerrel (tálcára, hogy az ébresztő működjön) ----------
const dataHome = () => process.env.XDG_DATA_HOME || path.join(os.homedir(), '.local', 'share');
const autostartFile = () => path.join(process.env.XDG_CONFIG_HOME || path.join(os.homedir(), '.config'), 'autostart', 'android-radio.desktop');
ipcMain.handle('autostart:get', () => fs.existsSync(autostartFile()));
ipcMain.handle('autostart:set', (_e, on) => {
  try {
    if (!on) { fs.rmSync(autostartFile(), { force: true }); return false; }
    const installed = path.join(dataHome(), 'android-radio', 'android.Radio.AppImage');
    const target = fs.existsSync(installed) ? installed : process.env.APPIMAGE;
    if (!target) return false;                                 // fejlesztői módban nincs mit beállítani
    fs.mkdirSync(path.dirname(autostartFile()), { recursive: true });
    fs.writeFileSync(autostartFile(), [
      '[Desktop Entry]', 'Type=Application', 'Name=Kolibri Rádió', 'Comment=Magyar online rádiók (tálcára indul)',
      `Exec="${target}" --hidden`, 'Icon=android-radio', 'Terminal=false', 'X-GNOME-Autostart-enabled=true', ''
    ].join('\n'));
    return true;
  } catch (_) { return fs.existsSync(autostartFile()); }
});

ipcMain.on('player:state', (_e, s) => { playerState = s || playerState; updateTray(); });

// ---------- telepítés a rendszerbe (első indításkor, AppImage-ből) ----------
async function integrate() {
  const src = process.env.APPIMAGE;
  if (process.platform !== 'linux' || !src) return;
  try {
    const dataDir = dataHome();
    const appDir = path.join(dataDir, 'android-radio');
    const target = path.join(appDir, 'android.Radio.AppImage');
    const stamp = path.join(appDir, '.version');
    const desktopFile = path.join(dataDir, 'applications', 'android-radio.desktop');
    const iconFile = path.join(dataDir, 'icons', 'hicolor', '512x512', 'apps', 'android-radio.png');
    const ver = `${app.getVersion()}:${fs.statSync(src).size}`;
    const same = (f, text) => { try { return fs.readFileSync(f, 'utf8').includes(text); } catch (_) { return false; } };
    if (fs.existsSync(target) && fs.existsSync(iconFile) && same(stamp, ver) && same(desktopFile, `"${target}"`)) return;

    fs.mkdirSync(appDir, { recursive: true });
    fs.mkdirSync(path.dirname(desktopFile), { recursive: true });
    fs.mkdirSync(path.dirname(iconFile), { recursive: true });
    if (path.resolve(src) !== target) {                     // átmeneti fájl + átnevezés: futó fájlt nem írunk felül
      await fs.promises.copyFile(src, target + '.tmp');
      fs.chmodSync(target + '.tmp', 0o755);
      fs.renameSync(target + '.tmp', target);
    }
    fs.writeFileSync(iconFile, fs.readFileSync(path.join(__dirname, 'icon.png')));
    fs.writeFileSync(desktopFile, [
      '[Desktop Entry]', 'Type=Application', 'Name=Kolibri Rádió',
      'GenericName=Magyar online rádiók', 'Comment=Magyarországi online rádiók hallgatása',
      `Exec="${target}"`, 'Icon=android-radio', 'Terminal=false',
      'Categories=AudioVideo;Audio;Player;', 'Keywords=rádió;radio;zene;', 'StartupWMClass=android-radio', ''
    ].join('\n'));
    fs.writeFileSync(stamp, ver);
    execFile('update-desktop-database', [path.dirname(desktopFile)], () => {});
    execFile('gtk-update-icon-cache', ['-q', '-t', path.join(dataDir, 'icons', 'hicolor')], () => {});
  } catch (_) { /* a telepítés nem kritikus: az app így is fut */ }
}

if (!app.requestSingleInstanceLock()) app.quit();
app.on('second-instance', showWindow);
app.on('before-quit', () => { quitting = true; });

app.whenReady().then(() => {
  integrate();
  createTray();
  const server = createProxy((title) => { if (win && !win.isDestroyed()) win.webContents.send('icy', title); });
  server.listen(0, '127.0.0.1', () => { proxyPort = server.address().port; createWindow(); });
});

app.on('window-all-closed', () => { if (!tray) app.quit(); });
