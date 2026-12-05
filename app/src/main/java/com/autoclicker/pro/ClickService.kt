package com.autoclicker.pro

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.random.Random

class ClickService : AccessibilityService() {

    companion object {
        var instance: ClickService? by mutableStateOf<ClickService?>(null)
        var running by mutableStateOf(false)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    override fun onServiceConnected() { Store.init(this); instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        stop(); Overlay.hide(); instance = null
        return super.onUnbind(intent)
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (running && Store.settings.volStop && event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.action == KeyEvent.ACTION_DOWN) stop()
            return true
        }
        return false
    }

    fun start() {
        val p = Store.profile
        if (running) return
        if (p.steps.isEmpty()) { Toast.makeText(this, S.t("no_steps_run"), Toast.LENGTH_SHORT).show(); return }
        running = true
        Overlay.onRunState()
        buzz()
        job = scope.launch {
            try { runProfile(p) } finally { running = false; Overlay.onRunState() }
        }
    }

    fun stop() { job?.cancel(); job = null }

    @Suppress("DEPRECATION")
    private fun buzz() {
        if (!Store.settings.haptic) return
        runCatching {
            (getSystemService(VIBRATOR_SERVICE) as Vibrator)
                .vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private suspend fun runProfile(p: Profile) {
        val groups = ArrayList<MutableList<Step>>()
        for (s in p.steps) {
            if (s.withPrev && groups.isNotEmpty() && groups.last().size < MAX_STEPS) groups.last().add(s)
            else groups.add(mutableListOf(s))
        }
        val sp = p.speed.coerceIn(0.1f, 10f)
        fun tj(v: Long): Long {
            val f = if (p.timeJitterPct > 0) 1.0 + Random.nextDouble(-1.0, 1.0) * p.timeJitterPct / 100.0 else 1.0
            return (v * f).toLong().coerceAtLeast(1)
        }
        fun jit(): Float = if (p.jitterPx > 0) Random.nextInt(-p.jitterPx, p.jitterPx + 1).toFloat() else 0f

        if (p.startDelayMs > 0) delay(p.startDelayMs.toLong())
        val t0 = SystemClock.elapsedRealtime()
        var n = 0
        while (coroutineContext.isActive) {
            for (g in groups) {
                if (p.stopAfterSec > 0 && SystemClock.elapsedRealtime() - t0 >= p.stopAfterSec * 1000L) return
                val b = GestureDescription.Builder()
                for (s in g) {
                    val off = if (s.withPrev) (s.startMs / sp).toLong().coerceIn(0L, 59000L) else 0L
                    val dur = tj((s.durationMs / sp).toLong()).coerceIn(1L, 60000L - off)
                    b.addStroke(GestureDescription.StrokeDescription(s.buildPath(jit(), jit()), off, dur))
                }
                val ok = dispatch(b.build())
                if (!ok) delay(50)
                delay(tj((g.last().delayMs / sp).toLong()))
            }
            n++
            if (p.loops in 1..n) return
            if (p.loopPauseMs > 0) delay(tj((p.loopPauseMs / sp).toLong()))
        }
    }

    private suspend fun dispatch(g: GestureDescription): Boolean = suspendCancellableCoroutine { c ->
        val ok = dispatchGesture(g, object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) { if (c.isActive) c.resume(true) }
            override fun onCancelled(gestureDescription: GestureDescription?) { if (c.isActive) c.resume(false) }
        }, null)
        if (!ok && c.isActive) c.resume(false)
    }

    /** Повтор записанной группы касаний (в т.ч. мультитач) в приложение под оверлеем. */
    fun inject(steps: List<Step>, done: () -> Unit) {
        scope.launch {
            val b = GestureDescription.Builder()
            steps.take(MAX_STEPS).forEach { s ->
                val off = if (s.withPrev) s.startMs.toLong().coerceIn(0L, 59000L) else 0L
                val dur = s.durationMs.toLong().coerceIn(1L, 60000L - off)
                b.addStroke(GestureDescription.StrokeDescription(s.buildPath(), off, dur))
            }
            dispatch(b.build())
            done()
        }
    }
}
