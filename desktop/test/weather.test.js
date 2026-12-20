// Önteszt: kamu Open-Meteo / IP-hely szerverekkel.
const http = require('http');
const assert = require('assert');
const Weather = require('../weather');

const requests = [];
const srv = http.createServer((req, res) => {
  requests.push(req.url);
  const u = new URL(req.url, 'http://x');
  res.setHeader('Content-Type', 'application/json');
  if (u.pathname === '/v1/search') {
    const name = u.searchParams.get('name');
    return res.end(JSON.stringify(name === 'Pécs' ? { results: [{ name: 'Pécs', latitude: 46.0727, longitude: 18.2323 }] } : {}));
  }
  if (u.pathname === '/v1/forecast') {
    assert.strictEqual(u.searchParams.get('latitude'), '46.07');          // két tizedesre kerekítve
    assert.strictEqual(u.searchParams.get('longitude'), '18.23');
    return res.end(JSON.stringify({ current: { temperature_2m: 12.6, weather_code: 61 } }));
  }
  if (u.pathname === '/') return res.end(JSON.stringify({ success: true, latitude: 46.0727, longitude: 18.2323, city: 'Pécs' }));
  res.statusCode = 404; res.end('{}');
});

srv.listen(0, '127.0.0.1', async () => {
  const base = `http://127.0.0.1:${srv.address().port}`;
  const svc = Weather.createService({ fetch, forecastBase: base, geoBase: base, ipBase: base });
  try {
    assert.deepStrictEqual(await svc.get('Pécs'), { temp: 13, code: 61, place: 'Pécs' });
    assert.deepStrictEqual(await svc.get(''), { temp: 13, code: 61, place: 'Pécs' });          // IP-alapú hely
    assert.ok((await svc.get('Nemlétezővárosx')).error.includes('várost'));
    const dead = Weather.createService({ fetch, forecastBase: base, geoBase: base, ipBase: 'http://127.0.0.1:1' });
    assert.ok((await dead.get('')).error.includes('hely'));
    assert.strictEqual(Weather.describe(61), 'eső');
    assert.strictEqual(Weather.describe(2), 'részben felhős');
    console.log('Időjárás-teszt rendben (' + requests.length + ' kérés)');
  } finally { srv.close(); }
});
