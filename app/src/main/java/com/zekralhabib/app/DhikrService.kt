package com.zekralhabib.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager

class DhikrService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var running = false
    private var intervalMs = DEFAULT_SECONDS * 1000L
    private var soundIndex = 0

    companion object {
        // لإضافة صوت جديد: حط الملف في res/raw وضيف سطر هنا
        val VOICES = listOf(
            "مشاري" to R.raw.dhikr_audio,
            "صلِّ على محمد" to R.raw.dhikr_audio2
        )
        const val VOICE_ALL = -1  // كل الأصوات بالتناوب

        const val ACTION_START = "com.zekralhabib.app.START"
        const val ACTION_STOP = "com.zekralhabib.app.STOP"
        const val EXTRA_SECONDS = "seconds"
        const val MIN_SECONDS = 8      // الصوت مدته حوالي 7 ثواني
        const val MAX_SECONDS = 3600
        const val DEFAULT_SECONDS = 40
        private const val CHANNEL_ID = "dhikr_channel"
        private const val NOTIFICATION_ID = 40
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val power = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ZekrAlHabib:DhikrWakeLock")
        wakeLock?.setReferenceCounted(false)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopDhikr()
            ACTION_START, null -> {
                val prefs = getSharedPreferences("dhikr", MODE_PRIVATE)
                val sec = (intent?.getIntExtra(EXTRA_SECONDS, -1)?.takeIf { it > 0 }
                    ?: prefs.getInt("seconds", DEFAULT_SECONDS))
                    .coerceIn(MIN_SECONDS, MAX_SECONDS)
                intervalMs = sec * 1000L
                prefs.edit().putInt("seconds", sec).putBoolean("running", true).apply()
                startForeground(NOTIFICATION_ID, buildNotification(sec))
                handler.removeCallbacks(tick)
                if (!running) {
                    running = true
                    try { wakeLock?.acquire(6 * 60 * 60 * 1000L) } catch (_: Exception) { }
                }
                playAndSchedule()
            }
        }
        return START_STICKY
    }

    private fun playAndSchedule() {
        if (!running) return
        playSound()
        val prefs = getSharedPreferences("dhikr", MODE_PRIVATE)
        prefs.edit().putInt("count", prefs.getInt("count", 0) + 1).apply()
        handler.removeCallbacks(tick)
        val soundMs = (player?.duration ?: 0).toLong()
        handler.postDelayed(tick, maxOf(intervalMs, soundMs + 1000L))
    }

    private fun playSound() {
        try {
            player?.release()
            val prefs = getSharedPreferences("dhikr", MODE_PRIVATE)
            // مستوى صوت الذكر المحفوظ من السلايدر (مستقل عن صوت الموبايل)
            val vol = prefs.getFloat("app_volume", 1f).coerceIn(0f, 1f)
            val choice = prefs.getInt("voice", 0)
            val resId = VOICES.getOrNull(choice)?.second
                ?: VOICES[soundIndex++ % VOICES.size].second
            player = MediaPlayer.create(this, resId)?.apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setVolume(vol, vol)
                setOnCompletionListener { mp ->
                    mp.release()
                    if (player === mp) player = null
                }
                start()
            }
        } catch (_: Exception) { }
    }

    private val tick = Runnable { playAndSchedule() }

    private fun stopDhikr() {
        getSharedPreferences("dhikr", MODE_PRIVATE).edit().putBoolean("running", false).apply()
        running = false
        handler.removeCallbacks(tick)
        try { player?.release() } catch (_: Exception) { }
        player = null
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) { }
        stopForeground(true)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "تذكير ذكر الحبيب", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "إشعار استمرار الصلاة على النبي" }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(seconds: Int): Notification {
        val stopIntent = Intent(this, DhikrService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this, 2, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("ذِكر الحبيب")
            .setContentText("التذكير بالصلاة على النبي يعمل كل $seconds ثانية")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "إيقاف", stopPending)
            .build()
    }

    override fun onDestroy() {
        getSharedPreferences("dhikr", MODE_PRIVATE).edit().putBoolean("running", false).apply()
        running = false
        handler.removeCallbacks(tick)
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) { }
        try { player?.release() } catch (_: Exception) { }
        player = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
