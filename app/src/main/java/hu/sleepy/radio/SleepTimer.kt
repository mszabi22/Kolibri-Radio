package hu.sleepy.radio

import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Elalvás-időzítő. A lejátszó szolgáltatás figyeli: lejáratkor a hang lassan elhalkul, majd a lejátszás megáll. */
object SleepTimer {
    private val handler = Handler(Looper.getMainLooper())
    private val _endsAt = MutableStateFlow<Long?>(null)

    /** A lejárat időpontja (ms), vagy null, ha nincs aktív időzítő. */
    val endsAt: StateFlow<Long?> = _endsAt.asStateFlow()

    var onFire: (() -> Unit)? = null

    private val fire = Runnable {
        _endsAt.value = null
        onFire?.invoke()
    }

    fun start(minutes: Int) {
        cancel()
        val ms = minutes * 60_000L
        _endsAt.value = System.currentTimeMillis() + ms
        handler.postDelayed(fire, ms)
    }

    fun cancel() {
        handler.removeCallbacks(fire)
        _endsAt.value = null
    }
}
