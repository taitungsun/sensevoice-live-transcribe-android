package io.github.taitungsun.livetranscribe

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.TextView

/** Colours of the PC version. Olive is this tool's colour in SPEDKIT. */
class Look(val dark: Boolean) {
    private fun c(night: String, day: String) = Color.parseColor(if (dark) night else day)
    val bg = c("#13171C", "#FCFBF8")
    val fg = c("#F7F8FA", "#15191E")
    // E-ink has no colour: a lighter grey is the only way to tell unfinished words apart
    val live = if (EINK) c("#A0A0A0", "#707070") else c("#FFD166", "#0B57B0")
    val bar = c("#1B2128", "#F0EEE8")
    val btn = c("#2A323C", "#FFFFFF")
    val btnFg = c("#E8ECF0", "#2A323C")
    val dim = c("#8E9AA7", "#5C656E")
    val go = c("#6B7932", "#5E6A2B")
    val meter = c("#A9B86A", "#5E6A2B")
    val stop = Color.parseColor("#C0392B")

    companion object {
        val EINK = Build.MANUFACTURER.equals("ONYX", true)
    }
}

fun Context.dp(n: Number) = (n.toFloat() * resources.displayMetrics.density).toInt()

fun Context.label(text: CharSequence, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
    setTextColor(color)
    if (bold) typeface = Typeface.DEFAULT_BOLD
}

/** A rounded button. */
fun Context.pill(text: String, back: Int, front: Int, size: Float = 16f, click: () -> Unit) = label(text, size, front, true).apply {
    gravity = Gravity.CENTER
    maxLines = 1
    minHeight = dp(48)
    setPadding(dp(16), dp(8), dp(16), dp(8))
    paint(back)
    isClickable = true
    isFocusable = true
    setOnClickListener { click() }
    accessibilityDelegate = object : View.AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: android.view.accessibility.AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.className = "android.widget.Button"
        }
    }
}

fun TextView.paint(back: Int) {
    val shape = GradientDrawable().apply {
        cornerRadius = context.dp(26).toFloat()
        setColor(back)
    }
    background = RippleDrawable(ColorStateList.valueOf(0x33808080), shape, shape)
}

/** Sound bars. Redraws only when the picture changes, which matters on e-ink. */
class Meter(context: Context, color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private var step = 0

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun show(level: Float) {
        val s = (level * if (Look.EINK) 4 else 12).toInt()
        if (s != step) {
            step = s
            invalidate()
        }
    }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(context.dp(60), context.dp(28))

    override fun onDraw(canvas: Canvas) {
        val w = width / 13f
        val share = step / if (Look.EINK) 4f else 12f
        SHAPE.forEachIndexed { i, k ->
            val h = (height * share * k).coerceAtLeast(w)
            canvas.drawRoundRect(2 * i * w, (height - h) / 2, (2 * i + 1) * w, (height + h) / 2, w / 2, w / 2, paint)
        }
    }

    private companion object {
        val SHAPE = floatArrayOf(.45f, .7f, 1f, .8f, .95f, .65f, .4f)
    }
}

/** A progress line in our own colours; the stock one comes out inverted on Boox. */
class ProgressLine(context: Context, private val back: Int, private val front: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var percent = 0
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO   // the text below says the same
    }

    override fun onDraw(canvas: Canvas) {
        val r = height / 2f
        paint.color = back
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, paint)
        paint.color = front
        if (percent > 0) canvas.drawRoundRect(0f, 0f, maxOf(width * percent / 100f, height.toFloat()), height.toFloat(), r, r, paint)
    }
}
