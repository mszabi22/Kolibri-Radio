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
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.coroutines.resume

data class Weather(val temp: Int, val code: Int, val place: String?)

data class DayForecast(
    val date: LocalDate, val code: Int, val tMax: Double?, val tMin: Double?,
    val precip: Double?, val prob: Int?, val wind: Double?,
)

data class HourForecast(val time: LocalDateTime, val code: Int, val temp: Double?, val prob: Int?)

/** 7 napos blokk a 30 napos kilátásban: átlagos legmagasabb/legalacsonyabb hőmérséklet, csapadékösszeg. */
data class WeekOutlook(val from: LocalDate, val to: LocalDate, val tMax: Double?, val tMin: Double?, val precip: Double?)

/** @param longRange igaz, ha a heti kilátás az ECMWF EC46 hosszú távú adatából jön; hamis, ha a 16 napos előrejelzésből */
data class Forecast(
    val place: String?, val utcOffsetSeconds: Int,
    val days: List<DayForecast>, val hours: List<HourForecast>, val weeks: List<WeekOutlook>, val longRange: Boolean,
)

sealed interface ForecastState {
    data object Idle : ForecastState
    data object Loading : ForecastState
    data class Ok(val forecast: Forecast) : ForecastState
    data class Error(val message: String) : ForecastState
}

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

    private val _forecast = MutableStateFlow<ForecastState>(ForecastState.Idle)
    val forecast: StateFlow<ForecastState> = _forecast.asStateFlow()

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

    /** Az előrejelzés-lap adata: óránként (ma), naponta (16 nap) és heti bontásban (30 nap). */
    suspend fun loadForecast(ctx: Context) {
        _forecast.value = ForecastState.Loading
        val city = Store.weatherCity.value.trim()
        val place = withContext(Dispatchers.IO) { if (city.isNotEmpty()) geocode(city) else deviceLocation(ctx) }
        if (place == null) {
            _forecast.value = ForecastState.Error(
                if (city.isNotEmpty()) "A megadott várost nem találom." else "A hely nem érhető el. Adj meg egy várost a Beállításokban."
            )
            return
        }
        val f = withContext(Dispatchers.IO) { runCatching { buildForecast(place) }.getOrNull() }
        _forecast.value = if (f != null) ForecastState.Ok(f) else ForecastState.Error("Az előrejelzés most nem érhető el.")
    }

    private fun JSONArray?.dbl(i: Int): Double? = if (this == null || isNull(i)) null else getDouble(i)
    private fun JSONArray?.int(i: Int): Int? = if (this == null || isNull(i)) null else getInt(i)

    private fun buildForecast(p: Place): Forecast {
        val lat = "%.2f".format(Locale.US, p.lat)
        val lon = "%.2f".format(Locale.US, p.lon)
        val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", lat).addQueryParameter("longitude", lon)
            .addQueryParameter("daily", "weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max")
            .addQueryParameter("hourly", "temperature_2m,weather_code,precipitation_probability")
            .addQueryParameter("forecast_days", "16").addQueryParameter("timezone", "auto")
            .build().toString()
        val j = get(url) ?: throw IOException("előrejelzés")
        val d = j.getJSONObject("daily")
        val dt = d.getJSONArray("time")
        val days = (0 until dt.length()).map { i ->
            DayForecast(
                date = LocalDate.parse(dt.getString(i)),
                code = d.optJSONArray("weather_code").int(i) ?: -1,
                tMax = d.optJSONArray("temperature_2m_max").dbl(i),
                tMin = d.optJSONArray("temperature_2m_min").dbl(i),
                precip = d.optJSONArray("precipitation_sum").dbl(i),
                prob = d.optJSONArray("precipitation_probability_max").int(i),
                wind = d.optJSONArray("wind_speed_10m_max").dbl(i),
            )
        }
        val h = j.optJSONObject("hourly")
        val ht = h?.optJSONArray("time")
        val hours = if (h == null || ht == null) emptyList() else (0 until minOf(ht.length(), 72)).map { i ->
            HourForecast(
                time = LocalDateTime.parse(ht.getString(i)),
                code = h.optJSONArray("weather_code").int(i) ?: -1,
                temp = h.optJSONArray("temperature_2m").dbl(i),
                prob = h.optJSONArray("precipitation_probability").int(i),
            )
        }
        val seasonal = runCatching { outlook30(lat, lon) }.getOrNull()
        val weeks = seasonal ?: weekly(days.map { it.date }, days.map { it.tMax }, days.map { it.tMin }, days.map { it.precip })
        return Forecast(p.name, j.optInt("utc_offset_seconds", 0), days, hours, weeks, longRange = seasonal != null)
    }

    private fun List<Double?>.avgAt(idx: List<Int>): Double? =
        idx.mapNotNull { getOrNull(it) }.takeIf { it.isNotEmpty() }?.average()

    private fun List<Double?>.sumAt(idx: List<Int>): Double? =
        idx.mapNotNull { getOrNull(it) }.takeIf { it.isNotEmpty() }?.sum()

    private fun weekly(dates: List<LocalDate>, tMax: List<Double?>, tMin: List<Double?>, precip: List<Double?>): List<WeekOutlook> =
        dates.indices.toList().chunked(7).map { idx ->
            WeekOutlook(dates[idx.first()], dates[idx.last()], tMax.avgAt(idx), tMin.avgAt(idx), precip.sumAt(idx))
        }

    /** 30 napos kilátás az Open-Meteo szezonális API-jából (ECMWF EC46); ensemble-tagoknál a tagok átlaga. */
    private fun outlook30(lat: String, lon: String): List<WeekOutlook> {
        val b = "https://seasonal-api.open-meteo.com/v1/seasonal".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", lat).addQueryParameter("longitude", lon)
            .addQueryParameter("daily", "temperature_2m_max,temperature_2m_min,precipitation_sum")
            .addQueryParameter("forecast_days", "30").addQueryParameter("timezone", "auto")
        val plain = b.build().toString()
        val withModel = b.addQueryParameter("models", "ecmwf_ec46").build().toString()
        val j = get(withModel) ?: get(plain) ?: throw IOException("nincs hosszú távú adat")
        val d = j.getJSONObject("daily")
        val dt = d.getJSONArray("time")
        val n = dt.length()
        fun mean(name: String): List<Double?>? {
            val keys = d.keys().asSequence().filter { it == name || it.startsWith(name + "_member") }.toList()
            if (keys.isEmpty()) return null
            return (0 until n).map { i ->
                val v = keys.mapNotNull { k -> d.optJSONArray(k).dbl(i) }
                if (v.isEmpty()) null else v.average()
            }
        }
        val tMax = mean("temperature_2m_max")
        val tMin = mean("temperature_2m_min")
        val precip = mean("precipitation_sum") ?: List(n) { null }
        if (tMax == null || tMin == null || n < 20) throw IOException("nincs hosszú távú adat")
        return weekly((0 until n).map { LocalDate.parse(dt.getString(it)) }, tMax, tMin, precip)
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
