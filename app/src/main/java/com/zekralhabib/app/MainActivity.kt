package com.zekralhabib.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var countText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        window.decorView.setBackgroundColor(Color.BLACK)

        if (intent?.action == DhikrService.ACTION_STOP) {
            stopDhikr()
        }

        val gold = Color.rgb(220, 183, 105)
        val white = Color.WHITE
        val muted = Color.rgb(180, 180, 180)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
            setBackgroundColor(Color.BLACK)
        }

        val title = TextView(this).apply {
            text = "ذِكر الحبيب"
            textSize = 32f
            setTextColor(gold)
            gravity = Gravity.CENTER
        }
        layout.addView(title, matchWrap())

        val subtitle = TextView(this).apply {
            text = "اللهم صلِّ وسلِّم وبارك على نبينا محمد ﷺ"
            textSize = 20f
            setTextColor(white)
            gravity = Gravity.CENTER
            setPadding(0, 34, 0, 24)
        }
        layout.addView(subtitle, matchWrap())

        val interval = TextView(this).apply {
            text = "التذكير كل 40 ثانية"
            textSize = 16f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 24)
        }
        layout.addView(interval, matchWrap())

        countText = TextView(this).apply {
            textSize = 42f
            setTextColor(gold)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 30)
        }
        layout.addView(countText, matchWrap())

        val start = Button(this).apply {
            text = "▶  تشغيل الذكر"
            textSize = 18f
            setTextColor(Color.BLACK)
            setBackgroundColor(gold)
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 41)
                }
                val serviceIntent = Intent(this@MainActivity, DhikrService::class.java)
                    .setAction(DhikrService.ACTION_START)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(serviceIntent)
                else startService(serviceIntent)
            }
        }
        layout.addView(start, buttonParams())

        val stop = Button(this).apply {
            text = "إيقاف"
            textSize = 17f
            setTextColor(white)
            setBackgroundColor(Color.rgb(45, 45, 45))
            setOnClickListener { stopDhikr() }
        }
        val stopParams = buttonParams()
        stopParams.topMargin = 14
        layout.addView(stop, stopParams)

        val note = TextView(this).apply {
            text = "يمكنك إغلاق الشاشة وسيستمر التذكير أثناء تشغيل الخدمة."
            textSize = 13f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 0)
        }
        layout.addView(note, matchWrap())

        setContentView(layout)
        refreshCount()
    }

    override fun onResume() {
        super.onResume()
        if (::countText.isInitialized) refreshCount()
    }

    private fun refreshCount() {
        val count = getSharedPreferences("dhikr", MODE_PRIVATE).getInt("count", 0)
        countText.text = "عدد مرات الذكر\n$count"
    }

    private fun stopDhikr() {
        stopService(Intent(this, DhikrService::class.java))
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun buttonParams() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply {
        height = 58
    }
}
