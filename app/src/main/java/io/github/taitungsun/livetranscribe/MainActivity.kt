package io.github.taitungsun.livetranscribe

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Paint
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.log10

class MainActivity : Activity(), Session.Screen {
    private val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    private val main = Handler(Looper.getMainLooper())
    lateinit var look: Look
    private lateinit var root: FrameLayout
    private lateinit var scroll: ScrollView
    private lateinit var list: LinearLayout
    private lateinit var hint: TextView
    private lateinit var alert: TextView
    private lateinit var latest: TextView
    private lateinit var go: TextView
    private lateinit var meter: Meter
    private var setup: Setup? = null
    private var follow = true
    private var visible = false
    private var splashUntil = 0L   // 0 = not showing

    // ---- settings ---------------------------------------------------------
    var size: Int
        get() = prefs.getInt("size", if (resources.configuration.smallestScreenWidthDp >= 600) 44 else 32)
        private set(v) = prefs.edit().putInt("size", v.coerceIn(20, 120)).apply()
    private var dark: Boolean
        get() = prefs.getBoolean("dark", !Look.EINK)
        set(v) = prefs.edit().putBoolean("dark", v).apply()

    fun useMic(key: String?) {
        prefs.edit().putString("mic", key).apply()
        Session.mic.choice = key
    }

