package com.zekralhabib.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import java.util.Locale

class DhikrService : Service(), TextToSpeech.OnInitListener {
    private val handler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var running = false

    companion object {
        const val ACTION_START = "com.zekralhabib.app.START"
        const val ACTION_STOP = "com.zekralhabib.app.STOP"
        private const val CHANNEL_ID = "dhikr_channel"
        private const val NOTIFICATION_ID = 40
        private const val PHRASE = "اللهم صلِّ وسلِّم وبارك على نبينا محمد"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        tts = TextToSpeech(this, this)
        val power = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ZekrAlHabib:DhikrWakeLock")
        wakeLock?.setReferenceCounted(false)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopDhikr()
            ACTION_START, null -> {
                startForeground(NOTIFICATION_ID, buildNotification())
                if (!running) {
                    running = true
                    try {
                        wakeLock?.acquire(6 * 60 * 60 * 1000L)
                    } catch (_: Exception) { }
                    speakAndSchedule()
                }
            }
        }
        return START_STICKY
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("ar"))
            ready = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
            tts?.setSpeechRate(0.88f)
            if (ready && running) speakAndSchedule()
        }
    }

    private fun speakAndSchedule() {
        if (!running) return
        if (ready) {
            tts?.speak(PHRASE, TextToSpeech.QUEUE_FLUSH, null, "dhikr_${System.currentTimeMillis()}")
            val prefs = getSharedPreferences("dhikr", MODE_PRIVATE)
            val count = prefs.getInt("count", 0) + 1
            prefs.edit().putInt("count", count).apply()
        }
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 40_000L)
    }

    private val tick = Runnable { speakAndSchedule() }

    private fun stopDhikr() {
        running = false
        handler.removeCallbacks(tick)
        try { tts?.stop() } catch (_: Exception) { }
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

    private fun buildNotification(): Notification {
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
            .setContentText("التذكير بالصلاة على النبي يعمل كل 40 ثانية")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "إيقاف", stopPending)
            .build()
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) { }
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
