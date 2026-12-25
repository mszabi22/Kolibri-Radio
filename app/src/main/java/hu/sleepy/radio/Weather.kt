package hu.sleepy.radio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import kotlin.coroutines.resume

data class Weather(val temp: Int, val code: Int, val place: String?)

sealed interface WeatherState {
    data object Off : WeatherState
    data object Loading : WeatherState
    data class Ok(val weather: Weather) : WeatherState
    data class Unavailable(val reason: String) : WeatherState
}

/**
 * Helyi időjárás az Open-Meteo szolgáltatásból (https://open-meteo.com, kulcs és regisztráció nélkül).
 * A hely: a megadott város, ennek hiányában a készülék (durva) helye. A koordináták két tizedesre
 * kerekítve (kb. 1 km pontosság) mennek ki a kérésben.
 */
object WeatherRepo {
    private val _state = MutableStateFlow<WeatherState>(WeatherState.Off)
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private const val UA = "Kolibri-Radio/1.1 (https://github.com/mszabi22/Kolibri-Radio)"

    private data class Place(val lat: Double, val lon: Double, val name: String?)

    fun describe(code: Int): String = when (code) {
        0 -> "derült"
        1 -> "többnyire derült"
        2 -> "részben felhős"
        3 -> "borult"
        45, 48 -> "köd"
        in 51..57 -> "szitálás"
        in 61..67 -> "eső"
        in 71..77 -> "havazás"
        in 80..82 -> "zápor"
        85, 86 -> "hózápor"
        in 95..99 -> "zivatar"
        else -> ""
    }

    fun hasLocationPermission(ctx: Context) =
        ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    suspend fun refresh(ctx: Context) {
        if (!Store.weatherEnabled.value) { _state.value = WeatherState.Off; return }
        if (_state.value !is WeatherState.Ok) _state.value = WeatherState.Loading
        val city = Store.weatherCity.value.trim()
        val place = withContext(Dispatchers.IO) { if (city.isNotEmpty()) geocode(city) else deviceLocation(ctx) }
        if (place == null) {
            _state.value = WeatherState.Unavailable(
                if (city.isNotEmpty()) "A megadott várost nem találom." else "A hely nem érhető el. Adj meg egy várost, vagy engedélyezd a helymeghatározást."
            )
            return
        }
        val w = withContext(Dispatchers.IO) { runCatching { forecast(place) }.getOrNull() }
        when {
            w != null -> _state.value = WeatherState.Ok(w)
            _state.value !is WeatherState.Ok -> _state.value = WeatherState.Unavailable("Az időjárás most nem érhető el.")
            // ha volt korábbi adat, az marad látható
        }
    }

    private fun get(url: String): JSONObject? =
        StationRepository.http.newCall(Request.Builder().url(url).header("User-Agent", UA).build()).execute().use { r ->
            if (r.isSuccessful) JSONObject(r.body!!.string()) else null
        }

    private fun geocode(city: String): Place? = runCatching {
        val url = "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
            .addQueryParameter("name", city).addQueryParameter("count", "1")
            .addQueryParameter("language", "hu").addQueryParameter("format", "json").build().toString()
        val r = get(url)?.optJSONArray("results")?.optJSONObject(0) ?: return null
        Place(r.getDouble("latitude"), r.getDouble("longitude"), r.optString("name").ifBlank { city })
    }.getOrNull()

    private fun forecast(p: Place): Weather? {
        val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", "%.2f".format(Locale.US, p.lat))
            .addQueryParameter("longitude", "%.2f".format(Locale.US, p.lon))
            .addQueryParameter("current", "temperature_2m,weather_code")
            .addQueryParameter("timezone", "auto").build().toString()
        val c = get(url)?.optJSONObject("current") ?: return null
        return Weather(Math.round(c.getDouble("temperature_2m")).toInt(), c.optInt("weather_code", -1), p.name)
    }

    @SuppressLint("MissingPermission")
    private suspend fun deviceLocation(ctx: Context): Place? {
        if (!hasLocationPermission(ctx)) return null
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return null
        var loc: Location? = runCatching {
            lm.getProviders(true).mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }
        }.getOrNull()
        if (loc == null) {
            val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
                .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
            if (provider != null) {
                loc = withTimeoutOrNull(10_000) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val cs = CancellationSignal()
                        cont.invokeOnCancellation { cs.cancel() }
                        LocationManagerCompat.getCurrentLocation(lm, provider, cs, ContextCompat.getMainExecutor(ctx)) { cont.resume(it) }
                    }
                }
            }
        }
        val l = loc ?: return null
        return Place(l.latitude, l.longitude, placeName(ctx, l.latitude, l.longitude))
    }

    @Suppress("DEPRECATION")
    private fun placeName(ctx: Context, lat: Double, lon: Double): String? = runCatching {
        if (!Geocoder.isPresent()) null
        else Geocoder(ctx, Locale("hu", "HU")).getFromLocation(lat, lon, 1)?.firstOrNull()?.let { it.locality ?: it.subAdminArea }
    }.getOrNull()
}
