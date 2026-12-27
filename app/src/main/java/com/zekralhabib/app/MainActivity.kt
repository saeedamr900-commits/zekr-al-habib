package com.zekralhabib.app

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Toast
import android.widget.TextView

class MainActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var countText: TextView
    private lateinit var statusText: TextView
    private lateinit var mainBtn: Button
    private lateinit var secondsInput: EditText
    private var shownRunning: Boolean? = null
    private lateinit var schedToggle: TextView
    private lateinit var startChip: TextView
    private lateinit var endChip: TextView
    private lateinit var schedInfo: TextView
    private lateinit var volSeek: SeekBar
    private lateinit var volText: TextView

    private val gold = Color.rgb(220, 183, 105)
    private val cream = Color.rgb(245, 238, 220)
    private val muted = Color.rgb(150, 164, 192)
    private val green = Color.rgb(96, 214, 142)
    private val navyDark = Color.rgb(8, 16, 34)

    private val ticker = object : Runnable {
        override fun run() {
            refresh()
            ui.postDelayed(this, 1000)
        }
    }

    private fun prefs(): SharedPreferences = getSharedPreferences("dhikr", MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = navyDark

        if (intent?.action == DhikrService.ACTION_STOP) stopDhikr()

        val bold = loadFont("fonts/Amiri-Bold.ttf") ?: Typeface.DEFAULT_BOLD
        val ruqaa = loadFont("fonts/ArefRuqaa-Bold.ttf") ?: Typeface.DEFAULT_BOLD

        val bg = GradientDrawable().apply {
            gradientType = GradientDrawable.RADIAL_GRADIENT
            colors = intArrayOf(Color.rgb(30, 58, 108), navyDark)
            gradientRadius = resources.displayMetrics.heightPixels * 0.8f
            setGradientCenter(0.5f, 0.25f)
        }
        val root = FrameLayout(this).apply { background = bg }
        root.setOnApplyWindowInsetsListener { v, insets ->
            @Suppress("DEPRECATION")
            v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            insets
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
        }
        scroll.addView(col, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(scroll, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // ---- الشعار ----
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(navyDark)
                setStroke(dp(2), gold)
            }
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            elevation = dp(8).toFloat()
        }
        col.addView(logo, LinearLayout.LayoutParams(dp(112), dp(112)).apply { bottomMargin = dp(14) })

        col.addView(tv("ذِكر الحبيب", 38f, gold, ruqaa), lp(top = 0, bottom = 4))
        col.addView(tv("اللهم صلِّ وسلِّم وبارك على نبينا محمد ﷺ", 19f, cream, bold), lp(bottom = 14))

        statusText = tv("●  متوقف", 14f, muted)
        col.addView(statusText, lp(bottom = 18))

        // ---- بطاقة العدّاد ----
        val counterCard = card()
        counterCard.addView(tv("عدد مرات الصلاة على النبي ﷺ", 15f, muted), lp(bottom = 2))
        countText = tv("0", 52f, gold, Typeface.DEFAULT_BOLD)
        counterCard.addView(countText, lp())
        val reset = tv("تصفير العدّاد", 13f, muted).apply {
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener {
                prefs().edit().putInt("count", 0).apply()
                refresh()
            }
        }
        counterCard.addView(reset, lp(top = 4))
        col.addView(counterCard, cardParams())

        // ---- بطاقة الفاصل الزمني ----
        val timeCard = card()
        timeCard.addView(tv("صلِّ على النبي كل كام ثانية؟", 16f, cream, bold), lp(bottom = 12))

        secondsInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(prefs().getInt("seconds", DhikrService.DEFAULT_SECONDS).toString())
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(gold)
            gravity = Gravity.CENTER
            setSelectAllOnFocus(true)
            background = rounded(Color.argb(28, 255, 255, 255), 16)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }

        val stepper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        stepper.addView(circleBtn("−") { setSeconds(curSeconds() - 1) })
        stepper.addView(secondsInput, LinearLayout.LayoutParams(dp(120), dp(56)).apply {
            leftMargin = dp(14); rightMargin = dp(14)
        })
        stepper.addView(circleBtn("+") { setSeconds(curSeconds() + 1) })
        timeCard.addView(stepper, lp(bottom = 6))

        timeCard.addView(
            tv("ثانية  •  من ${DhikrService.MIN_SECONDS} إلى ${DhikrService.MAX_SECONDS}", 12f, muted),
            lp(bottom = 12)
        )

        val chips = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        for (v in intArrayOf(10, 20, 40, 60)) {
            val chip = tv("$v", 15f, gold, Typeface.DEFAULT_BOLD).apply {
                background = ripple(rounded(Color.TRANSPARENT, 20, Color.argb(110, 220, 183, 105), 1), 20)
                isClickable = true
                setOnClickListener { setSeconds(v) }
            }
            chips.addView(chip, LinearLayout.LayoutParams(dp(58), dp(40)).apply {
                leftMargin = dp(5); rightMargin = dp(5)
            })
        }
        timeCard.addView(chips, lp())
        col.addView(timeCard, cardParams())
        col.addView(buildVoiceCard(bold), cardParams())
        col.addView(buildVolumeCard(bold), cardParams())
        col.addView(buildScheduleCard(bold), cardParams())

        // ---- زر التشغيل ----
        mainBtn = Button(this).apply {
            textSize = 20f
            typeface = bold
            stateListAnimator = null
            isAllCaps = false
            setOnClickListener { toggle() }
        }
        col.addView(mainBtn, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply { topMargin = dp(6) })

        col.addView(
            tv("يستمر التذكير والشاشة مقفولة ما دام الإشعار ظاهراً", 12f, muted),
            lp(top = 14)
        )

        setContentView(root)
        refresh()
        refreshSched()
        checkForUpdate()
    }

    // ------------------------------ التحديثات -------------------------

    private fun checkForUpdate() {
        Thread {
            try {
                val con = java.net.URL(
                    "https://api.github.com/repos/saeedamr900-commits/zekr-al-habib/releases/latest"
                ).openConnection() as java.net.HttpURLConnection
                con.connectTimeout = 8000
                con.readTimeout = 8000
                val json = org.json.JSONObject(con.inputStream.bufferedReader().use { it.readText() })
                val latest = json.getString("tag_name").removePrefix("v").toLongOrNull() ?: return@Thread

                val info = packageManager.getPackageInfo(packageName, 0)
                @Suppress("DEPRECATION")
                val mine = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
                if (latest <= mine) return@Thread

                var link = json.getString("html_url")
                val assets = json.getJSONArray("assets")
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.getString("name").endsWith(".apk")) link = a.getString("browser_download_url")
                }

                ui.post {
                    if (isFinishing || isDestroyed) return@post
                    android.app.AlertDialog.Builder(this)
                        .setTitle("فيه تحديث جديد")
                        .setMessage("نزلت نسخة أحدث من ذِكر الحبيب. تحب تحملها؟")
                        .setPositiveButton("تحميل") { _, _ ->
                            try {
                                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link)))
                            } catch (_: Exception) { }
                        }
                        .setNegativeButton("بعدين", null)
                        .show()
                }
            } catch (_: Exception) { }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        ui.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        ui.removeCallbacks(ticker)
    }

    // ------------------------------------------------------------------

    private fun toggle() {
        if (prefs().getBoolean("running", false)) {
            stopDhikr()
        } else {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 41)
            }
            val sec = curSeconds()
            setSeconds(sec)
            prefs().edit().putInt("seconds", sec).putBoolean("running", true).apply()
            val i = Intent(this, DhikrService::class.java)
                .setAction(DhikrService.ACTION_START)
                .putExtra(DhikrService.EXTRA_SECONDS, sec)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
        }
        refresh()
    }

    private fun stopDhikr() {
        prefs().edit().putBoolean("running", false).apply()
        stopService(Intent(this, DhikrService::class.java))
        refresh()
    }

    private fun refresh() {
        if (!::countText.isInitialized) return
        val p = prefs()
        countText.text = p.getInt("count", 0).toString()
        val running = p.getBoolean("running", false)
        if (running) statusText.text = "●  شغّال الآن  •  كل ${p.getInt("seconds", DhikrService.DEFAULT_SECONDS)} ثانية"
        if (shownRunning == running) return
        shownRunning = running
        if (running) {
            mainBtn.text = "■   إيقاف"
            mainBtn.setTextColor(cream)
            mainBtn.background = ripple(rounded(Color.rgb(58, 70, 98), 30, gold, 1), 30)
            statusText.setTextColor(green)
        } else {
            mainBtn.text = "▶   تشغيل الذكر"
            mainBtn.setTextColor(Color.rgb(20, 20, 20))
            mainBtn.background = ripple(rounded(gold, 30), 30)
            statusText.text = "●  متوقف"
            statusText.setTextColor(muted)
        }
    }

    private fun curSeconds(): Int =
        (secondsInput.text.toString().toIntOrNull() ?: DhikrService.DEFAULT_SECONDS)
            .coerceIn(DhikrService.MIN_SECONDS, DhikrService.MAX_SECONDS)

    private fun setSeconds(v: Int) {
        secondsInput.setText(v.coerceIn(DhikrService.MIN_SECONDS, DhikrService.MAX_SECONDS).toString())
        secondsInput.setSelection(secondsInput.text.length)
    }

    // ------------------------------ اختيار الصوت -------------------------

    private fun buildVoiceCard(bold: Typeface): LinearLayout {
        val c = card()
        c.addView(tv("اختار الصوت", 16f, cream, bold), lp(bottom = 10))
        val options = DhikrService.VOICES.mapIndexed { i, v -> i to v.first } +
            (DhikrService.VOICE_ALL to "كل الأصوات بالتناوب")
        val views = mutableListOf<Pair<Int, TextView>>()
        fun paint() {
            val cur = prefs().getInt("voice", 0)
            for ((id, t) in views) {
                val on = id == cur
                t.setTextColor(if (on) Color.rgb(20, 20, 20) else gold)
                t.background = ripple(rounded(if (on) gold else Color.TRANSPARENT, 20,
                    Color.argb(110, 220, 183, 105), 1), 20)
            }
        }
        for ((id, name) in options) {
            val t = tv(name, 15f, gold, bold).apply {
                isClickable = true
                setOnClickListener {
                    prefs().edit().putInt("voice", id).apply()
                    paint()
                }
            }
            views.add(id to t)
            c.addView(t, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply { topMargin = dp(6) })
        }
        paint()
        return c
    }

    // ------------------------------ مستوى صوت الذكر (مستقل عن الموبايل) -------------------------

    private fun buildVolumeCard(bold: Typeface): LinearLayout {
        val c = card()
        c.addView(tv("مستوى صوت الذكر", 16f, cream, bold), lp(bottom = 10))

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        volSeek = SeekBar(this).apply {
            max = 100
            progress = (prefs().getFloat("app_volume", 1f) * 100).toInt()
            progressTintList = ColorStateList.valueOf(gold)
            thumbTintList = ColorStateList.valueOf(gold)
            progressBackgroundTintList = ColorStateList.valueOf(Color.argb(70, 255, 255, 255))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar, p: Int, fromUser: Boolean) {
                    if (fromUser) prefs().edit().putFloat("app_volume", p / 100f).apply()
                    updateVolText()
                }
                override fun onStartTrackingTouch(sb: SeekBar) {}
                override fun onStopTrackingTouch(sb: SeekBar) {}
            })
        }
        row.addView(tv("🔈", 20f, muted), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        row.addView(volSeek, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
            leftMargin = dp(6); rightMargin = dp(6)
        })
        row.addView(tv("🔊", 20f, muted), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        c.addView(row, lp())

        volText = tv("", 13f, muted)
        c.addView(volText, lp(top = 4))
        updateVolText()
        return c
    }

    private fun updateVolText() {
        if (!::volText.isInitialized) return
        volText.text = "${volSeek.progress}%  •  صوت الذكر"
    }

    // ----------------------------- الجدول اليومي ------------------------

    private fun buildScheduleCard(bold: Typeface): LinearLayout {
        val c = card()
        c.addView(tv("جدول يومي تلقائي", 16f, cream, bold), lp(bottom = 4))
        c.addView(tv("يبدأ الذكر ويقف لوحده في الساعات اللي تحددها كل يوم", 12f, muted), lp(bottom = 14))

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        startChip = timeChip { pickTime(true) }
        endChip = timeChip { pickTime(false) }
        row.addView(startChip, LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(6); leftMargin = dp(6) })
        row.addView(endChip, LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(6); leftMargin = dp(6) })
        c.addView(row, lp(bottom = 12))

        schedToggle = tv("", 15f, cream, bold).apply {
            isClickable = true
            setOnClickListener {
                val on = !Scheduler.enabled(this@MainActivity)
                prefs().edit().putBoolean("sched_on", on).apply()
                applySchedule()
            }
        }
        c.addView(schedToggle, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(48)))

        schedInfo = tv("", 12f, muted)
        c.addView(schedInfo, lp(top = 10))
        return c
    }

    private fun timeChip(onClick: () -> Unit) = tv("", 16f, gold, Typeface.DEFAULT_BOLD).apply {
        background = ripple(rounded(Color.argb(28, 255, 255, 255), 16, Color.argb(110, 220, 183, 105), 1), 16)
        isClickable = true
        setOnClickListener { onClick() }
    }

    private fun pickTime(isStart: Boolean) {
        val cur = if (isStart) Scheduler.startMin(this) else Scheduler.endMin(this)
        TimePickerDialog(this, { _, h, m ->
            val v = h * 60 + m
            val other = if (isStart) Scheduler.endMin(this) else Scheduler.startMin(this)
            if (v == other) {
                Toast.makeText(this, "اختار وقتين مختلفين للبداية والنهاية", Toast.LENGTH_SHORT).show()
            } else {
                prefs().edit().putInt(if (isStart) "sched_start" else "sched_end", v).apply()
                applySchedule()
            }
        }, cur / 60, cur % 60, false).show()
    }

    private fun applySchedule() {
        Scheduler.scheduleAll(this)
        if (Scheduler.enabled(this) && Scheduler.isInside(this) && !prefs().getBoolean("running", false)) {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 41)
            }
            prefs().edit().putInt("seconds", curSeconds()).apply()
            Scheduler.startService(this)
        }
        refresh()
        refreshSched()
    }

    private fun refreshSched() {
        if (!::schedToggle.isInitialized) return
        val on = Scheduler.enabled(this)
        val s = fmt(Scheduler.startMin(this))
        val e = fmt(Scheduler.endMin(this))
        startChip.text = "من  $s"
        endChip.text = "إلى  $e"
        if (on) {
            schedToggle.text = "✔   الجدول مفعّل"
            schedToggle.setTextColor(Color.rgb(20, 20, 20))
            schedToggle.background = ripple(rounded(green, 24), 24)
            schedInfo.text = "هيشتغل لوحده كل يوم من $s إلى $e"
        } else {
            schedToggle.text = "تفعيل الجدول"
            schedToggle.setTextColor(gold)
            schedToggle.background = ripple(rounded(Color.TRANSPARENT, 24, Color.argb(140, 220, 183, 105), 1), 24)
            schedInfo.text = "الجدول متوقف"
        }
    }

    private fun fmt(min: Int): String {
        val h = min / 60
        val m = min % 60
        val h12 = if (h % 12 == 0) 12 else h % 12
        return String.format(java.util.Locale.US, "%d:%02d %s", h12, m, if (h < 12) "ص" else "م")
    }

    // ------------------------------ أدوات الشكل -------------------------

    private fun loadFont(path: String): Typeface? =
        try { Typeface.createFromAsset(assets, path) } catch (_: Exception) { null }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun tv(txt: String, size: Float, color: Int, tf: Typeface? = null) = TextView(this).apply {
        text = txt
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
        if (tf != null) typeface = tf
    }

    private fun lp(top: Int = 0, bottom: Int = 0) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(top); bottomMargin = dp(bottom) }

    private fun cardParams() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = dp(14) }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(18), dp(18), dp(18), dp(18))
        background = rounded(Color.argb(22, 255, 255, 255), 24, Color.argb(70, 220, 183, 105), 1)
    }

    private fun rounded(color: Int, radiusDp: Int, stroke: Int = 0, strokeDp: Int = 0) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeDp > 0) setStroke(dp(strokeDp), stroke)
        }

    private fun ripple(content: GradientDrawable, radiusDp: Int) = RippleDrawable(
        ColorStateList.valueOf(Color.argb(60, 255, 255, 255)),
        content,
        rounded(Color.WHITE, radiusDp)
    )

    private fun circleBtn(label: String, onClick: () -> Unit) = tv(label, 28f, gold, Typeface.DEFAULT_BOLD).apply {
        background = ripple(rounded(Color.TRANSPARENT, 28, Color.argb(140, 220, 183, 105), 1), 28)
        isClickable = true
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
    }
}
