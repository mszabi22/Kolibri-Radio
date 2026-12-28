package hu.sleepy.radio

import android.app.Application
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import org.json.JSONObject
import android.content.ComponentName
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.google.common.util.concurrent.MoreExecutors

class RadioViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext

    // ---- lista és szűrők ----
    val all = MutableStateFlow<List<Station>>(emptyList())
    val loading = MutableStateFlow(true)
    val error = MutableStateFlow<String?>(null)
    val query = MutableStateFlow("")
    val genre = MutableStateFlow<String?>(null)
    val onlyFavorites = MutableStateFlow(Store.favorites.value.isNotEmpty())   // alapnézet: a kedvencek (ha van)

    val genres: StateFlow<List<String>> = all.map { list ->
        list.flatMap { it.tags }.groupingBy { it }.eachCount()
            .filter { it.value >= 2 }.entries.sortedByDescending { it.value }.take(24).map { it.key }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val visible: StateFlow<List<Station>> = combine(all, Store.favorites, query, genre, onlyFavorites) { all, favs, q, g, onlyFav ->
        val source = if (onlyFav) favs else all
        source.filter { s ->
            (g == null || g in s.tags) &&
                (q.isBlank() || s.name.contains(q.trim(), ignoreCase = true) ||
                    s.tags.any { Genres.label(it).contains(q.trim(), ignoreCase = true) })
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // ---- időjárás ----
    val weather: StateFlow<WeatherState> = WeatherRepo.state
    val forecast: StateFlow<ForecastState> = WeatherRepo.forecast
    fun loadForecast() { viewModelScope.launch { WeatherRepo.loadForecast(ctx) } }
    private val locationGranted = MutableStateFlow(WeatherRepo.hasLocationPermission(ctx))
    fun onLocationPermission(granted: Boolean) { locationGranted.value = granted }

    // ---- lejátszás állapota ----
    val playingId = MutableStateFlow<String?>(null)
    val isPlaying = MutableStateFlow(false)
    val buffering = MutableStateFlow(false)
    val stationName = MutableStateFlow<String?>(null)
    private val combinedTitle = MutableStateFlow<String?>(null)
    /** Az éppen szóló szám: elsődlegesen az adásból közvetlenül kapott cím, másodlagosan a munkamenet metaadata. */
    val nowTitle: StateFlow<String?> = combine(NowPlaying.title, combinedTitle) { icy, c -> icy ?: c }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val hasPrevNext = MutableStateFlow(false)
    private var controller: MediaController? = null

    /** Állapotüzenet a fájlos mentéshez / betöltéshez. */
    val message = MutableStateFlow<String?>(null)

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh(player)
    }

    init {
        // Az időjárás frissítése: beállítás- vagy engedélyváltozáskor azonnal, egyébként félóránként
        viewModelScope.launch {
            combine(Store.weatherEnabled, Store.weatherCity, locationGranted) { e, c, g -> Triple(e, c, g) }.collectLatest {
                while (true) {
                    WeatherRepo.refresh(ctx)
                    delay(30 * 60_000L)
                }
            }
        }
        connect()
        load(force = false)
    }

    private fun connect() {
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener({
            val c = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = c
            c.addListener(listener)
            refresh(c)
            maybeResume()
        }, MoreExecutors.directExecutor())
    }

    private fun refresh(p: Player) {
        val item = p.currentMediaItem
        playingId.value = item?.mediaId
        isPlaying.value = p.isPlaying
        buffering.value = p.playWhenReady && p.playbackState == Player.STATE_BUFFERING
        val name = item?.mediaId?.let { StationRepository.find(it)?.name } ?: item?.mediaMetadata?.title?.toString()
        stationName.value = name
        val t = p.mediaMetadata.title?.toString()
        combinedTitle.value = t?.takeIf { it.isNotBlank() && it != name }
        hasPrevNext.value = p.mediaItemCount > 1
    }

    fun load(force: Boolean) {
        viewModelScope.launch {
            loading.value = true
            error.value = null
            if (!force) {
                // azonnal mutatjuk a gyorsítótárat, közben frissítünk
                val cached = StationRepository.ensureLoaded(ctx)
                all.value = cached
            }
            val ok = StationRepository.refresh(ctx)
            all.value = StationRepository.stations
            if (!ok && all.value.isEmpty()) error.value = "Nem sikerült letölteni az adólistát. Ellenőrizd az internetkapcsolatot."
            loading.value = false
            maybeResume()
        }
    }

    private var resumed = false
    private fun maybeResume() {
        val c = controller ?: return
        if (resumed || !Store.resumeOnStart.value || all.value.isEmpty()) return
        resumed = true
        if (c.mediaItemCount == 0) {
            val last = Store.lastStationId?.let { id -> all.value.firstOrNull { it.id == id } } ?: return
            play(last, all.value)
        }
    }

    fun play(s: Station, context: List<Station>) {
        val c = controller ?: return
        val list = context.take(500).let { if (it.any { x -> x.id == s.id }) it else listOf(s) }
        c.setMediaItems(list.map { it.toMediaItem() }, list.indexOfFirst { it.id == s.id }, C.TIME_UNSET)
        c.prepare()
        c.play()
    }

    fun toggle() {
        val c = controller ?: return
        if (c.isPlaying || (c.playWhenReady && c.playbackState == Player.STATE_BUFFERING)) c.pause()
        else {
            if (c.playbackState == Player.STATE_IDLE && c.mediaItemCount > 0) c.prepare()
            c.play()
        }
    }
    /** Leállítja és kiüríti a lejátszót; a szolgáltatás magától leáll, amikor az app kilép. */
    fun stopPlayback() {
        controller?.run { stop(); clearMediaItems() }
    }

    fun next() { controller?.seekToNextMediaItem() }
    fun previous() { controller?.seekToPreviousMediaItem() }

    // ---- alkalmazás frissítése (GitHub) ----
    val update = MutableStateFlow<UpdateState>(UpdateState.Idle)

    fun checkUpdate() {
        if (update.value is UpdateState.Checking || update.value is UpdateState.Downloading) return
        viewModelScope.launch {
            update.value = UpdateState.Checking
            update.value = Updater.check(ctx)
        }
    }

    fun installUpdate(info: ReleaseInfo) {
        if (!Updater.canInstall(ctx)) {
            Updater.openInstallPermissionSettings(ctx)
            update.value = UpdateState.Error("Engedélyezd az ismeretlen forrásból való telepítést ennek az appnak, aztán nyomd meg újra a gombot.")
            return
        }
        viewModelScope.launch {
            update.value = UpdateState.Downloading(0)
            update.value = try {
                val apk = Updater.download(ctx, info) { update.value = UpdateState.Downloading(it) }
                if (Updater.signaturesMatch(ctx, apk) == false) {
                    UpdateState.NeedsCleanInstall(info, apk)          // más kulcs: csak tiszta telepítéssel megy
                } else {
                    Updater.install(ctx, apk)
                    UpdateState.Installing
                }
            } catch (e: Exception) {
                UpdateState.Error(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    /** Tiszta telepítés: APK és beállítások mentése a Letöltések mappába, majd a régi verzió eltávolítása. */
    val storageRequest = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var pendingClean: UpdateState.NeedsCleanInstall? = null

    fun cleanInstall(state: UpdateState.NeedsCleanInstall) {
        if (android.os.Build.VERSION.SDK_INT < 29 &&
            ctx.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            pendingClean = state
            storageRequest.tryEmit(Unit)
            return
        }
        viewModelScope.launch {
            update.value = try {
                withContext(Dispatchers.IO) {
                    Updater.saveToDownloads(ctx, state.info.apkName, "application/vnd.android.package-archive") { out ->
                        state.apk.inputStream().use { it.copyTo(out) }
                    }
                    Updater.saveToDownloads(ctx, "Kolibri-Radio-beallitasok.json", "application/json") { out ->
                        out.write(Store.toJson().toByteArray(Charsets.UTF_8))
                    }
                }
                Updater.uninstallSelf(ctx)
                UpdateState.Installing
            } catch (e: Exception) {
                UpdateState.Error("Nem sikerült elmenteni a fájlokat: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun onStoragePermission(granted: Boolean) {
        val p = pendingClean ?: return
        pendingClean = null
        if (granted) cleanInstall(p) else update.value = UpdateState.Error("A Letöltések mappába íráshoz engedély kell.")
    }

    // ---- elalvás-időzítő, ébresztő ----
    fun startSleep(minutes: Int) = SleepTimer.start(minutes)
    fun cancelSleep() = SleepTimer.cancel()
    fun saveAlarm(a: Alarm) {
        Store.setAlarm(a)
        AlarmScheduler.update(ctx)
    }

    // ---- fájlos mentés / betöltés (azonos JSON-formátum az asztali verzióval) ----
    fun exportTo(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val msg = runCatching {
                ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Store.toJson().toByteArray(Charsets.UTF_8)) }
                "Beállítások elmentve a fájlba."
            }.getOrElse { "Mentési hiba: ${it.message ?: it.javaClass.simpleName}" }
            message.value = msg
        }
    }

    fun importFrom(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val msg = try {
                val text = ctx.contentResolver.openInputStream(uri)!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val o = JSONObject(text)
                if (o.optString("app") != "android.Radio") "Ez nem Kolibri Rádió beállításfájl."
                else { Store.importFile(o); "Betöltve: ${Store.favorites.value.size} kedvenc." }
            } catch (e: Exception) {
                "Betöltési hiba: ${e.message ?: e.javaClass.simpleName}"
            }
            message.value = msg
        }
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controller?.release()
        super.onCleared()
    }
}
