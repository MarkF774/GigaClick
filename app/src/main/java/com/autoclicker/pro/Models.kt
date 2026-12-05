package com.autoclicker.pro

import android.graphics.Path
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

const val MAX_STEPS = 10   // точек вручную / одновременных касаний в группе
const val MAX_REC = 100    // лимит записи

enum class StepType { TAP, SWIPE }

data class Step(
    val type: StepType = StepType.TAP,
    val x: Float = 540f, val y: Float = 1200f,
    val x2: Float = 540f, val y2: Float = 1200f,
    val durationMs: Int = 50,   // длительность нажатия / свайпа
    val delayMs: Int = 300,     // пауза после шага
    val withPrev: Boolean = false, // выполнить одновременно с предыдущим (мультитач)
    val path: List<Float> = emptyList(), // записанная траектория свайпа [x0,y0,x1,y1,...]
    val startMs: Int = 0,        // для «с предыдущим»: сдвиг старта внутри группы (мультитач)
) {
    fun toJson(): JSONObject = JSONObject().put("t", type.name)
        .put("x", x.toDouble()).put("y", y.toDouble())
        .put("x2", x2.toDouble()).put("y2", y2.toDouble())
        .put("o", startMs).put("d", durationMs).put("w", delayMs).put("p", withPrev)
        .also { if (path.size >= 4) it.put("pts", path.chunked(2).joinToString(";") { c -> "${c[0].roundToInt()},${c[1].roundToInt()}" }) }

    companion object {
        fun fromJson(o: JSONObject) = Step(
            runCatching { StepType.valueOf(o.optString("t")) }.getOrDefault(StepType.TAP),
            o.optDouble("x", 540.0).toFloat(), o.optDouble("y", 1200.0).toFloat(),
            o.optDouble("x2", 540.0).toFloat(), o.optDouble("y2", 1200.0).toFloat(),
            o.optInt("d", 50), o.optInt("w", 300), o.optBoolean("p", false),
            parsePts(o.optString("pts", "")),
            o.optInt("o", 0)
        )

        private fun parsePts(s: String): List<Float> {
            if (s.isBlank()) return emptyList()
            return runCatching {
                s.split(";").flatMap { p -> p.split(",").map { it.toFloat() } }
            }.getOrDefault(emptyList())
        }
    }
}

data class Profile(
    val name: String = "Profile 1",
    val steps: List<Step> = emptyList(),
    val loops: Int = 0,            // 0 = бесконечно
    val startDelayMs: Int = 0,
    val loopPauseMs: Int = 0,
    val speed: Float = 1f,
    val jitterPx: Int = 0,
    val timeJitterPct: Int = 0,
    val stopAfterSec: Int = 0,     // 0 = выкл
) {
    fun toJson(): JSONObject = JSONObject().put("name", name)
        .put("steps", JSONArray(steps.map { it.toJson() }))
        .put("loops", loops).put("sd", startDelayMs).put("lp", loopPauseMs)
        .put("speed", speed.toDouble()).put("j", jitterPx).put("tj", timeJitterPct).put("sa", stopAfterSec)

    companion object {
        fun fromJson(o: JSONObject): Profile {
            val a = o.optJSONArray("steps") ?: JSONArray()
            return Profile(
                o.optString("name", "Profile"),
                List(a.length()) { Step.fromJson(a.getJSONObject(it)) },
                o.optInt("loops", 0), o.optInt("sd", 0), o.optInt("lp", 0),
                o.optDouble("speed", 1.0).toFloat(), o.optInt("j", 0), o.optInt("tj", 0), o.optInt("sa", 0)
            )
        }
    }
}

data class AppSettings(
    val theme: Int = 0,          // 0 system, 1 light, 2 dark
    val accent: Int = 0,
    val amoled: Boolean = false,
    val lang: String = if (Locale.getDefault().language == "ru") "ru" else "en",
    val haptic: Boolean = true,
    val volStop: Boolean = true,
    val passThrough: Boolean = true,
    val opacity: Float = 0.85f,
) {
    fun toJson(): JSONObject = JSONObject().put("theme", theme).put("accent", accent).put("amoled", amoled)
        .put("lang", lang).put("haptic", haptic).put("vol", volStop).put("pt", passThrough)
        .put("op", opacity.toDouble())

    companion object {
        fun fromJson(o: JSONObject): AppSettings {
            val d = AppSettings()
            return AppSettings(
                o.optInt("theme", d.theme), o.optInt("accent", d.accent), o.optBoolean("amoled", d.amoled),
                o.optString("lang", d.lang), o.optBoolean("haptic", d.haptic), o.optBoolean("vol", d.volStop),
                o.optBoolean("pt", d.passThrough), o.optDouble("op", d.opacity.toDouble()).toFloat()
            )
        }
    }
}

/** Путь жеста (с учётом записанной траектории). Смещение dx/dy — для разброса; координаты не уходят в минус. */
fun Step.buildPath(dx: Float = 0f, dy: Float = 0f): Path = Path().apply {
    fun c(v: Float) = v.coerceAtLeast(0f)
    if (path.size >= 4) {
        moveTo(c(path[0] + dx), c(path[1] + dy))
        var i = 2
        while (i + 1 < path.size) { lineTo(c(path[i] + dx), c(path[i + 1] + dy)); i += 2 }
    } else {
        moveTo(c(x + dx), c(y + dy))
        if (type == StepType.SWIPE) lineTo(c(x2 + dx), c(y2 + dy))
    }
}

fun Step.translated(dx: Float, dy: Float) = copy(
    x = x + dx, y = y + dy, x2 = x2 + dx, y2 = y2 + dy,
    path = path.mapIndexed { i, v -> if (i % 2 == 0) v + dx else v + dy },
)

/** Перемещение «начала»: у прямого свайпа двигается только начало, у тапа и кривой — весь жест. */
fun Step.withStart(nx: Float, ny: Float): Step =
    if (type == StepType.SWIPE && path.isEmpty()) copy(x = nx, y = ny) else translated(nx - x, ny - y)
