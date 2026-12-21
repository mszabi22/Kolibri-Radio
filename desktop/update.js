// Önfrissítés a GitHub legfrissebb kiadásából (https://github.com/mszabi22/android.Radio/releases).
// A letöltött AppImage-et a kiadás SHA256SUMS.txt fájlával ellenőrizzük.
const crypto = require('crypto');
const fs = require('fs');

const REPO = 'mszabi22/android.Radio';

/** Pozitív, ha a > b. Az előzetes verzió (pl. 1.2.0-rc1) a végleges előtt van. */
function cmpVer(a, b) {
  const core = (v) => String(v).replace(/^v/, '').split('+')[0].split('-')[0].split('.').map((x) => parseInt(x, 10) || 0);
  const x = core(a), y = core(b);
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    const d = (x[i] || 0) - (y[i] || 0);
    if (d) return d;
  }
  const pa = String(a).includes('-'), pb = String(b).includes('-');
  return pa === pb ? 0 : pa ? -1 : 1;
}

function createUpdater({ fetch, apiBase = 'https://api.github.com', repo = REPO, userAgent = 'android.Radio-desktop-updater' }) {
  const headers = { 'User-Agent': userAgent };

  async function check(current) {
    const r = await fetch(`${apiBase}/repos/${repo}/releases/latest`, { headers: { ...headers, Accept: 'application/vnd.github+json' } });
    if (r.status === 404) return { error: 'Még nincs közzétett kiadás (vagy a tároló nem nyilvános).' };
    if (!r.ok) return { error: `A GitHub nem válaszol (HTTP ${r.status}).` };
    const j = await r.json();
    const latest = String(j.tag_name).replace(/^v/, '');
    const base = { current, latest, pageUrl: j.html_url, notes: j.body || '' };
    if (cmpVer(latest, current) <= 0) return { ...base, newer: false };
    const assets = j.assets || [];
    const app = assets.find((a) => /\.AppImage$/.test(a.name));
    if (!app) return { ...base, newer: true, error: 'A kiadáshoz nincs AppImage csatolva.' };
    const sums = assets.find((a) => a.name === 'SHA256SUMS.txt');
    return { ...base, newer: true, asset: { name: app.name, url: app.browser_download_url, size: app.size }, sumsUrl: sums ? sums.browser_download_url : null };
  }

  /** Letölti és ellenőrzi; sikeres esetben a destFile a kész, ellenőrzött fájl. Hibánál kivételt dob. */
  async function download(info, destFile, onProgress = () => {}) {
    const part = destFile + '.part';
    const r = await fetch(info.asset.url, { headers });
    if (!r.ok) throw new Error(`Letöltési hiba: HTTP ${r.status}`);
    const total = parseInt(r.headers.get('content-length') || '0', 10) || info.asset.size || 0;
    const hash = crypto.createHash('sha256');
    const out = fs.createWriteStream(part);
    const reader = r.body.getReader();
    let done = 0, last = -1;
    try {
      for (;;) {
        const { done: end, value } = await reader.read();
        if (end) break;
        hash.update(value);
        if (!out.write(value)) await new Promise((res) => out.once('drain', res));
        done += value.length;
        if (total) { const p = Math.min(100, Math.floor((done * 100) / total)); if (p !== last) { last = p; onProgress(p); } }
      }
      await new Promise((res, rej) => out.end((e) => (e ? rej(e) : res())));
    } catch (e) { out.destroy(); fs.rmSync(part, { force: true }); throw e; }

    const actual = hash.digest('hex');
    if (info.sumsUrl) {
      const t = await (await fetch(info.sumsUrl, { headers })).text();
      const line = t.split('\n').map((l) => l.trim().split(/\s+/)).find((p) => p.length >= 2 && p[1].replace(/^\*/, '') === info.asset.name);
      if (!line || line[0].toLowerCase() !== actual) {
        fs.rmSync(part, { force: true });
        throw new Error('Az ellenőrző összeg nem egyezik, a letöltött fájlt eldobtam.');
      }
    }
    fs.renameSync(part, destFile);
  }

  return { check, download };
}

module.exports = { createUpdater, cmpVer };
