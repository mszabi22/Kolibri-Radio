const { app, BrowserWindow, ipcMain, dialog, net, shell, Tray, Menu, nativeImage } = require('electron');
const os = require('os');
const { execFile } = require('child_process');
const path = require('path');
const fs = require('fs');
const Genres = require('./genres');
const { createProxy } = require('./icy-proxy');

// Médiabillentyűk és MPRIS (a környezet médiavezérlői) Linuxon
app.commandLine.appendSwitch('enable-features', 'MediaSessionService,HardwareMediaKeyHandling');
// AppImage-ben a chrome-sandbox nem kap SUID-jogot; az app csak saját, helyi tartalmat tölt be.
if (process.platform === 'linux') app.commandLine.appendSwitch('no-sandbox');

const UA = 'android.Radio-desktop/1.0 (https://github.com/mszabi22/android.Radio)';
const SERVERS = ['de1', 'de2', 'fr1', 'nl1', 'at1'].map((s) => `https://${s}.api.radio-browser.info`);
const QUERY = '/json/stations/search?countrycode=HU&hidebroken=true&order=clickcount&reverse=true&limit=1000';

const userFile = (n) => path.join(app.getPath('userData'), n);
let win = null;
let tray = null;
let quitting = false;
let proxyPort = 0;
let playerState = { playing: false, name: '', title: '' };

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
  return data && data.app === 'android.Radio' ? data : { error: 'Ez nem android.Radio beállításfájl.' };
});

function createWindow() {
  win = new BrowserWindow({
    width: 1080, height: 720, minWidth: 760, minHeight: 520,
    backgroundColor: '#0C1428', title: 'android.Radio', icon: path.join(__dirname, 'icon.png'),
    autoHideMenuBar: true,
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false, backgroundThrottling: false }
  });
  win.setMenu(null);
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
  const { playing, name, title } = playerState;
  tray.setToolTip(name ? (title ? `${name} – ${title}` : name) : 'android.Radio');
  tray.setContextMenu(Menu.buildFromTemplate([
    { label: 'Megnyitás / elrejtés', click: toggleWindow },
    { type: 'separator' },
    { label: playing ? 'Szünet' : 'Lejátszás', enabled: !!name, click: () => send('toggle') },
    { label: 'Előző adó', enabled: !!name, click: () => send('prev') },
    { label: 'Következő adó', enabled: !!name, click: () => send('next') },
    { type: 'separator' },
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

ipcMain.on('player:state', (_e, s) => { playerState = s || playerState; updateTray(); });

// ---------- telepítés a rendszerbe (első indításkor, AppImage-ből) ----------
async function integrate() {
  const src = process.env.APPIMAGE;
  if (process.platform !== 'linux' || !src) return;
  try {
    const dataDir = process.env.XDG_DATA_HOME || path.join(os.homedir(), '.local', 'share');
    const appDir = path.join(dataDir, 'android-radio');
    const target = path.join(appDir, 'android.Radio.AppImage');
    const stamp = path.join(appDir, '.version');
    const desktopFile = path.join(dataDir, 'applications', 'android-radio.desktop');
    const iconFile = path.join(dataDir, 'icons', 'hicolor', '512x512', 'apps', 'android-radio.png');
    const ver = app.getVersion();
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
      '[Desktop Entry]', 'Type=Application', 'Name=android.Radio',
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
