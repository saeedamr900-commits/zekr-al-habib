package com.zekralhabib.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object Scheduler {
    const val ACTION_WINDOW_START = "com.zekralhabib.app.WINDOW_START"
    const val ACTION_WINDOW_STOP = "com.zekralhabib.app.WINDOW_STOP"

    private fun prefs(c: Context) = c.getSharedPreferences("dhikr", Context.MODE_PRIVATE)

    fun enabled(c: Context) = prefs(c).getBoolean("sched_on", false)
    fun startMin(c: Context) = prefs(c).getInt("sched_start", 8 * 60)
    fun endMin(c: Context) = prefs(c).getInt("sched_end", 22 * 60)

    /** هل الوقت الحالي داخل نافذة التشغيل؟ (تدعم المرور بمنتصف الليل) */
    fun isInside(c: Context): Boolean {
        val now = Calendar.getInstance()
        val m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val s = startMin(c)
        val e = endMin(c)
        return if (s < e) m in s until e else (m >= s || m < e)
    }

    private fun nextTime(min: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, min / 60)
            set(Calendar.MINUTE, min % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= System.currentTimeMillis() + 1000) cal.add(Calendar.DAY_OF_MONTH, 1)
        return cal.timeInMillis
    }

    private fun pending(c: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            c, code,
            Intent(c, ScheduleReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun alarmManager(c: Context) = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun setAlarm(c: Context, at: Long, pi: PendingIntent) {
        val am = alarmManager(c)
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (_: Exception) {
            am.set(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancel(c: Context) {
        val am = alarmManager(c)
        am.cancel(pending(c, ACTION_WINDOW_START, 101))
        am.cancel(pending(c, ACTION_WINDOW_STOP, 102))
    }

    /** يجدول التشغيل والإيقاف القادمين، أو يلغيهما لو الجدول متوقف */
    fun scheduleAll(c: Context) {
        cancel(c)
        if (!enabled(c)) return
        setAlarm(c, nextTime(startMin(c)), pending(c, ACTION_WINDOW_START, 101))
        setAlarm(c, nextTime(endMin(c)), pending(c, ACTION_WINDOW_STOP, 102))
    }

    fun startService(c: Context) {
        val sec = prefs(c).getInt("seconds", DhikrService.DEFAULT_SECONDS)
        val i = Intent(c, DhikrService::class.java)
            .setAction(DhikrService.ACTION_START)
            .putExtra(DhikrService.EXTRA_SECONDS, sec)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(i) else c.startService(i)
        } catch (_: Exception) { }
    }

    fun stopService(c: Context) {
        prefs(c).edit().putBoolean("running", false).apply()
        c.stopService(Intent(c, DhikrService::class.java))
    }
}

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Scheduler.ACTION_WINDOW_START -> if (Scheduler.enabled(context)) Scheduler.startService(context)
            Scheduler.ACTION_WINDOW_STOP -> if (Scheduler.enabled(context)) Scheduler.stopService(context)
        }
        Scheduler.scheduleAll(context)
    }
}

/** بعد إعادة تشغيل الموبايل أو تحديث التطبيق: يعيد جدولة المواعيد فقط */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Scheduler.scheduleAll(context)
    }
}
