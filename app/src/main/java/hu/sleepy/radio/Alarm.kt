package hu.sleepy.radio

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

/**
 * Ébresztő egy kiválasztott csatornával.
 * @param days a hét napjai (1 = hétfő … 7 = vasárnap); üres = egyszeri ébresztés
 */
data class Alarm(
    val enabled: Boolean = false,
    val hour: Int = 7,
    val minute: Int = 0,
    val days: Set<Int> = emptySet(),
    val station: Station? = null,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled).put("hour", hour).put("minute", minute)
        .put("days", JSONArray(days.sorted()))
        .put("station", station?.toJson() ?: JSONObject.NULL)

    companion object {
        fun fromJson(o: JSONObject): Alarm = Alarm(
            enabled = o.optBoolean("enabled", false),
            hour = o.optInt("hour", 7),
            minute = o.optInt("minute", 0),
            days = o.optJSONArray("days")?.let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() } ?: emptySet(),
            station = o.optJSONObject("station")?.let { runCatching { Station.fromJson(it) }.getOrNull() },
        )
    }
}

object AlarmScheduler {
    const val ACTION_FIRE = "hu.sleepy.radio.ALARM_FIRE"
    private const val REQUEST = 4711

    /** A következő ébresztés időpontja (ms), vagy null, ha nincs bekapcsolt ébresztő. */
    fun nextTrigger(a: Alarm, now: Long = System.currentTimeMillis()): Long? {
        if (!a.enabled || a.station == null) return null
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        for (i in 0..7L) {
            val d = today.plusDays(i)
            if (a.days.isNotEmpty() && d.dayOfWeek.value !in a.days) continue
            val t = d.atTime(a.hour, a.minute).atZone(zone).toInstant().toEpochMilli()
            if (t > now) return t
        }
        return null
    }

    /** Android 12+ alatt a pontos ébresztéshez külön engedély kell (Android 13-tól az ébresztő-app kategória megkapja). */
    fun canSchedule(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun operation(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, REQUEST, Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_FIRE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** A mentett ébresztő alapján (újra)ütemez, vagy töröl. */
    fun update(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val op = operation(ctx)
        am.cancel(op)
        val t = nextTrigger(Store.alarm.value) ?: return
        if (!canSchedule(ctx)) return
        val show = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // setAlarmClock: pontos, Doze alatt is megszólal, és az állapotsoron megjelenik az ébresztő-ikon
        am.setAlarmClock(AlarmManager.AlarmClockInfo(t, show), op)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.init(ctx)
        if (intent.action == AlarmScheduler.ACTION_FIRE) {
            val a = Store.alarm.value
            if (a.enabled && a.station != null) {
                ContextCompat.startForegroundService(
                    ctx, Intent(ctx, PlaybackService::class.java).setAction(PlaybackService.ACTION_ALARM)
                )
            }
            if (a.days.isEmpty()) Store.setAlarm(a.copy(enabled = false))   // az egyszeri ébresztés lejárt
        }
        AlarmScheduler.update(ctx)    // következő ismétlés, illetve újraindítás / frissítés utáni visszaállítás
    }
}
