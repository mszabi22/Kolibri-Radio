package hu.sleepy.radio

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Helyi beállítások és kedvencek. A szinkronizált JSON-t is innen állítjuk elő / ide olvassuk vissza. */
object Store {
    private lateinit var prefs: SharedPreferences

    /** Felhasználói módosítás után hívódik (a felhő-feltöltést ez indítja). */
    var onLocalChange: (() -> Unit)? = null

    private val _favorites = MutableStateFlow<List<Station>>(emptyList())
    val favorites: StateFlow<List<Station>> = _favorites.asStateFlow()

    /** 0 = rendszer, 1 = világos, 2 = sötét */
    private val _theme = MutableStateFlow(0)
    val theme: StateFlow<Int> = _theme.asStateFlow()

    private val _resume = MutableStateFlow(false)
    val resumeOnStart: StateFlow<Boolean> = _resume.asStateFlow()

    private val _syncEnabled = MutableStateFlow(false)
    val syncEnabled: StateFlow<Boolean> = _syncEnabled.asStateFlow()

    private val _syncAccount = MutableStateFlow<String?>(null)
    val syncAccount: StateFlow<String?> = _syncAccount.asStateFlow()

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
        _syncEnabled.value = prefs.getBoolean("sync", false)
        _syncAccount.value = prefs.getString("account", null)
        lastStationId = prefs.getString("last", null)
        updatedAt = prefs.getLong("updatedAt", 0)
    }

    // ---- felhasználói módosítások ----
    fun isFavorite(id: String) = _favorites.value.any { it.id == id }

    fun toggleFavorite(s: Station) {
        _favorites.value = if (isFavorite(s.id)) _favorites.value.filterNot { it.id == s.id } else _favorites.value + s
        changed()
    }

    fun setTheme(v: Int) { _theme.value = v; changed() }
    fun setResume(v: Boolean) { _resume.value = v; changed() }

    /** Az utolsó adó mentése – nem indít külön feltöltést (a következő feltöltéssel megy). */
    fun setLastStation(id: String) {
        lastStationId = id
        prefs.edit().putString("last", id).apply()
    }

    fun setSync(enabled: Boolean, account: String? = null) {
        _syncEnabled.value = enabled
        _syncAccount.value = if (enabled) account ?: _syncAccount.value else null
        prefs.edit().putBoolean("sync", enabled).putString("account", _syncAccount.value).apply()
    }

    private fun changed() {
        updatedAt = System.currentTimeMillis()
        persist()
        onLocalChange?.invoke()
    }

    private fun persist() {
        prefs.edit()
            .putString("favorites", Station.listToJson(_favorites.value).toString())
            .putInt("theme", _theme.value)
            .putBoolean("resume", _resume.value)
            .putString("last", lastStationId)
            .putLong("updatedAt", updatedAt)
            .apply()
    }

    // ---- szinkron-JSON ----
    fun toSyncJson(): String = JSONObject()
        .put("app", "android.Radio")
        .put("version", 1)
        .put("updatedAt", updatedAt)
        .put("favorites", Station.listToJson(_favorites.value))
        .put("lastStationId", lastStationId ?: JSONObject.NULL)
        .put("theme", _theme.value)
        .put("resumeOnStart", _resume.value)
        .toString()

    /** Távoli állapot átvétele (felülír). Nem indít feltöltést. */
    fun applyRemote(o: JSONObject) {
        _favorites.value = Station.listFromJson(o.optJSONArray("favorites") ?: JSONArray())
        _theme.value = o.optInt("theme", _theme.value)            // az asztali fájlban nincs téma: a helyi marad
        _resume.value = o.optBoolean("resumeOnStart", _resume.value)
        lastStationId = o.optString("lastStationId").takeIf { it.isNotBlank() && it != "null" }
        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
        persist()
    }

    /** Első összekapcsolásnál: a kedvencek egyesítése (távoli sorrend elöl, a helyi többlet mögötte). */
    fun mergeRemote(o: JSONObject) {
        val remote = Station.listFromJson(o.optJSONArray("favorites") ?: JSONArray())
        val local = _favorites.value
        _favorites.value = remote + local.filter { l -> remote.none { it.id == l.id } }
        updatedAt = System.currentTimeMillis()
        persist()
    }

    /** Fájlból (pl. az asztali verzió exportjából) betöltött beállítások: felülírják a helyieket, és mehetnek a felhőbe is. */
    fun importFile(o: JSONObject) {
        applyRemote(o)
        updatedAt = System.currentTimeMillis()
        persist()
        onLocalChange?.invoke()
    }
}
