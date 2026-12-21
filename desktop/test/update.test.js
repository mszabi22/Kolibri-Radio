// Önteszt: kamu GitHub API-val (letöltés, ellenőrző összeg, verziók összehasonlítása).
const http = require('http');
const assert = require('assert');
const crypto = require('crypto');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { createUpdater, cmpVer } = require('../update');

assert.ok(cmpVer('1.2.0', '1.1.9') > 0);
assert.ok(cmpVer('1.10.0', '1.9.0') > 0);
assert.ok(cmpVer('v2.0.0', '1.99.99') > 0);
assert.strictEqual(cmpVer('1.2.0', '1.2.0'), 0);
assert.ok(cmpVer('1.2.0-rc1', '1.2.0') < 0);

const payload = crypto.randomBytes(300000);
const good = crypto.createHash('sha256').update(payload).digest('hex');
let sums = `${good}  android.Radio-1.2.0-x86_64.AppImage\n`;
let latestTag = 'v1.2.0';
let notFound = false;

const srv = http.createServer((req, res) => {
  if (req.url === '/repos/mszabi22/android.Radio/releases/latest') {
    if (notFound) { res.statusCode = 404; return res.end('{}'); }
    const b = `http://127.0.0.1:${srv.address().port}`;
    res.setHeader('Content-Type', 'application/json');
    return res.end(JSON.stringify({
      tag_name: latestTag, html_url: b + '/release', body: 'Új funkciók',
      assets: [
        { name: 'android.Radio-1.2.0.apk', browser_download_url: b + '/dl/a.apk', size: 1 },
        { name: 'android.Radio-1.2.0-x86_64.AppImage', browser_download_url: b + '/dl/app', size: payload.length },
        { name: 'SHA256SUMS.txt', browser_download_url: b + '/dl/sums', size: 1 }
      ]
    }));
  }
  if (req.url === '/dl/app') { res.setHeader('Content-Length', payload.length); return res.end(payload); }
  if (req.url === '/dl/sums') return res.end(sums);
  res.statusCode = 404; res.end();
});

srv.listen(0, '127.0.0.1', async () => {
  const u = createUpdater({ fetch, apiBase: `http://127.0.0.1:${srv.address().port}` });
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'upd-'));
  try {
    let r = await u.check('1.1.0');
    assert.strictEqual(r.newer, true); assert.strictEqual(r.latest, '1.2.0');
    assert.strictEqual(r.asset.name, 'android.Radio-1.2.0-x86_64.AppImage'); assert.ok(r.sumsUrl);

    const dest = path.join(dir, 'new.AppImage'); const progress = [];
    await u.download(r, dest, (p) => progress.push(p));
    assert.ok(fs.readFileSync(dest).equals(payload)); assert.strictEqual(progress[progress.length - 1], 100);
    assert.ok(!fs.existsSync(dest + '.part'));

    sums = `${'0'.repeat(64)}  android.Radio-1.2.0-x86_64.AppImage\n`;        // rossz összeg
    const bad = path.join(dir, 'bad.AppImage');
    await assert.rejects(u.download(r, bad), /ellenőrző összeg/);
    assert.ok(!fs.existsSync(bad) && !fs.existsSync(bad + '.part'));

    assert.strictEqual((await u.check('1.2.0')).newer, false);               // naprakész
    notFound = true;
    assert.ok((await u.check('1.1.0')).error.includes('kiadás'));
    console.log('Frissítés-teszt rendben');
  } finally { srv.close(); fs.rmSync(dir, { recursive: true, force: true }); }
});
