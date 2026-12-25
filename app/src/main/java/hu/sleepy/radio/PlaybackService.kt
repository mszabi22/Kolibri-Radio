package hu.sleepy.radio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.pm.ServiceInfo
import android.os.Build
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch

/**
 * Háttérben futó lejátszó + médiakönyvtár.
 *  - a Media3 automatikusan kezeli az előtér-szolgáltatást és a lezárási képernyő / értesítési sáv vezérlőit,
 *  - az ICY-metaadatból (előadó – cím) kapott aktuális szám az értesítésben és az autó kijelzőjén is megjelenik,
 *  - a MediaLibraryService teszi böngészhetővé az adókat az Android Auto számára.
 */
class PlaybackService : MediaLibraryService() {

    private var session: MediaLibrarySession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var retries = 0

    override fun onCreate() {
        super.onCreate()
        Store.init(this)

        val dataSource = OkHttpDataSource.Factory(StationRepository.http)
            .setUserAgent("Kolibri-Radio/1.0")
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(dataSource))
            .setAudioAttributes(
                AudioAttributes.Builder().setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).setUsage(C.USAGE_MEDIA).build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)      // fejhallgató kihúzásakor megáll
            .setWakeMode(C.WAKE_MODE_NETWORK)       // képernyő-kikapcsolt állapotban is fut
            .build()

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                NowPlaying.set(null)                       // új adónál a régi szám címe nem maradhat ott
                mediaItem?.mediaId?.let { Store.setLastStation(it) }
            }

            // Az adásba ágyazott „éppen szól" cím (ICY): ide közvetlenül is eljut, a felület ezt mutatja
            override fun onMetadata(metadata: Metadata) {
                for (i in 0 until metadata.length()) {
                    val e = metadata[i]
                    if (e is IcyInfo) NowPlaying.set(e.title)
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_IDLE) NowPlaying.set(null)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) retries = 0
            }

            // Szüneteltetett élő adás elavul: 20 mp után eldobjuk a kapcsolatot, folytatáskor újra élőben indul.
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                handler.removeCallbacks(stopIdle)
                if (!playWhenReady) {
                    handler.postDelayed(stopIdle, 20_000)
                    cancelRamp()
                    player.volume = 1f
                }
            }

            // Hálózati hiba: háromszor újrapróbáljuk
            override fun onPlayerError(error: PlaybackException) {
                if (retries++ < 3) handler.postDelayed({ player.prepare() }, 3000L * retries)
            }
        })
        this.player = player
        SleepTimer.onFire = { fadeOutAndPause() }

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // A munkamenet (értesítés, lezárási képernyő, Android Auto) ezen a burkolón át látja a lejátszót,
        // így az éppen szóló dal címe biztosan bekerül a metaadatba, és az értesítés frissül.
        titlePlayer = TitlePlayer(player)
        scope.launch { NowPlaying.title.collect { titlePlayer.titleChanged() } }
        session = MediaLibrarySession.Builder(this, titlePlayer, LibraryCallback())
            .setSessionActivity(openApp)
            .build()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().also { it.setSmallIcon(R.drawable.ic_notification) }
        )
    }

    private lateinit var player: ExoPlayer
    private lateinit var titlePlayer: TitlePlayer

    /** A lejátszó metaadatának címe a közvetlenül kapott (ICY) dalcím, ha van; az előadó mező az adó neve marad. */
    private inner class TitlePlayer(wrapped: Player) : ForwardingPlayer(wrapped) {
        private val listeners = java.util.concurrent.CopyOnWriteArrayList<Player.Listener>()

        override fun addListener(listener: Player.Listener) {
            listeners.add(listener)
            super.addListener(listener)
        }

        override fun removeListener(listener: Player.Listener) {
            listeners.remove(listener)
            super.removeListener(listener)
        }

        override fun getMediaMetadata(): MediaMetadata {
            val base = super.getMediaMetadata()
            val title = NowPlaying.title.value ?: return base
            return base.buildUpon().setTitle(title).build()
        }

        /** Dalcím-váltáskor jelzünk a munkamenetnek (és rajta át az értesítésnek). */
        fun titleChanged() {
            val md = getMediaMetadata()
            listeners.forEach { it.onMediaMetadataChanged(md) }
        }
    }
    private val stopIdle = Runnable { if (!player.playWhenReady) player.stop() }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        SleepTimer.onFire = null
        SleepTimer.cancel()
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }

    // ---------------------------------------------------------------- elalvás-időzítő és ébresztő

    private var ramp: Runnable? = null

    private fun cancelRamp() {
        ramp?.let { handler.removeCallbacks(it) }
        ramp = null
    }

    /** Hangerő fokozatos emelése 0-ról 1-re (ébresztés). */
    private fun rampVolume(seconds: Int) {
        cancelRamp()
        var t = 0
        val r = object : Runnable {
            override fun run() {
                t++
                player.volume = (t / seconds.toFloat()).coerceAtMost(1f)
                if (t < seconds) handler.postDelayed(this, 1000) else ramp = null
            }
        }
        ramp = r
        handler.postDelayed(r, 1000)
    }

    /** Elalvás-időzítő lejártakor: 3 másodperc alatt elhalkul, aztán megáll. */
    private fun fadeOutAndPause() {
        if (!player.isPlaying && !player.playWhenReady) return
        cancelRamp()
        var i = 0
        val steps = 20
        handler.post(object : Runnable {
            override fun run() {
                i++
                player.volume = (1f - i / steps.toFloat()).coerceAtLeast(0f)
                if (i < steps) handler.postDelayed(this, 150) else {
                    player.pause()
                    player.volume = 1f
                }
            }
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_ALARM) startAlarmPlayback()
        return super.onStartCommand(intent, flags, startId)
    }

    private fun startAlarmPlayback() {
        val station = Store.alarm.value.station
        if (station == null) { stopSelf(); return }

        // A háttérből indított előtér-szolgáltatásnak azonnal kell egy értesítés; a Media3 sajátja utána átveszi.
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(ALARM_CHANNEL, "Ébresztő", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, ALARM_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Ébresztő")
            .setContentText(station.name)
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(ALARM_NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(ALARM_NOTIF_ID, n)

        retries = 0
        player.volume = 0f
        player.setMediaItems(listOf(station.toMediaItem()), 0, C.TIME_UNSET)
        player.prepare()
        player.play()
        rampVolume(60)
        handler.postDelayed({ nm.cancel(ALARM_NOTIF_ID) }, 10_000)
    }

    // ---------------------------------------------------------------- böngészhető könyvtár (Android Auto)

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        private fun folder(id: String, title: String) = MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS).build()
            ).build()

        override fun onGetLibraryRoot(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> =
            com.google.common.util.concurrent.Futures.immediateFuture(
                LibraryResult.ofItem(folder(ROOT, "Kolibri Rádió"), params)
            )

        override fun onGetChildren(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo,
            parentId: String, page: Int, pageSize: Int, params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
            val all = StationRepository.ensureLoaded(applicationContext)
            val items: List<MediaItem> = when {
                parentId == ROOT -> listOf(
                    folder(FAVORITES, "Kedvencek"),
                    folder(GENRES, "Műfajok"),
                    folder(ALL, "Összes rádió"),
                )
                parentId == FAVORITES -> Store.favorites.value.map { it.toMediaItem() }
                parentId == ALL -> all.map { it.toMediaItem() }
                parentId == GENRES -> all.flatMap { it.tags }.groupingBy { it }.eachCount()
                    .filter { it.value >= 2 }.entries.sortedByDescending { it.value }.take(30)
                    .map { folder(GENRE_PREFIX + it.key, Genres.label(it.key)) }
                parentId.startsWith(GENRE_PREFIX) -> {
                    val tag = parentId.removePrefix(GENRE_PREFIX)
                    all.filter { tag in it.tags }.map { it.toMediaItem() }
                }
                else -> emptyList()
            }
            val from = (page * pageSize).coerceAtMost(items.size)
            val to = (from + pageSize).coerceAtMost(items.size)
            LibraryResult.ofItemList(ImmutableList.copyOf(items.subList(from, to)), params)
        }

        override fun onGetItem(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
            StationRepository.ensureLoaded(applicationContext)
            StationRepository.find(mediaId)?.let { LibraryResult.ofItem(it.toMediaItem(), null) }
                ?: LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
        }

        // Keresés az autóban (hangalapú is: "Játszd a Retro Rádiót")
        override fun onSearch(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> = scope.future {
            val n = StationRepository.ensureLoaded(applicationContext).count { it.matches(query) }
            session.notifySearchResultChanged(browser, query, n, params)
            LibraryResult.ofVoid()
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo,
            query: String, page: Int, pageSize: Int, params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
            val hits = StationRepository.ensureLoaded(applicationContext).filter { it.matches(query) }
            val from = (page * pageSize).coerceAtMost(hits.size)
            val to = (from + pageSize).coerceAtMost(hits.size)
            LibraryResult.ofItemList(ImmutableList.copyOf(hits.subList(from, to).map { it.toMediaItem() }), params)
        }

        /**
         * Az autó / külső vezérlő csak azonosítót küld. Itt oldjuk fel URL-lé, és egyetlen adó
         * kiválasztásakor a környező listát (kedvencek vagy összes) betesszük sorba, így működik a léptetés is.
         */
        override fun onSetMediaItems(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>, startIndex: Int, startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            val all = StationRepository.ensureLoaded(applicationContext)
            val resolved = mediaItems.map { item ->
                if (item.localConfiguration != null) item
                else StationRepository.find(item.mediaId)?.toMediaItem() ?: item
            }
            if (resolved.size == 1 && startIndex <= 0) {
                val id = resolved[0].mediaId
                val favs = Store.favorites.value
                val context = (if (favs.any { it.id == id }) favs else all).take(500)
                val idx = context.indexOfFirst { it.id == id }
                if (idx >= 0) {
                    return@future MediaSession.MediaItemsWithStartPosition(
                        context.map { it.toMediaItem() }, idx, C.TIME_UNSET
                    )
                }
            }
            MediaSession.MediaItemsWithStartPosition(resolved, startIndex, startPositionMs)
        }

        private fun Station.matches(q: String) =
            name.contains(q, ignoreCase = true) || tags.any { Genres.label(it).contains(q, ignoreCase = true) }
    }

    companion object {
        private const val ROOT = "root"
        private const val FAVORITES = "favorites"
        private const val GENRES = "genres"
        private const val ALL = "all"
        private const val GENRE_PREFIX = "genre:"
        const val ACTION_ALARM = "hu.sleepy.radio.PLAY_ALARM"
        private const val ALARM_CHANNEL = "alarm"
        private const val ALARM_NOTIF_ID = 4712
    }
}
