// Műfaj-címkék tisztítása és magyar nevei — az Android-verzió Genres.kt-jával azonos logika.
(function (root) {
  const ignore = new Set(['hungary', 'hungarian', 'magyar', 'magyarország', 'hu', 'radio', 'rádió', 'music', 'zene',
    'budapest', 'fm', 'online', 'internet', 'stream', 'live', 'hungarian music', 'mp3', 'aac']);
  const hu = {
    'news': 'Hírek', 'talk': 'Beszélgetős', 'classical': 'Klasszikus', 'folk': 'Népzene', 'oldies': 'Retro',
    'hits': 'Slágerek', 'electronic': 'Elektronikus', 'dance': 'Dance', 'pop': 'Pop', 'rock': 'Rock', 'jazz': 'Jazz',
    'hip hop': 'Hip-hop', 'house': 'House', 'sport': 'Sport', 'kids': 'Gyerek', 'religious': 'Vallási',
    'christian': 'Keresztény', 'schlager': 'Sláger', 'country': 'Country', 'blues': 'Blues', 'metal': 'Metal',
    'alternative': 'Alternatív', 'latin': 'Latin', 'reggae': 'Reggae', 'techno': 'Techno', 'trance': 'Trance',
    'ambient': 'Ambient', 'chillout': 'Chillout', 'lounge': 'Lounge', 'disco': 'Disco', 'funk': 'Funk', 'soul': 'Soul',
    'r&b': 'R&B', 'rap': 'Rap', 'culture': 'Kultúra', 'public radio': 'Közszolgálati', 'local': 'Helyi',
    'regional': 'Regionális', 'top 40': 'Top 40', '80s': '80-as évek', '90s': '90-es évek', '70s': '70-es évek',
    '60s': '60-as évek', '00s': '2000-es évek', 'gypsy': 'Cigányzene', 'operett': 'Operett', 'opera': 'Opera',
    'instrumental': 'Instrumentális', 'easy listening': 'Könnyűzene'
  };
  const G = {
    normalize(raw) {
      const t = String(raw).trim().toLowerCase();
      return t.length < 3 || ignore.has(t) ? null : t;
    },
    label(tag) { return hu[tag] || tag.charAt(0).toUpperCase() + tag.slice(1); }
  };
  if (typeof module !== 'undefined' && module.exports) module.exports = G; else root.Genres = G;
})(typeof window !== 'undefined' ? window : this);
