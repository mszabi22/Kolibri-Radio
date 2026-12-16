// Önteszt: kamu ICY-szerver → proxy → a hang tiszta, a cím kinyerve.
const http = require('http');
const assert = require('assert');
const { createProxy } = require('../icy-proxy');

const METAINT = 16;
const audio = Buffer.alloc(METAINT * 4, 0xAB);
function metaBlock(title) {
  const s = Buffer.from(`StreamTitle='${title}';`, 'utf8');
  const len = Math.ceil(s.length / 16);
  return Buffer.concat([Buffer.from([len]), s, Buffer.alloc(len * 16 - s.length)]);
}

const icy = http.createServer((req, res) => {
  assert.strictEqual(req.headers['icy-metadata'], '1');
  res.writeHead(200, { 'Content-Type': 'audio/mpeg', 'icy-metaint': String(METAINT) });
  const parts = [];
  for (let i = 0; i < 4; i++) {
    parts.push(audio.subarray(i * METAINT, (i + 1) * METAINT));
    parts.push(i === 1 ? metaBlock('Presser Gábor – Árvíztűrő tükörfúrógép') : Buffer.from([0]));
  }
  res.end(Buffer.concat(parts));
});

const titles = [];
const proxy = createProxy((t) => titles.push(t));
icy.listen(0, '127.0.0.1', () => proxy.listen(0, '127.0.0.1', () => {
  const url = `http://127.0.0.1:${icy.address().port}/live`;
  http.get(`http://127.0.0.1:${proxy.address().port}/stream?url=${encodeURIComponent(url)}`, (r) => {
    const chunks = [];
    r.on('data', (c) => chunks.push(c));
    r.on('end', () => {
      const got = Buffer.concat(chunks);
      assert.ok(got.equals(audio), 'a kiszolgált hang nem azonos az eredetivel');
      assert.ok(titles.includes('Presser Gábor – Árvíztűrő tükörfúrógép'), 'hiányzik a cím: ' + JSON.stringify(titles));
      console.log('ICY proxy teszt rendben:', JSON.stringify(titles));
      icy.close(); proxy.close();
    });
  });
}));
