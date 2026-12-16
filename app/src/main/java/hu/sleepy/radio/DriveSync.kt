package hu.sleepy.radio

import android.app.PendingIntent
import android.content.Context
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

/**
 * Beállítások mentése a felhasználó Google Drive-jának rejtett "appDataFolder" mappájába.
 * Más alkalmazás és a felhasználó sem látja a Drive felületén, csak ez az app éri el.
 */
object DriveSync {
    private const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val FILE = "android-radio-settings.json"
    private val JSON = "application/json; charset=utf-8".toMediaType()

    sealed interface Auth {
        data class Ok(val token: String, val email: String?) : Auth
        data class Consent(val intent: PendingIntent) : Auth
        data class Fail(val error: Exception) : Auth
    }

    suspend fun authorize(ctx: Context): Auth = try {
        val req = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()
        val r = Identity.getAuthorizationClient(ctx).authorize(req).await()
        if (r.hasResolution()) Auth.Consent(r.pendingIntent!!)
        else Auth.Ok(r.accessToken!!, r.toGoogleSignInAccount()?.email)
    } catch (e: Exception) {
        Auth.Fail(e)
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun Request.Builder.auth(token: String) = header("Authorization", "Bearer $token")

    fun findFile(token: String): String? {
        val url = "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder" +
            "&q=${enc("name='$FILE'")}&fields=${enc("files(id)")}"
        StationRepository.http.newCall(Request.Builder().url(url).auth(token).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Drive lista: HTTP ${r.code}")
            val files = JSONObject(r.body!!.string()).optJSONArray("files")
            return if (files != null && files.length() > 0) files.getJSONObject(0).getString("id") else null
        }
    }

    fun download(token: String, id: String): String {
        val url = "https://www.googleapis.com/drive/v3/files/$id?alt=media"
        StationRepository.http.newCall(Request.Builder().url(url).auth(token).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Drive letöltés: HTTP ${r.code}")
            return r.body!!.string()
        }
    }

    fun upload(token: String, existingId: String?, json: String) {
        val request = if (existingId == null) {
            val meta = JSONObject().put("name", FILE).put("parents", org.json.JSONArray().put("appDataFolder")).toString()
            val body = MultipartBody.Builder().setType("multipart/related".toMediaType())
                .addPart(MultipartBody.Part.create(meta.toRequestBody(JSON)))
                .addPart(MultipartBody.Part.create(json.toRequestBody(JSON)))
                .build()
            Request.Builder().url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
                .auth(token).post(body).build()
        } else {
            Request.Builder().url("https://www.googleapis.com/upload/drive/v3/files/$existingId?uploadType=media")
                .auth(token).patch(json.toRequestBody(JSON)).build()
        }
        StationRepository.http.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Drive feltöltés: HTTP ${r.code}")
        }
    }
}

object SyncManager {
    enum class Mode { CONNECT, RESTORE, IF_NEWER, PUSH }

    data class Result(val ok: Boolean, val message: String, val consent: PendingIntent? = null)

    suspend fun run(ctx: Context, mode: Mode): Result = withContext(Dispatchers.IO) {
        when (val a = DriveSync.authorize(ctx)) {
            is DriveSync.Auth.Consent -> Result(false, "", a.intent)
            is DriveSync.Auth.Fail -> Result(false, "A Google-engedélyezés nem sikerült: ${a.error.message ?: "ismeretlen hiba"}")
            is DriveSync.Auth.Ok -> try {
                val id = DriveSync.findFile(a.token)
                val remote = id?.let { JSONObject(DriveSync.download(a.token, it)) }
                when (mode) {
                    Mode.CONNECT -> {
                        Store.setSync(true, a.email)
                        when {
                            remote == null -> { DriveSync.upload(a.token, null, Store.toSyncJson()); Result(true, "Összekapcsolva. A beállításaid felkerültek a Google Drive-ra.") }
                            Store.favorites.value.isEmpty() -> { Store.applyRemote(remote); Result(true, "Összekapcsolva. A mentett beállításaid visszaálltak.") }
                            else -> { Store.mergeRemote(remote); DriveSync.upload(a.token, id, Store.toSyncJson()); Result(true, "Összekapcsolva. A kedvenceid egyesítve lettek a felhős mentéssel.") }
                        }
                    }
                    Mode.RESTORE ->
                        if (remote == null) Result(false, "Még nincs mentés a Google Drive-on ehhez a fiókhoz.")
                        else { Store.applyRemote(remote); Result(true, "Visszaállítva a felhős mentésből.") }
                    Mode.IF_NEWER -> when {
                        remote == null -> { DriveSync.upload(a.token, null, Store.toSyncJson()); Result(true, "Feltöltve.") }
                        remote.optLong("updatedAt") > Store.updatedAt -> { Store.applyRemote(remote); Result(true, "Frissítve egy másik eszköz beállításaival.") }
                        Store.updatedAt > remote.optLong("updatedAt") -> { DriveSync.upload(a.token, id, Store.toSyncJson()); Result(true, "Feltöltve.") }
                        else -> Result(true, "Minden naprakész.")
                    }
                    Mode.PUSH -> { DriveSync.upload(a.token, id, Store.toSyncJson()); Result(true, "Mentve a Google Drive-ra.") }
                }
            } catch (e: Exception) {
                Result(false, "Szinkronizálási hiba: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }
}
