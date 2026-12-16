const { app, BrowserWindow, ipcMain, dialog, net, shell } = require('electron');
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
let proxyPort = 0;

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
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false }
  });
  win.setMenu(null);
  win.loadFile(path.join(__dirname, 'renderer', 'index.html'));
  win.webContents.setWindowOpenHandler(({ url }) => { shell.openExternal(url); return { action: 'deny' }; });
}

app.whenReady().then(() => {
  const server = createProxy((title) => { if (win && !win.isDestroyed()) win.webContents.send('icy', title); });
  server.listen(0, '127.0.0.1', () => { proxyPort = server.address().port; createWindow(); });
});

app.on('window-all-closed', () => app.quit());
