// Helyi időjárás az Open-Meteo szolgáltatásból (https://open-meteo.com, kulcs és regisztráció nélkül).
// Hely: a megadott város; ennek hiányában az IP-címből becsült (város szintű) hely.
(function (root) {
  const UA = 'Kolibri-Radio-desktop/1.1 (https://github.com/mszabi22/Kolibri-Radio)';

  const W = {
    describe(code) {
      if (code === 0) return 'derült';
      if (code === 1) return 'többnyire derült';
      if (code === 2) return 'részben felhős';
      if (code === 3) return 'borult';
      if (code === 45 || code === 48) return 'köd';
      if (code >= 51 && code <= 57) return 'szitálás';
      if (code >= 61 && code <= 67) return 'eső';
      if (code >= 71 && code <= 77) return 'havazás';
      if (code >= 80 && code <= 82) return 'zápor';
      if (code === 85 || code === 86) return 'hózápor';
      if (code >= 95 && code <= 99) return 'zivatar';
      return '';
    },

    /** @param deps {fetch, forecastBase?, geoBase?, ipBase?} */
    createService(deps) {
      const f = deps.fetch;
      const forecastBase = deps.forecastBase || 'https://api.open-meteo.com';
      const geoBase = deps.geoBase || 'https://geocoding-api.open-meteo.com';
      const ipBase = deps.ipBase || 'https://ipwho.is';
      const seasonalBase = deps.seasonalBase || 'https://seasonal-api.open-meteo.com';
      const json = async (url) => {
        const r = await f(url, { headers: { 'User-Agent': UA } });
        if (!r.ok) throw new Error('HTTP ' + r.status);
        return r.json();
      };

      async function locate(city) {
        if (city && city.trim()) {
          const j = await json(`${geoBase}/v1/search?name=${encodeURIComponent(city.trim())}&count=1&language=hu&format=json`);
          const r = j.results && j.results[0];
          if (!r) throw new Error('nincs ilyen város');
          return { lat: r.latitude, lon: r.longitude, name: r.name || city.trim() };
        }
        const j = await json(`${ipBase}/?fields=success,latitude,longitude,city`);
        if (j.success === false || typeof j.latitude !== 'number') throw new Error('a hely nem állapítható meg');
        return { lat: j.latitude, lon: j.longitude, name: j.city || null };
      }

      const DAILY = 'weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max';
      const HOURLY = 'temperature_2m,weather_code,precipitation_probability';
      const SEASONAL_DAILY = 'temperature_2m_max,temperature_2m_min,precipitation_sum';

      /** Ensemble előrejelzésnél a tagok (…_member01 …) átlaga; ensemble-mean modellnél egyetlen sor. */
      function meanSeries(daily, name) {
        const keys = Object.keys(daily).filter((k) => k === name || k.startsWith(name + '_member'));
        if (!keys.length) return null;
        const n = (daily.time || []).length;
        const out = [];
        for (let i = 0; i < n; i++) {
          let s = 0, c = 0;
          for (const k of keys) { const v = daily[k] && daily[k][i]; if (typeof v === 'number') { s += v; c++; } }
          out.push(c ? s / c : null);
        }
        return out;
      }

      /** 7 napos blokkok: átlagos max/min hőmérséklet és csapadékösszeg. */
      function weekly(dates, tmax, tmin, precip) {
        const out = [];
        for (let i = 0; i < dates.length; i += 7) {
          const idx = []; for (let j = i; j < Math.min(i + 7, dates.length); j++) idx.push(j);
          const vals = (arr) => idx.map((j) => arr && arr[j]).filter((x) => typeof x === 'number');
          const avg = (arr) => { const v = vals(arr); return v.length ? v.reduce((a, b) => a + b, 0) / v.length : null; };
          const sum = (arr) => { const v = vals(arr); return v.length ? v.reduce((a, b) => a + b, 0) : null; };
          out.push({ from: dates[idx[0]], to: dates[idx[idx.length - 1]], tMax: avg(tmax), tMin: avg(tmin), precip: sum(precip) });
        }
        return out;
      }

      /** 30 napos kilátás: ECMWF EC46 (szezonális API). Hibánál kivételt dob, a hívó a 16 napos adatra esik vissza. */
      async function outlook30(lat, lon) {
        const base = `${seasonalBase}/v1/seasonal?latitude=${lat}&longitude=${lon}&daily=${SEASONAL_DAILY}&forecast_days=30&timezone=auto`;
        let j;
        try { j = await json(base + '&models=ecmwf_ec46'); }
        catch (_) { j = await json(base); }
        const d = j.daily || {};
        const tmax = meanSeries(d, 'temperature_2m_max'), tmin = meanSeries(d, 'temperature_2m_min'), precip = meanSeries(d, 'precipitation_sum');
        if (!tmax || !tmin || (d.time || []).length < 20) throw new Error('nincs hosszú távú adat');
        return weekly(d.time, tmax, tmin, precip);
      }

      return {
        /**
         * Előrejelzés: óránként (ma), naponta (16 nap) és heti bontásban (30 nap).
         * @returns {Promise<{place, utcOffset, days, hours, weeks, longRange}|{error:string}>}
         */
        async getForecast(city) {
          let p;
          try { p = await locate(city); }
          catch (_) { return { error: city && city.trim() ? 'A megadott várost nem találom.' : 'A hely nem állapítható meg. Adj meg egy várost.' }; }
          const lat = p.lat.toFixed(2), lon = p.lon.toFixed(2);
          let j;
          try { j = await json(`${forecastBase}/v1/forecast?latitude=${lat}&longitude=${lon}&daily=${DAILY}&hourly=${HOURLY}&forecast_days=16&timezone=auto`); }
          catch (_) { return { error: 'Az előrejelzés most nem érhető el.' }; }
          const d = j.daily || {}, h = j.hourly || {};
          const at = (arr, i) => (arr ? arr[i] : null);
          const days = (d.time || []).map((t, i) => ({
            date: t, code: at(d.weather_code, i), tMax: at(d.temperature_2m_max, i), tMin: at(d.temperature_2m_min, i),
            precip: at(d.precipitation_sum, i), prob: at(d.precipitation_probability_max, i), wind: at(d.wind_speed_10m_max, i)
          }));
          const hours = (h.time || []).slice(0, 72).map((t, i) => ({ time: t, code: at(h.weather_code, i), temp: at(h.temperature_2m, i), prob: at(h.precipitation_probability, i) }));
          let weeks, longRange = false;
          try { weeks = await outlook30(lat, lon); longRange = true; }
          catch (_) { weeks = weekly(days.map((x) => x.date), days.map((x) => x.tMax), days.map((x) => x.tMin), days.map((x) => x.precip)); }
          return { place: p.name, utcOffset: j.utc_offset_seconds || 0, days, hours, weeks, longRange };
        },

        /** @returns {Promise<{temp:number, code:number, place:string|null}|{error:string}>} */
        async get(city) {
          let p;
          try { p = await locate(city); }
          catch (_) { return { error: city && city.trim() ? 'A megadott várost nem találom.' : 'A hely nem állapítható meg. Adj meg egy várost.' }; }
          try {
            const j = await json(`${forecastBase}/v1/forecast?latitude=${p.lat.toFixed(2)}&longitude=${p.lon.toFixed(2)}&current=temperature_2m,weather_code&timezone=auto`);
            return { temp: Math.round(j.current.temperature_2m), code: j.current.weather_code, place: p.name };
          } catch (_) { return { error: 'Az időjárás most nem érhető el.' }; }
        }
      };
    }
  };
  if (typeof module !== 'undefined' && module.exports) module.exports = W; else root.Weather = W;
})(typeof window !== 'undefined' ? window : this);
