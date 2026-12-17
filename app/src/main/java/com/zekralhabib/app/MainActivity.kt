package com.zekralhabib.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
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

        // اللوجو: حط صورتك باسم logo.png (أو logo.jpg) في app/src/main/res/drawable
        val logoId = resources.getIdentifier("logo", "drawable", packageName)
        if (logoId != 0) {
            val logo = ImageView(this).apply {
                setImageResource(logoId)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            layout.addView(logo, LinearLayout.LayoutParams(dp(130), dp(130)).apply { bottomMargin = dp(16) })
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
            text = "صلِّ على النبي كل كام ثانية؟"
            textSize = 16f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 8)
        }
        layout.addView(interval, matchWrap())

        val prefs = getSharedPreferences("dhikr", MODE_PRIVATE)
        val secondsInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(prefs.getInt("seconds", DhikrService.DEFAULT_SECONDS).toString())
            textSize = 24f
            setTextColor(gold)
            setHintTextColor(muted)
            gravity = Gravity.CENTER
            setSelectAllOnFocus(true)
        }
        layout.addView(secondsInput, LinearLayout.LayoutParams(dp(140), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })

        val limits = TextView(this).apply {
            text = "من ${DhikrService.MIN_SECONDS} إلى ${DhikrService.MAX_SECONDS} ثانية"
            textSize = 12f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 16)
        }
        layout.addView(limits, matchWrap())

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
                val sec = (secondsInput.text.toString().toIntOrNull() ?: DhikrService.DEFAULT_SECONDS)
                    .coerceIn(DhikrService.MIN_SECONDS, DhikrService.MAX_SECONDS)
                secondsInput.setText(sec.toString())
                prefs.edit().putInt("seconds", sec).apply()
                val serviceIntent = Intent(this@MainActivity, DhikrService::class.java)
                    .setAction(DhikrService.ACTION_START)
                    .putExtra(DhikrService.EXTRA_SECONDS, sec)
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

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun buttonParams() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply {
        height = 58
    }
}
