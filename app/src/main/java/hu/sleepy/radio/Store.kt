package hu.sleepy.radio

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Helyi beállítások és kedvencek. A fájlos mentés JSON-ját is innen állítjuk elő / ide olvassuk vissza. */
object Store {
    private lateinit var prefs: SharedPreferences

    private val _favorites = MutableStateFlow<List<Station>>(emptyList())
    val favorites: StateFlow<List<Station>> = _favorites.asStateFlow()

    /** 0 = rendszer, 1 = világos, 2 = sötét */
    private val _theme = MutableStateFlow(0)
    val theme: StateFlow<Int> = _theme.asStateFlow()

    private val _resume = MutableStateFlow(false)
    val resumeOnStart: StateFlow<Boolean> = _resume.asStateFlow()

    private val _weatherEnabled = MutableStateFlow(true)
    val weatherEnabled: StateFlow<Boolean> = _weatherEnabled.asStateFlow()

    private val _weatherCity = MutableStateFlow("")
    val weatherCity: StateFlow<String> = _weatherCity.asStateFlow()

    /** Google Drive szinkron: be van-e kapcsolva, és melyik fiókkal (helyi, nem része a mentésnek). */
    private val _syncEnabled = MutableStateFlow(false)
    val syncEnabled: StateFlow<Boolean> = _syncEnabled.asStateFlow()

    private val _syncEmail = MutableStateFlow<String?>(null)
    val syncEmail: StateFlow<String?> = _syncEmail.asStateFlow()

    /** Az ébresztő csak helyi (nem része a fájlos mentésnek). */
    private val _alarm = MutableStateFlow(Alarm())
    val alarm: StateFlow<Alarm> = _alarm.asStateFlow()

    var lastStationId: String? = null
        private set
    var updatedAt: Long = 0
        private set

    fun init(ctx: Context) {
        if (::prefs.isInitialized) return
        prefs = ctx.getSharedPreferences("radio", Context.MODE_PRIVATE)
        _favorites.value = runCatching { Station.listFromJson(JSONArray(prefs.getString("favorites", "[]"))) }.getOrDefault(emptyList())
        _theme.value = prefs.getInt("theme", 0)
        _resume.value = prefs.getBoolean("resume", false)
        _weatherEnabled.value = prefs.getBoolean("weather", true)
        _weatherCity.value = prefs.getString("weatherCity", "") ?: ""
        _syncEnabled.value = prefs.getBoolean("syncEnabled", false)
        _syncEmail.value = prefs.getString("syncEmail", null)
        _alarm.value = runCatching { Alarm.fromJson(JSONObject(prefs.getString("alarm", "{}")!!)) }.getOrDefault(Alarm())
        lastStationId = prefs.getString("last", null)
        updatedAt = prefs.getLong("updatedAt", 0)
    }

    // ---- felhasználói módosítások ----
    fun isFavorite(id: String) = _favorites.value.any { it.id == id }

    /** A kedvenc adó áthelyezése a listában (delta: -1 = feljebb, +1 = lejjebb). */
    fun moveFavorite(id: String, delta: Int) {
        val l = _favorites.value.toMutableList()
        val i = l.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j < 0 || j >= l.size) return
        java.util.Collections.swap(l, i, j)
        _favorites.value = l
        changed()
    }

    fun toggleFavorite(s: Station) {
        _favorites.value = if (isFavorite(s.id)) _favorites.value.filterNot { it.id == s.id } else _favorites.value + s
        changed()
    }

    fun setAlarm(a: Alarm) {
        _alarm.value = a
        prefs.edit().putString("alarm", a.toJson().toString()).apply()
    }

    fun setTheme(v: Int) { _theme.value = v; changed() }
    fun setResume(v: Boolean) { _resume.value = v; changed() }
    fun setWeatherEnabled(v: Boolean) { _weatherEnabled.value = v; changed() }
    fun setWeatherCity(v: String) { _weatherCity.value = v; changed() }

    /** Drive szinkron be/ki kapcsolása (helyi állapot, nem módosítja az updatedAt-ot). */
    fun setSync(enabled: Boolean, email: String?) {
        _syncEnabled.value = enabled
        _syncEmail.value = if (enabled) email else null
        prefs.edit()
            .putBoolean("syncEnabled", enabled)
            .putString("syncEmail", _syncEmail.value)
            .apply()
    }

    /** Az utolsó adó megjegyzése. */
    fun setLastStation(id: String) {
        lastStationId = id
        prefs.edit().putString("last", id).apply()
    }

    private fun changed() {
        updatedAt = System.currentTimeMillis()
        persist()
    }

    private fun persist() {
        prefs.edit()
            .putString("favorites", Station.listToJson(_favorites.value).toString())
            .putInt("theme", _theme.value)
            .putBoolean("resume", _resume.value)
            .putBoolean("weather", _weatherEnabled.value)
            .putString("weatherCity", _weatherCity.value)
            .putString("last", lastStationId)
            .putLong("updatedAt", updatedAt)
            .apply()
    }

    // ---- fájlos mentés / betöltés (JSON) ----
    fun toJson(): String = JSONObject()
        .put("app", "android.Radio")
        .put("version", 1)
        .put("updatedAt", updatedAt)
        .put("favorites", Station.listToJson(_favorites.value))
        .put("lastStationId", lastStationId ?: JSONObject.NULL)
        .put("theme", _theme.value)
        .put("resumeOnStart", _resume.value)
        .put("weatherEnabled", _weatherEnabled.value)
        .put("weatherCity", _weatherCity.value)
        .toString()

    /** A Google Drive-ra feltöltött JSON (ugyanaz a formátum, mint a fájlos mentésé). */
    fun toSyncJson(): String = toJson()

    /** Fájlból átvett állapot (felülír). */
    fun applyRemote(o: JSONObject) {
        _favorites.value = Station.listFromJson(o.optJSONArray("favorites") ?: JSONArray())
        _theme.value = o.optInt("theme", _theme.value)            // az asztali fájlban nincs téma: a helyi marad
        _resume.value = o.optBoolean("resumeOnStart", _resume.value)
        _weatherEnabled.value = o.optBoolean("weatherEnabled", _weatherEnabled.value)
        _weatherCity.value = o.optString("weatherCity", _weatherCity.value)
        lastStationId = o.optString("lastStationId").takeIf { it.isNotBlank() && it != "null" }
        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
        persist()
    }

    /**
     * Egyesítés: a kedvencek uniója (a helyiek maradnak elöl, a hiányzók a végére kerülnek),
     * a többi beállítás a frissebb oldalról jön.
     */
    fun mergeRemote(o: JSONObject) {
        val remoteFavs = Station.listFromJson(o.optJSONArray("favorites") ?: JSONArray())
        val known = _favorites.value.map { it.id }.toSet()
        _favorites.value = _favorites.value + remoteFavs.filter { it.id !in known }

        if (o.optLong("updatedAt") > updatedAt) {
            _theme.value = o.optInt("theme", _theme.value)
            _resume.value = o.optBoolean("resumeOnStart", _resume.value)
            _weatherEnabled.value = o.optBoolean("weatherEnabled", _weatherEnabled.value)
            _weatherCity.value = o.optString("weatherCity", _weatherCity.value)
            o.optString("lastStationId").takeIf { it.isNotBlank() && it != "null" }?.let { lastStationId = it }
        }
        changed()
    }

    /** Fájlból (pl. az asztali verzió exportjából) betöltött beállítások: felülírják a helyieket. */
    fun importFile(o: JSONObject) {
        applyRemote(o)
        updatedAt = System.currentTimeMillis()
        persist()
    }
}
