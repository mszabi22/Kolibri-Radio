// Helyi proxy: egyetlen kapcsolaton tölti le az adást, kiszedi belőle az ICY-metaadatot (aktuális szám),
// és tiszta hangfolyamot szolgál ki a lejátszónak.
const http = require('http');
const https = require('https');

const UA = 'android.Radio-desktop/1.0 (https://github.com/mszabi22/android.Radio)';

function open(target, depth, cb, onError) {
  const lib = target.startsWith('https') ? https : http;
  const req = lib.get(target, { headers: { 'Icy-MetaData': '1', 'User-Agent': UA } }, (up) => {
    if ([301, 302, 303, 307, 308].includes(up.statusCode) && up.headers.location && depth < 5) {
      up.resume();
      return open(new URL(up.headers.location, target).toString(), depth + 1, cb, onError);
    }
    cb(up, req);
  });
  req.on('error', onError);
  req.setTimeout(15000, () => req.destroy(new Error('időtúllépés')));
  return req;
}

function parseTitle(buf) {
  const m = /StreamTitle='(.*?)';/s.exec(buf.toString('utf8'));
  return m ? m[1].trim() : '';
}

/** @param {(title:string)=>void} onTitle */
function createProxy(onTitle) {
  const server = http.createServer((req, res) => {
    const u = new URL(req.url, 'http://127.0.0.1');
    const target = u.pathname === '/stream' ? u.searchParams.get('url') : null;
    if (!target || !/^https?:\/\//i.test(target)) { res.writeHead(400); return res.end(); }

    let upstreamReq;
    req.on('close', () => upstreamReq && upstreamReq.destroy());
    onTitle('');

    upstreamReq = open(target, 0, (up) => {
      res.writeHead(200, { 'Content-Type': up.headers['content-type'] || 'audio/mpeg', 'Cache-Control': 'no-store' });
      const metaint = parseInt(up.headers['icy-metaint'] || '0', 10);
      if (!metaint) { up.pipe(res); return; }

      let state = 'audio', remaining = metaint, metaLen = 0, meta = Buffer.alloc(0);
      up.on('data', (chunk) => {
        let off = 0;
        while (off < chunk.length) {
          if (state === 'audio') {
            const n = Math.min(remaining, chunk.length - off);
            res.write(chunk.subarray(off, off + n));
            off += n; remaining -= n;
            if (remaining === 0) state = 'len';
          } else if (state === 'len') {
            metaLen = chunk[off++] * 16;
            if (metaLen === 0) { state = 'audio'; remaining = metaint; }
            else { state = 'meta'; meta = Buffer.alloc(0); }
          } else {
            const n = Math.min(metaLen - meta.length, chunk.length - off);
            meta = Buffer.concat([meta, chunk.subarray(off, off + n)]);
            off += n;
            if (meta.length === metaLen) { onTitle(parseTitle(meta)); state = 'audio'; remaining = metaint; }
          }
        }
      });
      up.on('end', () => res.end());
      up.on('error', () => res.end());
    }, () => { if (!res.headersSent) res.writeHead(502); res.end(); });
  });
  return server;
}

module.exports = { createProxy };
