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

// ---------- előrejelzés (ma / 3 nap / 1 hét / 30 nap) ----------
const http2 = require('http');
const assert2 = require('assert');
const Weather2 = require('../weather');

function dates(n, start = '2026-12-28') {
  const out = []; const d = new Date(start + 'T00:00:00Z');
  for (let i = 0; i < n; i++) { out.push(d.toISOString().slice(0, 10)); d.setUTCDate(d.getUTCDate() + 1); }
  return out;
}
function mockServer({ seasonal }) {
  const seen = [];
  const srv = http2.createServer((req, res) => {
    const u = new URL(req.url, 'http://x'); seen.push(req.url);
    res.setHeader('Content-Type', 'application/json');
    if (u.pathname === '/v1/search') return res.end(JSON.stringify({ results: [{ name: 'Pécs', latitude: 46.0727, longitude: 18.2323 }] }));
    if (u.pathname === '/v1/forecast') {
      const t = dates(16);
      const hours = []; for (let i = 0; i < 16 * 24; i++) hours.push(`${t[Math.floor(i / 24)]}T${String(i % 24).padStart(2, '0')}:00`);
      return res.end(JSON.stringify({
        utc_offset_seconds: 3600,
        daily: { time: t, weather_code: t.map(() => 3), temperature_2m_max: t.map((_, i) => 5 + i), temperature_2m_min: t.map((_, i) => i), precipitation_sum: t.map(() => 1), precipitation_probability_max: t.map(() => 40), wind_speed_10m_max: t.map(() => 12) },
        hourly: { time: hours, temperature_2m: hours.map(() => 4), weather_code: hours.map(() => 61), precipitation_probability: hours.map(() => 30) }
      }));
    }
    if (u.pathname === '/v1/seasonal') {
      if (!seasonal) { res.statusCode = 500; return res.end('{}'); }
      if (seasonal === 'no-models' && u.searchParams.get('models')) { res.statusCode = 400; return res.end('{}'); }
      const t = dates(30), daily = { time: t };
      for (const m of ['', '_member01', '_member02']) {                       // ensemble tagok: az átlagot kell venni
        daily['temperature_2m_max' + m] = t.map(() => (m === '_member01' ? 2 : 4));
        daily['temperature_2m_min' + m] = t.map(() => -2);
        daily['precipitation_sum' + m] = t.map(() => 3);
      }
      return res.end(JSON.stringify({ daily }));
    }
    res.statusCode = 404; res.end('{}');
  });
  return { srv, seen };
}

(async () => {
  for (const mode of [true, 'no-models', false]) {
    const { srv, seen } = mockServer({ seasonal: mode });
    await new Promise((r) => srv.listen(0, '127.0.0.1', r));
    const base = `http://127.0.0.1:${srv.address().port}`;
    const svc = Weather2.createService({ fetch, forecastBase: base, geoBase: base, ipBase: base, seasonalBase: base });
    const r = await svc.getForecast('Pécs');
    assert2.strictEqual(r.place, 'Pécs');
    assert2.strictEqual(r.days.length, 16);
    assert2.strictEqual(r.days[2].tMax, 7);
    assert2.ok(r.hours.length >= 48 && r.hours[0].time === '2026-12-28T00:00');
    assert2.strictEqual(r.utcOffset, 3600);
    if (mode) {
      assert2.strictEqual(r.longRange, true);
      assert2.strictEqual(r.weeks.length, 5);                                  // 30 nap = 4 hét + 2 nap
      assert2.ok(Math.abs(r.weeks[0].tMax - (4 + 2 + 4) / 3) < 1e-9);          // tagok átlaga
      assert2.strictEqual(r.weeks[0].precip, 3 * 7);
      assert2.strictEqual(r.weeks[4].from, dates(30)[28]);
    } else {
      assert2.strictEqual(r.longRange, false);                                  // 16 napos tartalék
      assert2.strictEqual(r.weeks.length, 3);
    }
    if (mode === 'no-models') assert2.ok(seen.some((u) => u.includes('/v1/seasonal') && !u.includes('models=')), 'models nélküli újrapróbálás hiányzik');
    srv.close();
  }
  const dead = Weather2.createService({ fetch, forecastBase: 'http://127.0.0.1:1', geoBase: 'http://127.0.0.1:1', ipBase: 'http://127.0.0.1:1' });
  assert2.ok((await dead.getForecast('')).error);
  console.log('Előrejelzés-teszt rendben');
})();
