// Az ébresztő következő időpontja — a főfolyamat és a felület is ezt használja.
(function (root) {
  const A = {
    /** @param a {enabled, time:'HH:MM', days:[1..7] (1=hétfő, üres=egyszer), stationId} */
    nextAlarm(a, from = new Date()) {
      if (!a || !a.enabled || !a.stationId || !/^\d{1,2}:\d{2}$/.test(a.time || '')) return null;
      const [h, m] = a.time.split(':').map(Number);
      for (let i = 0; i <= 7; i++) {
        const d = new Date(from.getFullYear(), from.getMonth(), from.getDate() + i, h, m, 0, 0);
        const dow = ((d.getDay() + 6) % 7) + 1;
        if (a.days && a.days.length && !a.days.includes(dow)) continue;
        if (d > from) return d;
      }
      return null;
    }
  };
  if (typeof module !== 'undefined' && module.exports) module.exports = A; else root.Alarm = A;
})(typeof window !== 'undefined' ? window : this);
