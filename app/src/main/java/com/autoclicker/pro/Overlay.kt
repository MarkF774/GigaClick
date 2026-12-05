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
import android.graphics.drawable.Drawable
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
import androidx.core.content.ContextCompat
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

    private val RED = 0xE6FF5D73.toInt()
    private val GREEN = 0xE63DDC97.toInt()
    private val GRAY = 0x26FFFFFF
    private val ACC = 0xE08B7CFF.toInt()

    private val ctx: Context get() = svc!!
    private fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
    private fun accent() = Pal.accentInt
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
        val v = IcoView(ctx, if (running) Ico.STOP else Ico.MENU, if (running) RED else ACC, true)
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
            val a = (Store.settings.opacity.coerceIn(0.3f, 1f) * 255).toInt()
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.argb(a, 46, 44, 70), Color.argb(a, 14, 14, 24)),
            ).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), 0x4DFFFFFF)
            }
        }
        val handle = GripView(c).apply { layoutParams = LinearLayout.LayoutParams(dp(22), dp(36)) }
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
                val ptOn = Store.settings.passThrough
                box.addView(TextView(c).apply {
                    text = if (ptOn) "↗ ON" else "↗ OFF"; textSize = 12f; setTextColor(Color.WHITE)
                    setTypeface(typeface, android.graphics.Typeface.BOLD); gravity = Gravity.CENTER
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                    background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(if (ptOn) GREEN else GRAY) }
                    setOnClickListener {
                        Store.setSettings(Store.settings.copy(passThrough = !ptOn), false)
                        toast(S.t(if (!ptOn) "pt_on" else "pt_off"))
                        rebuildPanel()
                    }
                })
            }
            else -> {
                box.addView(ib(Ico.PLAY, GREEN) { ClickService.instance?.start() })
                box.addView(ib(Ico.REC, RED) { startRecording() })
                box.addView(ib(Ico.PLUS, ACC) { addStep(StepType.TAP) })
                box.addView(ib(Ico.SWIPE, ACC) { addStep(StepType.SWIPE) })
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

    private fun passThrough(list: List<Step>) {
        if (!Store.settings.passThrough || list.isEmpty()) return
        setTouchable(false)
        val svc = ClickService.instance
        if (svc == null) setTouchable(true) else svc.inject(list) { setTouchable(true) }
    }

    private fun setTouchable(t: Boolean) {
        val v = recView ?: return
        val p = recLp ?: return
        p.flags = if (t) p.flags and LP.FLAG_NOT_TOUCHABLE.inv() else p.flags or LP.FLAG_NOT_TOUCHABLE
        runCatching { wm?.updateViewLayout(v, p) }
    }

    // ---------- views ----------
    private enum class Ico(val res: Int) {
        PLAY(R.drawable.ic_play), STOP(R.drawable.ic_stop), REC(R.drawable.ic_rec), PLUS(R.drawable.ic_plus),
        SWIPE(R.drawable.ic_swipe), UNDO(R.drawable.ic_undo), OPEN(R.drawable.ic_open), MIN(R.drawable.ic_minus),
        CLOSE(R.drawable.ic_close), MENU(R.drawable.ic_menu),
    }

    /** Кнопка-«стекло»: полупрозрачная заливка, светлая кромка и значок Lucide. */
    private class IcoView(c: Context, val ico: Ico, val bg: Int, val circle: Boolean) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val d: Drawable? = ContextCompat.getDrawable(c, ico.res)?.mutate()?.also { it.setTint(Color.WHITE) }
        override fun drawableStateChanged() { super.drawableStateChanged(); invalidate() }
        override fun onDraw(cv: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val r = if (circle) w / 2f else w * 0.34f
            p.style = Paint.Style.FILL; p.color = bg
            if (isPressed) p.alpha = (Color.alpha(bg) * 0.55f).toInt()
            cv.drawRoundRect(0f, 0f, w, h, r, r, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = 0x40FFFFFF
            cv.drawRoundRect(0.75f, 0.75f, w - 0.75f, h - 0.75f, r, r, p)
            d?.let {
                val pad = (w * 0.26f).toInt()
                it.setBounds(pad, pad, (w - pad).toInt(), (h - pad).toInt())
                it.draw(cv)
            }
        }
    }

    private class GripView(c: Context) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88FFFFFF.toInt() }
        override fun onDraw(cv: Canvas) {
            val cx = width / 2f; val cy = height / 2f; val g = width * 0.2f
            for (i in -1..1) { cv.drawCircle(cx - g, cy + i * g * 1.6f, g * 0.45f, p); cv.drawCircle(cx + g, cy + i * g * 1.6f, g * 0.45f, p) }
        }
    }

    private class Trail(val startT: Long) {
        val pts = ArrayList<Float>()
        var endT = 0L
    }

    /** Запись мультитача: каждый палец — своя траектория со своим временем старта и конца. */
    private class RecView(c: Context) : View(c) {
        val steps = ArrayList<Step>()
        private val active = HashMap<Int, Trail>()
        private val done = ArrayList<Trail>()
        private val off = IntArray(2)
        private var lastEnd = 0L
        private val density = c.resources.displayMetrics.density
        private val minDist = 5f * density
        private val slop = ViewConfiguration.get(c).scaledTouchSlop
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tp = Path()

        private fun addPt(t: Trail, x: Float, y: Float, force: Boolean = false) {
            val p = t.pts
            val n = p.size
            if (n == 0) { p.add(x); p.add(y); return }
            val d = hypot(x - p[n - 2], y - p[n - 1])
            if ((force && d > 0.5f) || d >= minDist) { p.add(x); p.add(y) }
        }

        private fun length(t: Trail): Float {
            val p = t.pts
            var l = 0f; var i = 2
            while (i + 1 < p.size) { l += hypot(p[i] - p[i - 2], p[i + 1] - p[i - 1]); i += 2 }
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

        private fun startTrail(e: MotionEvent, idx: Int, now: Long) {
            val t = Trail(now)
            addPt(t, e.getX(idx) + off[0], e.getY(idx) + off[1])
            active[e.getPointerId(idx)] = t
        }

        private fun endTrail(e: MotionEvent, idx: Int, now: Long) {
            val t = active.remove(e.getPointerId(idx)) ?: return
            addPt(t, e.getX(idx) + off[0], e.getY(idx) + off[1], true)
            t.endT = now
            done.add(t)
        }

        private fun finishSession(now: Long) {
            if (done.isEmpty()) return
            val list = done.sortedBy { it.startT }
            val base = list[0].startT
            val created = ArrayList<Step>()
            for (t in list) {
                val p = t.pts
                if (p.size < 2) continue
                val sx = p[0]; val sy = p[1]
                val ex = p[p.size - 2]; val ey = p[p.size - 1]
                val dur = (t.endT - t.startT).toInt().coerceIn(20, 60000)
                val offset = (t.startT - base).toInt()
                val withPrev = created.isNotEmpty()
                created.add(
                    if (length(t) > slop * 2) Step(StepType.SWIPE, sx, sy, ex, ey, dur, 300, withPrev, thin(p, 200), offset)
                    else Step(StepType.TAP, sx, sy, sx, sy, dur, 300, withPrev, emptyList(), offset)
                )
            }
            done.clear()
            lastEnd = now
            if (created.isNotEmpty() && steps.size + created.size <= MAX_REC) {
                steps.addAll(created)
                Overlay.passThrough(created)
            }
        }

        override fun onDraw(cv: Canvas) {
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 8f; paint.color = 0xAAFF3B30.toInt()
            cv.drawRect(4f, 4f, width - 4f, height - 4f, paint)
            paint.strokeWidth = 10f; paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
            for (t in active.values + done) {
                val p = t.pts
                if (p.size < 2) continue
                paint.style = Paint.Style.STROKE; paint.color = 0xCCFF3B30.toInt()
                tp.reset(); tp.moveTo(p[0] - off[0], p[1] - off[1])
                var i = 2
                while (i + 1 < p.size) { tp.lineTo(p[i] - off[0], p[i + 1] - off[1]); i += 2 }
                cv.drawPath(tp, paint)
                paint.style = Paint.Style.FILL; paint.color = 0x88FF3B30.toInt()
                cv.drawCircle(p[p.size - 2] - off[0], p[p.size - 1] - off[1], 34f, paint)
            }
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            val now = SystemClock.elapsedRealtime()
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    getLocationOnScreen(off)
                    active.clear(); done.clear()
                    if (steps.isNotEmpty()) {
                        steps[steps.lastIndex] = steps.last().copy(delayMs = (now - lastEnd).toInt().coerceAtLeast(0))
                    }
                    startTrail(e, 0, now)
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (active.size + done.size < MAX_STEPS) startTrail(e, e.actionIndex, now)
                }
                MotionEvent.ACTION_MOVE -> {
                    for (i in 0 until e.pointerCount) {
                        val t = active[e.getPointerId(i)] ?: continue
                        for (h in 0 until e.historySize) {
                            addPt(t, e.getHistoricalX(i, h) + off[0], e.getHistoricalY(i, h) + off[1])
                        }
                        addPt(t, e.getX(i) + off[0], e.getY(i) + off[1])
                    }
                }
                MotionEvent.ACTION_POINTER_UP -> endTrail(e, e.actionIndex, now)
                MotionEvent.ACTION_UP -> { endTrail(e, e.actionIndex, now); finishSession(now) }
                MotionEvent.ACTION_CANCEL -> { active.clear(); done.clear() }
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
            val col = Pal.accentInt and 0x00FFFFFF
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
