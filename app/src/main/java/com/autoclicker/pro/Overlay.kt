package com.autoclicker.pro

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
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

/** Плавающая панель, сворачиваемый «пузырь» и маркеры точек (окна ACCESSIBILITY_OVERLAY — доп. разрешение не нужно). */
object Overlay {
    var shown by mutableStateOf(false)
        private set
    var recording by mutableStateOf(false)
        private set
    var collapsed by mutableStateOf(false)
        private set

    private var svc: ClickService? = null
    private var wm: WindowManager? = null
    private val handler = Handler(Looper.getMainLooper())

    private var panel: View? = null
    private var panelLp: LP? = null
    private var bubble: View? = null
    private var bubbleLp: LP? = null
    private var linesView: LinesView? = null
    private val markers = ArrayList<MK>()
    private var recView: RecView? = null
    private var recLp: LP? = null

    private val RED = 0xFFE5484D.toInt()
    private val GREEN = 0xFF30A46C.toInt()
    private val GRAY = 0xFF3A3A4C.toInt()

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
        collapsed = false
        val lv = LinesView(s)
        linesView = lv
        wm?.addView(lv, lp(LP.MATCH_PARENT, LP.MATCH_PARENT, LP.FLAG_NOT_TOUCHABLE))
        panelLp = lp(LP.WRAP_CONTENT, LP.WRAP_CONTENT, 0).also { it.x = dp(8); it.y = dp(160) }
        bubbleLp = lp(dp(46), dp(46), 0).also { it.x = dp(8); it.y = dp(160) }
        syncMarkers(true)
    }

    fun hide() {
        if (!shown) return
        ClickService.instance?.stop()
        stopRecording(false)
        clearMarkers()
        panel?.let { runCatching { wm?.removeView(it) } }; panel = null
        bubble?.let { runCatching { wm?.removeView(it) } }; bubble = null
        linesView?.let { runCatching { wm?.removeView(it) } }; linesView = null
        shown = false
        collapsed = false
    }

    // ---------- refresh (debounced, без лишних пересозданий окон) ----------
    private var pending = false
    private val refreshRun = Runnable { pending = false; syncMarkers(false) }

    /** Данные профиля изменились: обновить маркеры (с задержкой, чтобы не дёргать окна на каждый символ). */
    fun refresh() {
        if (!shown || recording || collapsed || pending) return
        pending = true
        handler.postDelayed(refreshRun, 120)
    }

    /** Сменились тема/акцент/прозрачность — перерисовать всё. */
    fun refreshAll() {
        if (!shown) return
        if (collapsed) rebuildBubble() else syncMarkers(true)
    }

    fun onRunState() {
        if (!shown) return
        handler.removeCallbacks(refreshRun); pending = false
        if (collapsed) rebuildBubble() else syncMarkers(true)
    }

    private fun clearMarkers() {
        markers.forEach { runCatching { wm?.removeView(it.view) } }
        markers.clear()
    }

    private fun syncMarkers(force: Boolean) {
        if (!shown || recording || collapsed) return
        val running = ClickService.running
        linesView?.visibility = if (running) View.GONE else View.VISIBLE
        val steps = Store.profile.steps
        val want = ArrayList<Pair<Int, Boolean>>()
        if (!running) steps.forEachIndexed { i, s ->
            want.add(i to false)
            if (s.type == StepType.SWIPE && s.path.isEmpty()) want.add(i to true)
        }
        val same = !force && want.size == markers.size &&
            want.indices.all { markers[it].idx == want[it].first && markers[it].end == want[it].second }
        if (same) {
            markers.forEach { m ->
                val s = steps.getOrNull(m.idx) ?: return@forEach
                val cx = if (m.end) s.x2 else s.x
                val cy = if (m.end) s.y2 else s.y
                m.lp.x = (cx - m.size / 2f).toInt(); m.lp.y = (cy - m.size / 2f).toInt()
                runCatching { wm?.updateViewLayout(m.view, m.lp) }
            }
            linesView?.invalidate()
            return
        }
        clearMarkers()
        want.forEach { (i, e) ->
            val s = steps[i]
            addMarker(i, e, if (e) s.x2 else s.x, if (e) s.y2 else s.y)
        }
        linesView?.invalidate()
        rebuildPanel() // панель всегда поверх маркеров
    }

    // ---------- collapse / expand ----------
    fun collapse() {
        if (!shown || recording || collapsed) return
        collapsed = true
        bubbleLp?.let { b -> panelLp?.let { p -> b.x = p.x; b.y = p.y } }
        clearMarkers()
        linesView?.visibility = View.GONE
        panel?.let { runCatching { wm?.removeView(it) } }; panel = null
        rebuildBubble()
    }

    fun expand() {
        if (!shown || !collapsed) return
        collapsed = false
        panelLp?.let { p -> bubbleLp?.let { b -> p.x = b.x; p.y = b.y } }
        bubble?.let { runCatching { wm?.removeView(it) } }; bubble = null
        syncMarkers(true)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun rebuildBubble() {
        val w = wm ?: return
        val p = bubbleLp ?: return
        bubble?.let { runCatching { w.removeView(it) } }
        val running = ClickService.running
        val v = IcoView(ctx, if (running) Ico.STOP else Ico.MENU, if (running) RED else accent(), true)
        v.alpha = 0.92f
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = p.x; oy = p.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - sx; val dy = e.rawY - sy
                    if (!moved && hypot(dx, dy) > dp(6)) moved = true
                    if (moved) { p.x = ox + dx.toInt(); p.y = oy + dy.toInt(); runCatching { wm?.updateViewLayout(v, p) } }
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) { if (ClickService.running) ClickService.instance?.stop() else expand() }
                }
            }
            true
        }
        w.addView(v, p)
        bubble = v
    }

    // ---------- panel ----------
    private fun ib(ico: Ico, color: Int, onClick: () -> Unit): View = IcoView(ctx, ico, color, false).apply {
        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { setMargins(dp(2), dp(3), dp(2), dp(3)) }
        setOnClickListener {
            if (Store.settings.haptic) it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onClick()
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
            setPadding(dp(2), dp(2), dp(6), dp(2))
            background = GradientDrawable().apply {
                cornerRadius = dp(26).toFloat()
                setColor(Color.argb((Store.settings.opacity.coerceIn(0.3f, 1f) * 255).toInt(), 20, 20, 30))
                setStroke(dp(1), 0x33FFFFFF)
            }
        }
        val handle = TextView(c).apply {
            text = "⋮"; textSize = 20f; setTextColor(0x99FFFFFF.toInt()); gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(6), 0)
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
            ClickService.running -> {
                box.addView(ib(Ico.STOP, RED) { ClickService.instance?.stop() })
                box.addView(ib(Ico.MIN, GRAY) { collapse() })
            }
            recording -> {
                box.addView(ib(Ico.STOP, RED) { stopRecording(true) })
                box.addView(TextView(c).apply {
                    text = "REC"; setTextColor(RED); textSize = 13f
                    setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(dp(6), 0, dp(6), 0)
                })
            }
            else -> {
                box.addView(ib(Ico.PLAY, GREEN) { ClickService.instance?.start() })
                box.addView(ib(Ico.REC, RED) { startRecording() })
                box.addView(ib(Ico.PLUS, accent()) { addStep(StepType.TAP) })
                box.addView(ib(Ico.SWIPE, accent()) { addStep(StepType.SWIPE) })
                box.addView(ib(Ico.UNDO, GRAY) { removeStep(Store.profile.steps.lastIndex) })
                box.addView(ib(Ico.OPEN, GRAY) {
                    ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                })
                box.addView(ib(Ico.MIN, GRAY) { collapse() })
                box.addView(ib(Ico.CLOSE, GRAY) { hide() })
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
        val ns = if (end) s.copy(x2 = x, y2 = y) else s.withStart(x, y)
        Store.updateCurrent(p.copy(steps = p.steps.toMutableList().also { it[i] = ns }), persist = persist, notify = false)
        linesView?.invalidate()
    }

    private class MK(val idx: Int, val end: Boolean, val view: MarkerView, val lp: LP, val size: Int)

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
        markers.add(MK(idx, end, v, p, size))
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
        syncMarkers(true)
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
    private enum class Ico { PLAY, STOP, REC, PLUS, SWIPE, UNDO, OPEN, MIN, CLOSE, MENU }

    private class IcoView(c: Context, val ico: Ico, val bg: Int, val circle: Boolean) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()
        private val rect = RectF()
        override fun drawableStateChanged() { super.drawableStateChanged(); invalidate() }
        override fun onDraw(cv: Canvas) {
            val w = width.toFloat(); val h = height.toFloat(); val c = w / 2f
            p.style = Paint.Style.FILL; p.color = bg; p.alpha = if (isPressed) 160 else 255
            val r = if (circle) w / 2f else w * 0.32f
            cv.drawRoundRect(0f, 0f, w, h, r, r, p)
            p.alpha = 255; p.color = Color.WHITE
            val s = w * 0.2f
            p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.strokeWidth = w * 0.085f
            when (ico) {
                Ico.PLAY -> {
                    path.reset(); path.moveTo(c - s * 0.7f, c - s); path.lineTo(c + s * 1.1f, c); path.lineTo(c - s * 0.7f, c + s); path.close()
                    p.style = Paint.Style.FILL; cv.drawPath(path, p)
                }
                Ico.STOP -> { p.style = Paint.Style.FILL; cv.drawRoundRect(c - s * 0.85f, c - s * 0.85f, c + s * 0.85f, c + s * 0.85f, s * 0.25f, s * 0.25f, p) }
                Ico.REC -> { p.style = Paint.Style.FILL; cv.drawCircle(c, c, s * 0.95f, p) }
                Ico.PLUS -> { p.style = Paint.Style.STROKE; cv.drawLine(c - s, c, c + s, c, p); cv.drawLine(c, c - s, c, c + s, p) }
                Ico.SWIPE -> {
                    p.style = Paint.Style.STROKE
                    cv.drawLine(c - s * 1.1f, c, c + s * 1.1f, c, p)
                    path.reset(); path.moveTo(c + s * 0.3f, c - s * 0.8f); path.lineTo(c + s * 1.1f, c); path.lineTo(c + s * 0.3f, c + s * 0.8f)
                    cv.drawPath(path, p)
                }
                Ico.UNDO -> {
                    p.style = Paint.Style.STROKE; p.strokeWidth = w * 0.07f
                    path.reset(); path.moveTo(c - s * 1.2f, c); path.lineTo(c - s * 0.5f, c - s * 0.85f); path.lineTo(c + s * 1.2f, c - s * 0.85f)
                    path.lineTo(c + s * 1.2f, c + s * 0.85f); path.lineTo(c - s * 0.5f, c + s * 0.85f); path.close()
                    cv.drawPath(path, p)
                    cv.drawLine(c - s * 0.05f, c - s * 0.35f, c + s * 0.65f, c + s * 0.35f, p)
                    cv.drawLine(c - s * 0.05f, c + s * 0.35f, c + s * 0.65f, c - s * 0.35f, p)
                }
                Ico.OPEN -> {
                    p.style = Paint.Style.STROKE; p.strokeWidth = w * 0.07f
                    rect.set(c - s, c - s, c + s, c + s); cv.drawRoundRect(rect, s * 0.3f, s * 0.3f, p)
                    cv.drawLine(c - s, c - s * 0.35f, c + s, c - s * 0.35f, p)
                }
                Ico.MIN -> { p.style = Paint.Style.STROKE; cv.drawLine(c - s, c, c + s, c, p) }
                Ico.CLOSE -> {
                    p.style = Paint.Style.STROKE
                    cv.drawLine(c - s * 0.8f, c - s * 0.8f, c + s * 0.8f, c + s * 0.8f, p)
                    cv.drawLine(c - s * 0.8f, c + s * 0.8f, c + s * 0.8f, c - s * 0.8f, p)
                }
                Ico.MENU -> {
                    p.style = Paint.Style.STROKE
                    cv.drawLine(c - s, c - s * 0.7f, c + s, c - s * 0.7f, p)
                    cv.drawLine(c - s, c, c + s, c, p)
                    cv.drawLine(c - s, c + s * 0.7f, c + s, c + s * 0.7f, p)
                }
            }
        }
    }

    private class RecView(c: Context) : View(c) {
        val steps = ArrayList<Step>()
        private val trail = ArrayList<Float>()
        private val off = IntArray(2)
        private var t0 = 0L
        private var lastUp = 0L
        private var active = false
        private val density = c.resources.displayMetrics.density
        private val minDist = 5f * density
        private val slop = ViewConfiguration.get(c).scaledTouchSlop
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tp = Path()

        private fun add(x: Float, y: Float, force: Boolean = false) {
            val n = trail.size
            if (n == 0) { trail.add(x); trail.add(y); return }
            val d = hypot(x - trail[n - 2], y - trail[n - 1])
            if ((force && d > 0.5f) || d >= minDist) { trail.add(x); trail.add(y) }
        }

        private fun length(): Float {
            var l = 0f; var i = 2
            while (i + 1 < trail.size) { l += hypot(trail[i] - trail[i - 2], trail[i + 1] - trail[i - 1]); i += 2 }
            return l
        }

        private fun thin(src: List<Float>, max: Int): List<Float> {
            val n = src.size / 2
            if (n <= max) return src.toList()
            val out = ArrayList<Float>()
            for (j in 0 until max) {
                val i = (j.toLong() * (n - 1) / (max - 1)).toInt()
                out.add(src[i * 2]); out.add(src[i * 2 + 1])
            }
            return out
        }

        override fun onDraw(cv: Canvas) {
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 8f; paint.color = 0xAAFF3B30.toInt()
            cv.drawRect(4f, 4f, width - 4f, height - 4f, paint)
            if (active && trail.size >= 2) {
                paint.strokeWidth = 10f; paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
                paint.color = 0xCCFF3B30.toInt()
                tp.reset(); tp.moveTo(trail[0] - off[0], trail[1] - off[1])
                var i = 2
                while (i + 1 < trail.size) { tp.lineTo(trail[i] - off[0], trail[i + 1] - off[1]); i += 2 }
                cv.drawPath(tp, paint)
                paint.style = Paint.Style.FILL; paint.color = 0x88FF3B30.toInt()
                cv.drawCircle(trail[trail.size - 2] - off[0], trail[trail.size - 1] - off[1], 34f, paint)
            }
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    getLocationOnScreen(off)
                    trail.clear(); active = true
                    t0 = SystemClock.elapsedRealtime()
                    add(e.x + off[0], e.y + off[1])
                    if (steps.isNotEmpty()) {
                        steps[steps.lastIndex] = steps.last().copy(delayMs = (t0 - lastUp).toInt().coerceAtLeast(0))
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    for (h in 0 until e.historySize) add(e.getHistoricalX(h) + off[0], e.getHistoricalY(h) + off[1])
                    add(e.x + off[0], e.y + off[1])
                }
                MotionEvent.ACTION_UP -> {
                    add(e.x + off[0], e.y + off[1], true)
                    active = false
                    val now = SystemClock.elapsedRealtime()
                    val dur = (now - t0).toInt().coerceIn(20, 60000)
                    val sx = trail[0]; val sy = trail[1]
                    val ex = trail[trail.size - 2]; val ey = trail[trail.size - 1]
                    val s = if (length() > slop * 2) {
                        Step(StepType.SWIPE, sx, sy, ex, ey, dur, 300, false, thin(trail, 200))
                    } else Step(StepType.TAP, sx, sy, sx, sy, dur, 300)
                    lastUp = now
                    if (steps.size < MAX_REC) { steps.add(s); Overlay.passThrough(s) }
                }
                MotionEvent.ACTION_CANCEL -> active = false
            }
            invalidate()
            return true
        }
    }

    private class LinesView(c: Context) : View(c) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 6f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        override fun onDraw(cv: Canvas) {
            val col = ACCENTS[Store.settings.accent.coerceIn(0, ACCENTS.lastIndex)].toInt() and 0x00FFFFFF
            for (s in Store.profile.steps) if (s.type == StepType.SWIPE) {
                paint.style = Paint.Style.STROKE; paint.color = col or 0xB0000000.toInt()
                cv.drawPath(s.buildPath(), paint)
                paint.style = Paint.Style.FILL
                cv.drawCircle(s.x2, s.y2, 9f, paint)
            }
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
                p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = 0x66FFFFFF
                cv.drawCircle(c, c, r, p)
            }
            p.style = Paint.Style.FILL; p.color = Color.WHITE
            p.textSize = width * 0.42f; p.textAlign = Paint.Align.CENTER
            cv.drawText(n.toString(), c, c - (p.ascent() + p.descent()) / 2f, p)
        }
    }
}
