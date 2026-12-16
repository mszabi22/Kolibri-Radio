package hu.sleepy.radio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * A magyarországi adók forrása a közösségi Radio Browser címtár (https://www.radio-browser.info).
 * A lista helyben gyorsítótárazva van, így hálózat nélkül is megnyílik az app (és az Android Auto lista).
 */
object StationRepository {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val UA = "android.Radio/1.0 (https://github.com/mszabi22/android.Radio)"
    private val servers = listOf("de1", "de2", "fr1", "nl1", "at1").map { "https://$it.api.radio-browser.info" }
    private const val QUERY = "/json/stations/search?countrycode=HU&hidebroken=true&order=clickcount&reverse=true&limit=1000"
    private val mutex = Mutex()

    @Volatile
    var stations: List<Station> = emptyList()
        private set

    fun find(id: String): Station? =
        stations.firstOrNull { it.id == id } ?: Store.favorites.value.firstOrNull { it.id == id }

    /** Gyorsítótárból (ha van), különben hálózatról. A szolgáltatás (Android Auto) ezt használja. */
    suspend fun ensureLoaded(ctx: Context): List<Station> = mutex.withLock {
        if (stations.isEmpty()) {
            readCache(ctx)?.let { stations = it }
            if (stations.isEmpty()) fetchAndStore(ctx)
        }
        stations
    }

    /** Frissítés hálózatról; siker esetén igaz. Hiba esetén a meglévő lista marad. */
    suspend fun refresh(ctx: Context): Boolean = mutex.withLock { fetchAndStore(ctx) }

    private suspend fun fetchAndStore(ctx: Context): Boolean = withContext(Dispatchers.IO) {
        for (base in servers) {
            try {
                val req = Request.Builder().url(base + QUERY).header("User-Agent", UA).build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string() ?: return@use
                    val list = parse(JSONArray(body))
                    if (list.isNotEmpty()) {
                        stations = list
                        File(ctx.filesDir, "stations.json").writeText(Station.listToJson(list).toString())
                        return@withContext true
                    }
                }
            } catch (_: Exception) { /* következő tükörszerver */ }
        }
        false
    }

    private fun readCache(ctx: Context): List<Station>? = runCatching {
        val f = File(ctx.filesDir, "stations.json")
        if (f.exists()) Station.listFromJson(JSONArray(f.readText())).takeIf { it.isNotEmpty() } else null
    }.getOrNull()

    private fun parse(a: JSONArray): List<Station> {
        val seen = HashSet<String>()
        val out = ArrayList<Station>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val name = o.optString("name").trim()
            val url = o.optString("url_resolved").ifBlank { o.optString("url") }.trim()
            if (name.isEmpty() || url.isEmpty()) continue
            if (o.optInt("hls", 0) == 1 && !url.endsWith(".m3u8")) continue
            if (!seen.add(name.lowercase())) continue          // azonos nevű duplikátumok kiszűrése (a népszerűbb marad)
            val tags = o.optString("tags").split(',').mapNotNull { Genres.normalize(it) }.distinct().take(8)
            out += Station(
                id = o.getString("stationuuid"),
                name = name,
                url = url,
                logo = o.optString("favicon").takeIf { it.startsWith("http") },
                tags = tags,
                bitrate = o.optInt("bitrate", 0),
            )
        }
        return out
    }
}
