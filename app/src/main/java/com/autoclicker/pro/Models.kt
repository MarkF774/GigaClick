package com.autoclicker.pro

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

const val MAX_STEPS = 10   // точек вручную / одновременных касаний в группе
const val MAX_REC = 100    // лимит записи

val ACCENTS = listOf(0xFF7C6CFF, 0xFF00C9A7, 0xFF3D9DF5, 0xFFFF7A59, 0xFFFF5C9A, 0xFFFFC145)

enum class StepType { TAP, SWIPE }

data class Step(
    val type: StepType = StepType.TAP,
    val x: Float = 540f, val y: Float = 1200f,
    val x2: Float = 540f, val y2: Float = 1200f,
    val durationMs: Int = 50,   // длительность нажатия / свайпа
    val delayMs: Int = 300,     // пауза после шага
    val withPrev: Boolean = false, // выполнить одновременно с предыдущим (мультитач)
) {
    fun toJson(): JSONObject = JSONObject().put("t", type.name)
        .put("x", x.toDouble()).put("y", y.toDouble())
        .put("x2", x2.toDouble()).put("y2", y2.toDouble())
        .put("d", durationMs).put("w", delayMs).put("p", withPrev)

    companion object {
        fun fromJson(o: JSONObject) = Step(
            runCatching { StepType.valueOf(o.optString("t")) }.getOrDefault(StepType.TAP),
            o.optDouble("x", 540.0).toFloat(), o.optDouble("y", 1200.0).toFloat(),
            o.optDouble("x2", 540.0).toFloat(), o.optDouble("y2", 1200.0).toFloat(),
            o.optInt("d", 50), o.optInt("w", 300), o.optBoolean("p", false)
        )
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
