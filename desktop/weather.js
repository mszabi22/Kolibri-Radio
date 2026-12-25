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

      return {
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