    // ---- life cycle -------------------------------------------------------
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (state == null && !Session.ready) {
            splashUntil = SystemClock.elapsedRealtime() + SPLASH_MS
            main.postDelayed(::endSplash, SPLASH_MS)
        }
        Session.start(this)
        Session.mic.choice = prefs.getString("mic", null)
        Session.screen = this
        if (!prefs.getBoolean("setup_done", false) || !hasModel()) setup = newSetup()
        else if (state == null) Session.listening = true     // like the PC version: listens when opened
        build()
        getSystemService(AudioManager::class.java).registerAudioDeviceCallback(devices, main)
    }

    override fun onStart() {
        super.onStart()
        visible = true
        Session.shown(this)
        applyMic()
        main.post(tick)
    }

    /** The microphone is never on while the app is out of sight. */
    override fun onStop() {
        visible = false
        main.removeCallbacks(tick)
        applyMic()
        Session.hidden()
        super.onStop()
    }

    override fun onDestroy() {
        getSystemService(AudioManager::class.java).unregisterAudioDeviceCallback(devices)
        if (Session.screen === this) Session.screen = null
        super.onDestroy()
    }

    override fun onConfigurationChanged(config: Configuration) {
        super.onConfigurationChanged(config)
        build()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (setup?.back() != true) moveTaskToBack(true)   // keep the captions
    }

    private val devices = object : AudioDeviceCallback() {
        private var first = true   // called once with what is already there
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = if (first) first = false else update()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = update()
        private fun update() {
            Session.mic.devicesChanged()
            setup?.devicesChanged()
        }
    }

    // ---- microphone -------------------------------------------------------
    private fun hasModel() = Session.model.state == ModelFile.State.READY

    /** Only the missing steps: a tablet that was set up before may just need the model. */
    private fun newSetup() = Setup(this, listOfNotNull(
        Setup.Step.NOTICE.takeIf { !prefs.getBoolean("setup_done", false) },
        Setup.Step.MODEL.takeIf { !hasModel() },
        Setup.Step.MIC.takeIf { !prefs.getBoolean("setup_done", false) },
        Setup.Step.LOOK.takeIf { !prefs.getBoolean("setup_done", false) },
        Setup.Step.TRY.takeIf { !prefs.getBoolean("setup_done", false) }))

    fun mayListen() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun applyMic() {
        val on = visible && mayListen() && (setup?.wantsMic ?: (Session.listening && Session.ready))
        if (on) Session.mic.start() else Session.mic.stop()
        // The student reads without touching the screen.
        if (on || Session.model.busy) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        refresh()
    }

    fun askMic() = requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)

    override fun onRequestPermissionsResult(code: Int, names: Array<out String>, results: IntArray) {
        // After a second refusal Android stays silent, so lead to the settings page.
        if (results.firstOrNull() == PackageManager.PERMISSION_DENIED &&
            !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            dialog().setMessage("需要麥克風權限才能顯示字幕。\n請在設定裡開啟「權限」→「麥克風」。")
                .setPositiveButton("前往設定") { _, _ ->
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                }.setNegativeButton("取消", null).show()
        }
        setup?.devicesChanged()
        applyMic()
    }

    private fun toggle() {
        if (!Session.ready) return
        if (!mayListen()) {
            Session.listening = true
            return askMic()
        }
        Session.listening = !Session.listening
        applyMic()
    }

    // ---- window -----------------------------------------------------------
    private fun build() {
        look = Look(dark)
        root = FrameLayout(this).apply { setBackgroundColor(look.bar) }
        root.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(i.left, i.top, i.right, i.bottom)
                WindowInsets.CONSUMED
            } else insets
        }
        root.addView(page(), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setup?.let { root.addView(it.draw(), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)) }
        if (splashUntil > 0) root.addView(splash(), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(root)
        systemBars()
        showCaptions(0)
        refresh()
    }

    @Suppress("DEPRECATION")
    private fun systemBars() {
        val back = if (splashUntil > 0) Color.WHITE else look.bar
        val dark = look.dark && splashUntil == 0L
        root.setBackgroundColor(back)
        window.statusBarColor = back
        window.navigationBarColor = back
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (dark) 0 else light, light)
        } else {
            window.decorView.systemUiVisibility = if (dark) 0
            else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
    }

    /** Icon, name and SPEDKIT logo while the model loads. Always on white: the logo's navy letters vanish on black. */
    private fun splash() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setBackgroundColor(Color.WHITE)
        isClickable = true
        val big = resources.configuration.smallestScreenWidthDp >= 600
        fun line(text: String, size: Float, color: Int, bold: Boolean, top: Int) =
            addView(label(text, 0f, color, bold).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_DIP, size)
                gravity = Gravity.CENTER
                includeFontPadding = false
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(top) })
        addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
        addView(View(context).apply { setBackgroundResource(R.drawable.splash_icon) }, LinearLayout.LayoutParams(dp(112), dp(112)))
        line("即時字幕", if (big) 76f else 56f, Color.parseColor("#15191E"), true, if (big) 28 else 16)
        line("正在準備…", if (big) 28f else 20f, Color.parseColor("#5C656E"), false, if (big) 20 else 10)
        addView(View(context), LinearLayout.LayoutParams(1, 0, 1.2f))
        addView(ImageView(context).apply {
            setImageResource(R.drawable.spedkit_logo)
            adjustViewBounds = true
            contentDescription = "SPEDKIT"
        }, LinearLayout.LayoutParams(dp(if (big) 230 else 160), WRAP_CONTENT).apply { bottomMargin = dp(if (big) 72 else 24) })
    }

    /** The first-run guide can be read while the model still loads; captions have to wait for it. */
    private fun endSplash() {
        if (splashUntil == 0L || SystemClock.elapsedRealtime() < splashUntil) return
        if (setup == null && !Session.ready && !Session.failed) return
        splashUntil = 0
        build()
    }

    private fun page() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val wide = resources.configuration.screenWidthDp >= 600
        alert = label("", 18f, Color.WHITE, true).apply {
            setBackgroundColor(look.stop)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        addView(alert, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(captionArea(if (wide) 36 else 18), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        addView(reminder(), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(controls(wide), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    private fun captionArea(side: Int) = FrameLayout(this).apply {
        setBackgroundColor(look.bg)
        list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(side), dp(20), dp(side), dp(24))
        }
        scroll = ScrollView(context).apply {
            isFillViewport = true
            addView(list, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            setOnScrollChangeListener { _, _, _, _, _ -> place() }
        }
        // New text moves the view only when the reader is already at the end.
        list.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> if (follow) scroll.post { toEnd() } }
        addView(scroll, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        hint = label("", 24f, look.dim)
        addView(hint, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
        latest = pill("回到最新 ↓", look.go, Color.WHITE) { toEnd() }.apply { visibility = View.GONE }
        addView(latest, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            .apply { bottomMargin = dp(16) })
    }

    private fun reminder() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setBackgroundColor(look.bg)
        setPadding(dp(12), 0, dp(12), 0)
        val text = SpannableString("${Notice.SHORT}　${Notice.TITLE}")
        text.setSpan(android.text.style.UnderlineSpan(), Notice.SHORT.length + 1, text.length, 0)
        text.setSpan(ForegroundColorSpan(look.btnFg), Notice.SHORT.length + 1, text.length, 0)
        addView(label(text, 14f, look.dim).apply {
            gravity = Gravity.CENTER
            minHeight = dp(44)
            setOnClickListener { showGuide() }
        })
    }

    private fun controls(wide: Boolean) = LinearLayout(this).apply {
        orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        setPadding(dp(12), dp(8), dp(12), dp(8))
        gravity = Gravity.CENTER_VERTICAL
        go = pill("", look.btn, look.dim, 18f, ::toggle).apply { minWidth = dp(120) }
        meter = Meter(context, look.meter)
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(go)
            addView(meter, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(16) })
        }, if (wide) LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) else LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(LinearLayout(context).apply {
            for ((text, run) in listOf<Pair<String, () -> Unit>>("縮小" to { resize(-4) }, "放大" to { resize(4) },
                "黑白" to ::flip, "設定" to ::settings, "清除" to ::clear)) {
                addView(pill(text, look.btn, look.btnFg, click = run).apply { setPadding(dp(6), 0, dp(6), 0) },
                    (if (wide) LinearLayout.LayoutParams(dp(76), dp(48)) else LinearLayout.LayoutParams(0, dp(48), 1f))
                        .apply { setMargins(dp(3), 0, dp(3), 0) })
            }
        }, LinearLayout.LayoutParams(if (wide) WRAP_CONTENT else MATCH_PARENT, WRAP_CONTENT)
            .apply { if (!wide) topMargin = dp(8) })
    }

    // ---- captions ---------------------------------------------------------
    override fun heard(text: String, isFinal: Boolean) {
        setup?.let { return it.heard(text, isFinal) }
        val from = Session.captions.size - 1
        Session.captions.put(text, isFinal, SystemClock.elapsedRealtime())
        showCaptions(from.coerceAtLeast(0))
    }

    /** Draws the paragraphs from [from] on; earlier ones have not changed. */
    private fun showCaptions(from: Int) {
        val c = Session.captions
        while (list.childCount > c.size) list.removeViewAt(list.childCount - 1)
        for (i in from until c.size) {
            val line = c.line(i)
            val text = SpannableString(line.done + line.live)
            text.setSpan(ForegroundColorSpan(look.live), line.done.length, text.length, 0)
            val view = list.getChildAt(i) as TextView? ?: caption().also { list.addView(it) }
            view.text = text
        }
        showHint()
    }

    fun caption() = label("", 0f, look.fg, true).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, size.toFloat())
        setLineSpacing(0f, 1.15f)
        setPadding(0, 0, 0, dp(size / 3))
    }

    private fun atEnd() = scroll.scrollY + scroll.height >= list.height - dp(8)

    private fun toEnd() {
        scroll.scrollTo(0, (list.height - scroll.height).coerceAtLeast(0))
        place()
    }

    private fun place() {
        follow = atEnd()
        latest.visibility = if (follow) View.GONE else View.VISIBLE
    }

    private fun showHint() {
        hint.text = when {
            Session.failed || !Session.captions.isEmpty -> ""
            !Session.ready -> "正在準備…"
            Session.listening && mayListen() -> "請開始說話"
            else -> "按「開始」顯示字幕"
        }
    }

    // ---- state ------------------------------------------------------------
    override fun changed() {
        applyMic()
        endSplash()
    }

    private fun refresh() {
        val on = Session.listening && mayListen()
        val (text, back, front) = when {
            Session.failed -> Triple("無法使用", look.btn, look.dim)
            !Session.ready -> Triple("準備中", look.btn, look.dim)
            on -> Triple("■ 停止", look.stop, Color.WHITE)
            else -> Triple("● 開始", look.go, Color.WHITE)
        }
        if (go.text.toString() != text) {
            go.text = text
            go.setTextColor(front)
            go.paint(back)
        }
        alert.text = when {
            Session.failed -> "無法載入語音模型，請關閉其他程式再試一次"
            on && !Session.micOk -> "麥克風沒有聲音，請檢查麥克風是否接好或被靜音"
            else -> ""
        }
        alert.visibility = if (alert.text.isEmpty()) View.GONE else View.VISIBLE
        showHint()
        setup?.refresh()
    }

    private val tick = object : Runnable {
        override fun run() {
            val level = Session.mic.level
            val share = if (level < 1e-3f) 0f else ((20 * log10(level) + 60) / 55).coerceIn(0f, 1f)
            setup?.tick(share) ?: meter.show(share)
            main.postDelayed(this, if (Look.EINK) 500 else 60)
        }
    }

    // ---- buttons ----------------------------------------------------------
    fun resize(step: Int) {
        size += step
        for (i in 0 until list.childCount) (list.getChildAt(i) as TextView).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, size.toFloat())
            setPadding(0, 0, 0, dp(size / 3))
        }
    }

    fun flip() {
        dark = !dark
        build()
    }

    private fun dialog() = AlertDialog.Builder(this,
        if (look.dark) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert)

    private fun clear() {
        if (Session.captions.isEmpty) return
        dialog().setMessage("要清除畫面上的字幕嗎？清除後無法復原。").setPositiveButton("清除") { _, _ ->
            Session.captions.clear()
            follow = true
            showCaptions(0)
            latest.visibility = View.GONE
        }.setNegativeButton("取消", null).show()
    }

    private fun settings() {
        dialog().setTitle("設定").setItems(arrayOf("麥克風", "回復預設設定")) { _, i -> if (i == 0) chooseMic() else reset() }.show()
    }

    /** Names and keys of the microphones, automatic first. */
    fun mics() = listOf("自動（有外接麥克風時優先使用）" to null) + Session.mic.devices().map { Mic.name(it) to Mic.key(it) }

    fun micChosen(all: List<Pair<String, String?>>) = all.indexOfFirst { it.second == Session.mic.choice }.coerceAtLeast(0)

    private fun chooseMic() {
        val all = mics()
        dialog().setTitle("麥克風").setSingleChoiceItems(all.map { it.first }.toTypedArray(), micChosen(all)) { d, i ->
            useMic(all[i].second)
            d.dismiss()
        }.show()
    }

    private fun reset() {
        dialog().setMessage("麥克風、字的大小和顏色會回到預設值，再重新設定一次。\n\n畫面上的字幕不會刪除。")
            .setPositiveButton("確定") { _, _ ->
                prefs.edit().clear().apply()
                useMic(null)
                Session.listening = false
                setup = newSetup()
                build()
                applyMic()
            }.setNegativeButton("取消", null).show()
    }

    fun setupFinished() {
        prefs.edit().putBoolean("setup_done", true).apply()
        setup = null
        Session.listening = true
        build()
        applyMic()
        if (!mayListen()) askMic()
    }

    // ---- guide ------------------------------------------------------------
    private fun showGuide() {
        dialog().setTitle(Notice.TITLE).setView(ScrollView(this).apply {
            addView(guide().apply { setPadding(dp(24), dp(12), dp(24), dp(8)) })
        }).setPositiveButton("關閉", null).show()
    }

    fun guide() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        for ((title, text) in Notice.FULL) {
            addView(label(title, 16f, look.meter, true))
            addView(label(text, 16f, look.fg).apply { setPadding(0, dp(2), 0, dp(14)) })
        }
        addView(label("SPEDKIT 即時字幕 v${BuildConfig.VERSION_NAME}", 13f, look.dim).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(label("Built with Claude　·　Designed by ${Notice.CONTACT}", 13f, look.dim).apply {
            gravity = Gravity.CENTER
            minHeight = dp(44)
            paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
            setOnClickListener { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Notice.CONTACT_URL))) } }
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    private companion object {
        const val SPLASH_MS = 1500L
    }
}
