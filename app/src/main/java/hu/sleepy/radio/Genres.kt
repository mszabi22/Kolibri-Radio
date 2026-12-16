package hu.sleepy.radio

/** Műfaj-címkék tisztítása és magyar megjelenítési nevei. */
object Genres {
    private val ignore = setOf(
        "hungary", "hungarian", "magyar", "magyarország", "hu", "radio", "rádió", "music", "zene",
        "budapest", "fm", "online", "internet", "stream", "live", "hungarian music", "mp3", "aac",
    )

    private val hu = mapOf(
        "news" to "Hírek", "talk" to "Beszélgetős", "classical" to "Klasszikus", "folk" to "Népzene",
        "oldies" to "Retro", "hits" to "Slágerek", "electronic" to "Elektronikus", "dance" to "Dance",
        "pop" to "Pop", "rock" to "Rock", "jazz" to "Jazz", "hip hop" to "Hip-hop", "house" to "House",
        "sport" to "Sport", "kids" to "Gyerek", "religious" to "Vallási", "christian" to "Keresztény",
        "schlager" to "Sláger", "country" to "Country", "blues" to "Blues", "metal" to "Metal",
        "alternative" to "Alternatív", "latin" to "Latin", "reggae" to "Reggae", "techno" to "Techno",
        "trance" to "Trance", "ambient" to "Ambient", "chillout" to "Chillout", "lounge" to "Lounge",
        "disco" to "Disco", "funk" to "Funk", "soul" to "Soul", "r&b" to "R&B", "rap" to "Rap",
        "culture" to "Kultúra", "public radio" to "Közszolgálati", "local" to "Helyi", "regional" to "Regionális",
        "top 40" to "Top 40", "80s" to "80-as évek", "90s" to "90-es évek", "70s" to "70-es évek",
        "60s" to "60-as évek", "00s" to "2000-es évek", "gypsy" to "Cigányzene", "operett" to "Operett",
        "opera" to "Opera", "instrumental" to "Instrumentális", "easy listening" to "Könnyűzene",
    )

    fun normalize(raw: String): String? {
        val t = raw.trim().lowercase()
        return if (t.length < 3 || t in ignore) null else t
    }

    fun label(tag: String): String = hu[tag] ?: tag.replaceFirstChar { it.uppercase() }
}
