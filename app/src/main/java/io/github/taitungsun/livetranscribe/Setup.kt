package io.github.taitungsun.livetranscribe

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView

/** First-run guide: read the notice, choose a microphone, choose the text size, try one sentence. */
class Setup(private val app: MainActivity) {
    private var step = 0
    private var loud = 0
    private var heard = ""
    private var heardFinal = true
    private var view: LinearLayout? = null
    private var status: TextView? = null
    private var result: TextView? = null
    private var meter: Meter? = null

    /** Only after the notice has been read. */
    val wantsMic get() = step > 0

    fun draw(): View {
        val v = view?.takeIf { it.parent == null } ?: LinearLayout(app).apply { orientation = LinearLayout.VERTICAL }
        (view?.parent as? android.view.ViewGroup)?.removeView(view)
        view = v
        fill(v)
        return v
    }

    private fun redraw() {
        view?.let(::fill)
    }

    private fun fill(v: LinearLayout): Unit = with(app) {
        v.removeAllViews()
        v.setBackgroundColor(look.bg)
        v.isClickable = true   // touches must not reach the page behind
        status = null
        result = null
        meter = null
        val side = if (resources.configuration.screenWidthDp >= 600) 48 else 20
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(side), dp(24), dp(side), dp(16))
            addView(label("第 ${step + 1} 步，共 4 步", 15f, look.dim))
            addView(label(TITLES[step], 28f, look.fg, true).apply { setPadding(0, 0, 0, dp(16)) })
        }
        when (step) {
            0 -> body.addView(guide())
            1 -> micPage(body)
            2 -> lookPage(body)
            3 -> tryPage(body)
        }
        v.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        v.addView(LinearLayout(this).apply {
            setBackgroundColor(look.bar)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            gravity = Gravity.END
            if (step > 0) addView(pill("上一步", look.btn, look.btnFg, 17f) { back() },
                LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = dp(10) })
            addView(pill(if (step == 0) "我知道了" else if (step == 3) "開始使用" else "下一步", look.go, Color.WHITE, 17f, ::next))
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        refresh()
    }

    private fun micPage(body: LinearLayout): Unit = with(app) {
        body.addView(label("選好後說幾句話，看音量條有沒有跳動。", 18f, look.btnFg))
        if (!mayListen()) body.addView(pill("允許使用麥克風", look.go, Color.WHITE, 17f, ::askMic),
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(16) })
        val all = mics()
        body.addView(RadioGroup(this).apply {
            setPadding(0, dp(12), 0, dp(12))
            all.forEachIndexed { i, (name, _) ->
                addView(RadioButton(context).apply {
                    id = i + 1
                    text = name
                    textSize = 18f
                    minHeight = dp(52)
                    setTextColor(look.fg)
                    buttonTintList = android.content.res.ColorStateList.valueOf(look.meter)
                })
            }
            check(micChosen(all) + 1)
            setOnCheckedChangeListener { _, id ->
                loud = 0
                useMic(all[id - 1].second)
            }
        })
        body.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            meter = Meter(context, look.meter).also { addView(it) }
            status = label("", 18f, look.fg, true).also {
                it.setPadding(dp(16), 0, 0, 0)
                addView(it)
            }
        })
    }

    private fun lookPage(body: LinearLayout): Unit = with(app) {
        body.addView(label("選學生坐在位子上看得清楚的大小。之後隨時可以再改。", 18f, look.btnFg))
        val sample = caption().apply { text = SAMPLE }
        body.addView(LinearLayout(this).apply {
            setPadding(0, dp(16), 0, dp(20))
            for ((text, run) in listOf<Pair<String, () -> Unit>>("縮小" to { resize(-4); redraw() },
                "放大" to { resize(4); redraw() }, "黑白" to { flip() }))
                addView(pill(text, if (look.dark) look.btn else look.bar, look.btnFg, 17f, run),
                    LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = dp(10) })
        })
        body.addView(sample)
    }

    private fun tryPage(body: LinearLayout): Unit = with(app) {
        body.addView(label("請唸：$SAMPLE", 20f, look.btnFg))
        status = label("", 18f, look.meter, true).also {
            it.setPadding(0, dp(12), 0, dp(12))
            body.addView(it)
        }
        result = caption().also(body::addView)
        showHeard()
    }

    // ---- actions ----------------------------------------------------------
    private fun next() {
        if (step == 3) return app.setupFinished()
        step++
        heard = ""
        redraw()
        if (step == 1 && !app.mayListen()) app.askMic()
        app.applyMic()
    }

    fun back(): Boolean {
        if (step == 0) return false
        step--
        redraw()
        app.applyMic()
        return true
    }

    // ---- from the app -----------------------------------------------------
    fun devicesChanged() {
        if (step == 1) redraw()
    }

    fun heard(text: String, isFinal: Boolean) {
        if (step != 3 || text.isEmpty()) return
        heard = text
        heardFinal = isFinal
        showHeard()
        refresh()
    }

    private fun showHeard() {
        result?.text = heard
        result?.setTextColor(if (heardFinal) app.look.fg else app.look.live)
    }

    fun level(share: Float) {
        meter?.show(share)
        if (share > .45f && loud < 4) {
            loud++
            refresh()
        }
    }

    fun refresh() {
        val quiet = !Session.micOk
        val text = when {
            !app.mayListen() -> "還沒有麥克風權限"
            step == 1 -> if (quiet) "沒有聲音，請換一支麥克風" else if (loud >= 4) "聽得到聲音，可以按下一步" else "請對著麥克風說話"
            Session.failed -> "無法載入語音模型"
            !Session.ready -> "正在準備…"
            quiet -> "沒有聲音，請回上一步換麥克風"
            heard.isNotEmpty() -> "字幕正常，可以開始使用"
            else -> "正在聽…"
        }
        if (status?.text?.toString() != text) status?.text = text
    }

    private companion object {
        const val SAMPLE = "今天天氣很好，我們一起去上課。"
        val TITLES = listOf(Notice.TITLE, "選擇麥克風", "調整字的大小和顏色", "試說一句話")
    }
}
