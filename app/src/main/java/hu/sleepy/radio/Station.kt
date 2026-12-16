package hu.sleepy.radio

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject

/** Egy rádióadó. A JSON-forma azonos az asztali (AppImage) verzióéval, így a beállítások átvihetők. */
data class Station(
    val id: String,
    val name: String,
    val url: String,
    val logo: String?,
    val tags: List<String>,
    val bitrate: Int,
) {
    val genreLabel: String get() = tags.take(3).joinToString(" • ") { Genres.label(it) }

    fun toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setUri(url)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(name)
                .setArtist(name)
                .setSubtitle(genreLabel.ifEmpty { "Online rádió" })
                .setArtworkUri(logo?.let { Uri.parse(it) })
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .build()
        )
        .build()

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("url", url)
        .put("logo", logo ?: JSONObject.NULL)
        .put("tags", JSONArray(tags)).put("bitrate", bitrate)

    companion object {
        fun fromJson(o: JSONObject): Station = Station(
            id = o.getString("id"),
            name = o.getString("name"),
            url = o.getString("url"),
            logo = o.optString("logo").takeIf { it.isNotBlank() && it != "null" },
            tags = o.optJSONArray("tags")?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList(),
            bitrate = o.optInt("bitrate", 0),
        )

        fun listFromJson(a: JSONArray): List<Station> =
            (0 until a.length()).mapNotNull { runCatching { fromJson(a.getJSONObject(it)) }.getOrNull() }

        fun listToJson(l: List<Station>): JSONArray = JSONArray().also { a -> l.forEach { a.put(it.toJson()) } }
    }
}
