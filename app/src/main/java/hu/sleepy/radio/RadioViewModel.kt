package hu.sleepy.radio

import android.app.Application
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import org.json.JSONObject
import android.content.ComponentName
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.google.common.util.concurrent.MoreExecutors

data class SyncUi(val busy: Boolean = false, val message: String? = null)

class RadioViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext

    // ---- lista és szűrők ----
    val all = MutableStateFlow<List<Station>>(emptyList())
    val loading = MutableStateFlow(true)
    val error = MutableStateFlow<String?>(null)
    val query = MutableStateFlow("")
    val genre = MutableStateFlow<String?>(null)
    val onlyFavorites = MutableStateFlow(false)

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

    // ---- lejátszás állapota ----
    val playingId = MutableStateFlow<String?>(null)
    val isPlaying = MutableStateFlow(false)
    val buffering = MutableStateFlow(false)
    val stationName = MutableStateFlow<String?>(null)
    val nowTitle = MutableStateFlow<String?>(null)
    val hasPrevNext = MutableStateFlow(false)
    private var controller: MediaController? = null

    // ---- Google-szinkron ----
    val syncUi = MutableStateFlow(SyncUi())
    val consentRequest = MutableSharedFlow<IntentSenderRequest>(extraBufferCapacity = 1)
    private var pendingMode: SyncManager.Mode? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh(player)
    }

    init {
        connect()
        load(force = false)
        if (Store.syncEnabled.value) sync(SyncManager.Mode.IF_NEWER, interactive = false)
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
        stationName.value = item?.mediaMetadata?.title?.toString()
        val t = p.mediaMetadata.title?.toString()
        nowTitle.value = t?.takeIf { it.isNotBlank() && it != stationName.value }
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
    fun next() { controller?.seekToNextMediaItem() }
    fun previous() { controller?.seekToPreviousMediaItem() }

    // ---- szinkron ----
    fun sync(mode: SyncManager.Mode, interactive: Boolean = true) {
        viewModelScope.launch {
            if (interactive) syncUi.value = SyncUi(busy = true)
            val r = SyncManager.run(ctx, mode)
            if (r.consent != null) {
                if (interactive) {
                    pendingMode = mode
                    syncUi.value = SyncUi()
                    consentRequest.tryEmit(IntentSenderRequest.Builder(r.consent.intentSender).build())
                }
                return@launch
            }
            syncUi.value = if (interactive) SyncUi(message = r.message) else SyncUi()
        }
    }

    /** A Google engedélykérő felület eredménye. */
    fun onConsentResult(ok: Boolean) {
        val mode = pendingMode ?: return
        pendingMode = null
        if (ok) sync(mode) else syncUi.value = SyncUi(message = "Az engedélyezést megszakítottad.")
    }

    fun disconnectSync() {
        Store.setSync(false)
        syncUi.value = SyncUi(message = "Leválasztva. A felhős mentés megmarad a Google Drive-on.")
    }

    // ---- fájlos mentés / betöltés (azonos JSON-formátum az asztali verzióval) ----
    fun exportTo(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val msg = runCatching {
                ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Store.toSyncJson().toByteArray(Charsets.UTF_8)) }
                "Beállítások elmentve a fájlba."
            }.getOrElse { "Mentési hiba: ${it.message ?: it.javaClass.simpleName}" }
            syncUi.value = SyncUi(message = msg)
        }
    }

    fun importFrom(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val msg = try {
                val text = ctx.contentResolver.openInputStream(uri)!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val o = JSONObject(text)
                if (o.optString("app") != "android.Radio") "Ez nem android.Radio beállításfájl."
                else { Store.importFile(o); "Betöltve: ${Store.favorites.value.size} kedvenc." }
            } catch (e: Exception) {
                "Betöltési hiba: ${e.message ?: e.javaClass.simpleName}"
            }
            syncUi.value = SyncUi(message = msg)
        }
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controller?.release()
        super.onCleared()
    }
}
