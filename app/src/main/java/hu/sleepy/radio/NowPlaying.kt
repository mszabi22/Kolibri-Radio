package hu.sleepy.radio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Az éppen szóló szám címe (ICY-metaadat az adásból, pl. „Előadó – Cím").
 * A lejátszó szolgáltatás közvetlenül ide írja, így a felület nem függ a munkamenet-metaadat továbbításától.
 */
object NowPlaying {
    private val _title = MutableStateFlow<String?>(null)
    val title: StateFlow<String?> = _title.asStateFlow()

    fun set(t: String?) {
        _title.value = t?.trim()?.takeIf { it.isNotEmpty() }
    }
}
