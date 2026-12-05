package com.autoclicker.pro

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.WindowManager.LayoutParams as LP
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot

/** Плавающая панель + маркеры точек. Окна типа ACCESSIBILITY_OVERLAY — отдельное разрешение не нужно. */
object Overlay {
    var shown by mutableStateOf(false)
        private set
    var recording by mutableStateOf(false)
        private set

    private var svc: ClickService? = null
    private var wm: WindowManager? = null
    private val handler = Handler(Looper.getMainLooper())

    private var panel: View? = null
    private var panelLp: LP? = null
    private var linesView: LinesView? = null
    private val markers = ArrayList<View>()
    private var recView: RecView? = null
    private var recLp: LP? = null

    private val RED = 0xFFE74C3C.toInt()
    private val GREEN = 0xFF2ECC71.toInt()
    private val GRAY = 0xFF4A4A5A.toInt()

    private val ctx: Context get() = svc!!
    private fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
    private fun accent() = ACCENTS[Store.settings.accent.coerceIn(0, ACCENTS.lastIndex)].toInt()
    private fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()
    private fun buzz(v: View) { if (Store.settings.haptic) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }

    private fun lp(w: Int, h: Int, flags: Int): LP {
        val p = LP(w, h, LP.TYPE_ACCESSIBILITY_OVERLAY,
            flags or LP.FLAG_NOT_FOCUSABLE or LP.FLAG_LAYOUT_IN_SCREEN or LP.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT)
        p.gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 28) p.layoutInDisplayCutoutMode = LP.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        return p
    }

    // ---------- lifecycle ----------
    fun show(s: ClickService) {
        if (shown) return
        svc = s
        wm = s.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        shown = true
        val lv = LinesView(s)
        linesView = lv
        wm?.addView(lv, lp(LP.MATCH_PARENT, LP.MATCH_PARENT, LP.FLAG_NOT_TOUCHABLE))
        panelLp = lp(LP.WRAP_CONTENT, LP.WRAP_CONTENT, 0).also { it.x = dp(8); it.y = dp(160) }
        refresh()
    }

    fun hide() {
        if (!shown) return
        ClickService.instance?.stop()
        stopRecording(false)
        clearMarkers()
        panel?.let { runCatching { wm?.removeView(it) } }; panel = null
        linesView?.let { runCatching { wm?.removeView(it) } }; linesView = null
        shown = false
    }

    fun onRunState() = refresh()

    fun refresh() {
        if (!shown || recording) return
        clearMarkers()
        val running = ClickService.running
        linesView?.visibility = if (running) View.GONE else View.VISIBLE
        linesView?.invalidate()
        if (!running) {
            Store.profile.steps.forEachIndexed { i, s ->
                addMarker(i, false, s.x, s.y)
                if (s.type == StepType.SWIPE) addMarker(i, true, s.x2, s.y2)
            }
        }
        rebuildPanel() // панель всегда поверх маркеров
    }

    private fun clearMarkers() {
        markers.forEach { runCatching { wm?.removeView(it) } }
        markers.clear()
    }

    // ---------- panel ----------
    private fun btn(t: String, color: Int, onClick: (View) -> Unit): TextView = TextView(ctx).apply {
        text = t; textSize = 18f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
        layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
        setOnClickListener {
            if (Store.settings.haptic) it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onClick(it)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun rebuildPanel() {
        val w = wm ?: return
        panel?.let { runCatching { w.removeView(it) } }
        val c = ctx
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(2), dp(6), dp(2))
            background = GradientDrawable().apply {
                cornerRadius = dp(28).toFloat()
                setColor(Color.argb((Store.settings.opacity.coerceIn(0.3f, 1f) * 255).toInt(), 20, 20, 30))
            }
        }
        val handle = TextView(c).apply {
            text = "⋮"; textSize = 22f; setTextColor(0xAAFFFFFF.toInt()); gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(8), 0)
        }
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
        handle.setOnTouchListener { _, e ->
            val p = panelLp ?: return@setOnTouchListener false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = p.x; oy = p.y }
                MotionEvent.ACTION_MOVE -> {
                    p.x = ox + (e.rawX - sx).toInt(); p.y = oy + (e.rawY - sy).toInt()
                    panel?.let { runCatching { wm?.updateViewLayout(it, p) } }
                }
            }
            true
        }
        box.addView(handle)
        when {
            ClickService.running -> box.addView(btn("■", RED) { ClickService.instance?.stop() })
            recording -> {
                box.addView(btn("■", RED) { stopRecording(true) })
                box.addView(TextView(c).apply { text = "REC"; setTextColor(RED); textSize = 14f; setPadding(dp(6), 0, dp(6), 0) })
            }
            else -> {
                box.addView(btn("▶", GREEN) { ClickService.instance?.start() })
                box.addView(btn("●", RED) { startRecording() })
                box.addView(btn("＋", accent()) { addStep(StepType.TAP) })
                box.addView(btn("⇢", accent()) { addStep(StepType.SWIPE) })
                box.addView(btn("⌫", GRAY) { removeStep(Store.profile.steps.lastIndex) })
                box.addView(btn("⚙", GRAY) {
                    ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                })
                box.addView(btn("✕", GRAY) { hide() })
            }
        }
        w.addView(box, panelLp)
        panel = box
    }

    // ---------- steps ----------
    private fun addStep(type: StepType) {
        val p = Store.profile
        if (p.steps.size >= MAX_STEPS) { toast(S.t("limit")); return }
        val m = ctx.resources.displayMetrics
        val off = p.steps.size * dp(18)
        val x = m.widthPixels / 2f + off
        val y = m.heightPixels / 2f + off
        val s = if (type == StepType.TAP) Step(StepType.TAP, x, y, x, y, 50, 300)
        else Step(StepType.SWIPE, x, y, x + dp(140), y, 300, 300)
        Store.updateCurrent(p.copy(steps = p.steps + s))
    }

    private fun removeStep(i: Int) {
        val p = Store.profile
        if (i !in p.steps.indices) return
        Store.updateCurrent(p.copy(steps = p.steps.filterIndexed { j, _ -> j != i }))
    }

    private fun moveStep(i: Int, end: Boolean, x: Float, y: Float, persist: Boolean) {
        val p = Store.profile
        if (i !in p.steps.indices) return
        val s = p.steps[i]
        val ns = when {
            end -> s.copy(x2 = x, y2 = y)
            s.type == StepType.SWIPE -> s.copy(x = x, y = y)
            else -> s.copy(x = x, y = y, x2 = x, y2 = y)
        }
        Store.updateCurrent(p.copy(steps = p.steps.toMutableList().also { it[i] = ns }), persist = persist, notify = false)
        linesView?.invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addMarker(idx: Int, end: Boolean, cx: Float, cy: Float) {
        val size = dp(48)
        val v = MarkerView(ctx, idx + 1, end, accent())
        val p = lp(size, size, 0)
        p.x = (cx - size / 2f).toInt(); p.y = (cy - size / 2f).toInt()
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
        val longPress = Runnable { if (!moved) { buzz(v); removeStep(idx) } }
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = e.rawX; sy = e.rawY; ox = p.x; oy = p.y; moved = false
                    handler.postDelayed(longPress, 800)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - sx; val dy = e.rawY - sy
                    if (!moved && hypot(dx, dy) > dp(8)) { moved = true; handler.removeCallbacks(longPress) }
                    if (moved) {
                        p.x = ox + dx.toInt(); p.y = oy + dy.toInt()
                        runCatching { wm?.updateViewLayout(v, p) }
                        moveStep(idx, end, p.x + size / 2f, p.y + size / 2f, false)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPress)
                    if (moved) moveStep(idx, end, p.x + size / 2f, p.y + size / 2f, true)
                }
            }
            true
        }
        wm?.addView(v, p)
        markers.add(v)
    }

    // ---------- recording ----------
    private fun startRecording() {
        clearMarkers()
        linesView?.visibility = View.GONE
        recording = true
        val rv = RecView(ctx)
        val p = lp(LP.MATCH_PARENT, LP.MATCH_PARENT, 0)
        recView = rv; recLp = p
        wm?.addView(rv, p)
        rebuildPanel()
    }

    private fun stopRecording(save: Boolean) {
        val rv = recView ?: return
        recView = null; recording = false
        runCatching { wm?.removeView(rv) }
        if (save && rv.steps.isNotEmpty()) {
            val st = rv.steps.toMutableList()
            st[st.lastIndex] = st.last().copy(delayMs = 300)
            val name = "Rec " + SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
            Store.add(Profile(name = name, steps = st))
            toast(S.t("rec_saved"))
        }
        linesView?.visibility = View.VISIBLE
        refresh()
    }

    private fun passThrough(s: Step) {
        if (!Store.settings.passThrough) return
        setTouchable(false)
        val svc = ClickService.instance
        if (svc == null) setTouchable(true) else svc.inject(s) { setTouchable(true) }
    }

    private fun setTouchable(t: Boolean) {
        val v = recView ?: return
        val p = recLp ?: return
        p.flags = if (t) p.flags and LP.FLAG_NOT_TOUCHABLE.inv() else p.flags or LP.FLAG_NOT_TOUCHABLE
        runCatching { wm?.updateViewLayout(v, p) }
    }

    // ---------- views ----------
    private class RecView(c: Context) : View(c) {
        val steps = ArrayList<Step>()
        private var dx = 0f; private var dy = 0f
        private var t0 = 0L; private var lastUp = 0L
        private var cx = -1f; private var cy = -1f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val slop = ViewConfiguration.get(c).scaledTouchSlop

        override fun onDraw(cv: Canvas) {
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 8f; paint.color = 0xAAFF3B30.toInt()
            cv.drawRect(4f, 4f, width - 4f, height - 4f, paint)
            if (cx >= 0) {
                paint.style = Paint.Style.FILL; paint.color = 0x88FF3B30.toInt()
                cv.drawCircle(cx, cy, 36f, paint)
            }
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dx = e.rawX; dy = e.rawY; t0 = SystemClock.elapsedRealtime(); cx = e.x; cy = e.y
                    if (steps.isNotEmpty()) {
                        steps[steps.lastIndex] = steps.last().copy(delayMs = (t0 - lastUp).toInt().coerceAtLeast(0))
                    }
                }
                MotionEvent.ACTION_MOVE -> { cx = e.x; cy = e.y }
                MotionEvent.ACTION_UP -> {
                    val now = SystemClock.elapsedRealtime()
                    val moved = hypot(e.rawX - dx, e.rawY - dy) > slop * 2
                    val s = Step(
                        if (moved) StepType.SWIPE else StepType.TAP,
                        dx, dy, if (moved) e.rawX else dx, if (moved) e.rawY else dy,
                        (now - t0).toInt().coerceIn(20, 60000), 300
                    )
                    lastUp = now; cx = -1f
                    if (steps.size < MAX_REC) { steps.add(s); Overlay.passThrough(s) }
                }
            }
            invalidate()
            return true
        }
    }

    private class LinesView(c: Context) : View(c) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 6f; style = Paint.Style.STROKE }
        override fun onDraw(cv: Canvas) {
            paint.color = (ACCENTS[Store.settings.accent.coerceIn(0, ACCENTS.lastIndex)].toInt() and 0x00FFFFFF) or 0xAA000000.toInt()
            for (s in Store.profile.steps) if (s.type == StepType.SWIPE) cv.drawLine(s.x, s.y, s.x2, s.y2, paint)
        }
    }

    private class MarkerView(c: Context, val n: Int, val end: Boolean, val color: Int) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(cv: Canvas) {
            val c = width / 2f
            val r = c - 4f
            val rgb = color and 0x00FFFFFF
            if (end) {
                p.style = Paint.Style.FILL; p.color = rgb or 0x55000000
                cv.drawCircle(c, c, r, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 6f; p.color = color
                cv.drawCircle(c, c, r, p)
            } else {
                p.style = Paint.Style.FILL; p.color = rgb or 0xCC000000.toInt()
                cv.drawCircle(c, c, r, p)
            }
            p.style = Paint.Style.FILL; p.color = Color.WHITE
            p.textSize = width * 0.42f; p.textAlign = Paint.Align.CENTER
            cv.drawText(n.toString(), c, c - (p.ascent() + p.descent()) / 2f, p)
        }
    }
}
