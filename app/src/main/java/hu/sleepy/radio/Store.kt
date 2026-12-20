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
        _alarm.value = runCatching { Alarm.fromJson(JSONObject(prefs.getString("alarm", "{}")!!)) }.getOrDefault(Alarm())
        lastStationId = prefs.getString("last", null)
        updatedAt = prefs.getLong("updatedAt", 0)
    }

    // ---- felhasználói módosítások ----
    fun isFavorite(id: String) = _favorites.value.any { it.id == id }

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

    /** Fájlból (pl. az asztali verzió exportjából) betöltött beállítások: felülírják a helyieket. */
    fun importFile(o: JSONObject) {
        applyRemote(o)
        updatedAt = System.currentTimeMillis()
        persist()
    }
}
