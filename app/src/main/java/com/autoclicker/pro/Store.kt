package com.autoclicker.pro

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

object Store {
    private var sp: SharedPreferences? = null
    private val h = Handler(Looper.getMainLooper())
    private val saveRun = Runnable { writeNow() }

    var profiles by mutableStateOf(listOf(Profile()))
        private set
    var current by mutableIntStateOf(0)
        private set
    var settings by mutableStateOf(AppSettings())
        private set

    val profile: Profile get() = profiles[current.coerceIn(0, profiles.lastIndex)]

    fun init(c: Context) {
        if (sp != null) return
        val s = c.applicationContext.getSharedPreferences("autoclicker", Context.MODE_PRIVATE)
        sp = s
        runCatching {
            s.getString("profiles", null)?.let { j ->
                val a = JSONArray(j)
                val l = List(a.length()) { Profile.fromJson(a.getJSONObject(it)) }
                if (l.isNotEmpty()) profiles = l
            }
            current = s.getInt("current", 0).coerceIn(0, profiles.lastIndex)
            s.getString("settings", null)?.let { settings = AppSettings.fromJson(JSONObject(it)) }
        }
    }

    private fun save() { h.removeCallbacks(saveRun); h.postDelayed(saveRun, 400) }

    private fun writeNow() {
        sp?.edit()
            ?.putString("profiles", JSONArray(profiles.map { it.toJson() }).toString())
            ?.putInt("current", current)
            ?.putString("settings", settings.toJson().toString())
            ?.apply()
    }

    fun updateCurrent(p: Profile, persist: Boolean = true, notify: Boolean = true) {
        profiles = profiles.toMutableList().also { it[current.coerceIn(0, it.lastIndex)] = p }
        if (persist) save()
        if (notify) Overlay.refresh()
    }

    fun select(i: Int) { current = i.coerceIn(0, profiles.lastIndex); save(); Overlay.refresh() }

    fun add(p: Profile) { profiles = profiles + p; current = profiles.lastIndex; save(); Overlay.refresh() }

    fun deleteCurrent() {
        profiles = if (profiles.size <= 1) listOf(Profile()) else profiles.toMutableList().also { it.removeAt(current) }
        current = current.coerceIn(0, profiles.lastIndex)
        save(); Overlay.refresh()
    }

    fun setSettings(s: AppSettings, refresh: Boolean = true) {
        settings = s; save()
        if (refresh) Overlay.refreshAll()
    }

    fun nextName() = "Profile ${profiles.size + 1}"
}
