package com.autoclicker.pro

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import org.json.JSONObject
import java.util.Collections
import kotlin.math.roundToInt

// ---------------- Theme ----------------
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val st = Store.settings
    val dark = when (st.theme) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val acc = Color(ACCENTS[st.accent.coerceIn(0, ACCENTS.lastIndex)])
    val scheme = if (dark) darkColorScheme(
        primary = acc, onPrimary = Color.White,
        background = if (st.amoled) Color.Black else Color(0xFF0B0B12),
        surface = if (st.amoled) Color(0xFF0C0C11) else Color(0xFF15151F),
        onBackground = Color(0xFFEDEDF5), onSurface = Color(0xFFEDEDF5),
        surfaceVariant = Color(0xFF22222F), onSurfaceVariant = Color(0xFF9E9EB4),
        outlineVariant = Color(0x22FFFFFF),
        secondaryContainer = acc.copy(alpha = 0.28f), onSecondaryContainer = Color.White,
    ) else lightColorScheme(
        primary = acc, onPrimary = Color.White,
        background = Color(0xFFF3F3F9), surface = Color.White,
        onBackground = Color(0xFF14141C), onSurface = Color(0xFF14141C),
        surfaceVariant = Color(0xFFEAEAF3), onSurfaceVariant = Color(0xFF5E5E72),
        outlineVariant = Color(0x1A000000),
        secondaryContainer = acc.copy(alpha = 0.22f), onSecondaryContainer = Color(0xFF14141C),
    )
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val w = (view.context as? Activity)?.window
            if (w != null) {
                val c = WindowCompat.getInsetsController(w, view)
                c.isAppearanceLightStatusBars = !dark
                c.isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography(),
        shapes = Shapes(small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(22.dp)),
        content = content,
    )
}

@Composable
fun accentBrush(): Brush {
    val a = MaterialTheme.colorScheme.primary
    return Brush.linearGradient(listOf(a, lerp(a, Color(0xFF1B1464), 0.55f)))
}

// ---------------- Building blocks ----------------
@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp), content = content,
)

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun SectionTitle(t: String) = Text(
    t, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
)

@Composable
fun Expandable(title: String, subtitle: String? = null, startOpen: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    Panel(Modifier.animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                if (subtitle != null && !open) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) content()
    }
}

@Composable
fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun NumField(label: String, value: Int, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    var t by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = t,
        onValueChange = { s ->
            t = s.filter { it.isDigit() }.take(7)
            t.toIntOrNull()?.let(onChange)
        },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
fun LabeledSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit, onFinish: () -> Unit = {},
) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange,
            valueRange = range, onValueChangeFinished = onFinish)
    }
}

@Composable
fun SwitchRow(label: String, v: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f))
    Switch(checked = v, onCheckedChange = onChange)
}

private fun cycleMs(p: Profile): Long {
    var total = 0L; var maxDur = 0; var lastDelay = 0; var open = false
    for ((i, s) in p.steps.withIndex()) {
        if (!(s.withPrev && i > 0)) {
            if (open) total += maxDur + lastDelay
            maxDur = 0; open = true
        }
        maxDur = maxOf(maxDur, s.durationMs); lastDelay = s.delayMs
    }
    if (open) total += maxDur + lastDelay
    return total
}

// ---------------- Root ----------------
@Composable
fun Root() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        Triple(Icons.Default.Home, "tab_home", 0),
        Triple(Icons.Default.Place, "tab_steps", 1),
        Triple(Icons.Default.Settings, "tab_settings", 2),
    )
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                tabs.forEach { (ic, k, i) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(ic, null) }, label = { Text(S.t(k)) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) { 0 -> HomeScreen(); 1 -> StepsScreen(); else -> SettingsScreen() }
        }
    }
}

// ---------------- Home ----------------
@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    val svc = ClickService.instance
    val on = svc != null
    val p = Store.profile
    Page {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(accentBrush()),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.PlayArrow, null, tint = Color.White) }
            Column {
                Text("AutoClicker Pro", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(S.t("tagline"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(accentBrush()).padding(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (on) Color(0xFF5CFF9D) else Color(0xFFFFC145)))
                    Text(if (on) S.t("acc_on") else S.t("acc_off"), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    if (on) S.t("hero_on") else S.t("hero_off"),
                    color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = {
                        if (svc == null) ctx.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        else if (Overlay.shown) Overlay.hide() else Overlay.show(svc)
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1B1464)),
                ) {
                    Text(
                        if (svc == null) S.t("enable") else if (Overlay.shown) S.t("hide_panel") else S.t("show_panel"),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("${p.steps.size}/$MAX_STEPS", S.t("stat_points"), Modifier.weight(1f))
            StatCard(if (p.loops == 0) "∞" else "${p.loops}", S.t("stat_loops"), Modifier.weight(1f))
            StatCard("%.1f s".format(cycleMs(p) / 1000f), S.t("stat_cycle"), Modifier.weight(1f))
        }

        Panel {
            SectionTitle(S.t("profile"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Store.profiles.forEachIndexed { i, pr ->
                    FilterChip(selected = i == Store.current, onClick = { Store.select(i) }, label = { Text(pr.name) })
                }
            }
        }

        Expandable(S.t("how")) {
            Text(S.t("how_text"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------- Steps ----------------
@Composable
fun StepsScreen() {
    val ctx = LocalContext.current
    val dm = ctx.resources.displayMetrics
    val p = Store.profile
    var renaming by remember { mutableStateOf(false) }
    fun set(n: Profile) = Store.updateCurrent(n)
    fun toast(k: String) = Toast.makeText(ctx, S.t(k), Toast.LENGTH_SHORT).show()

    Page {
        Panel {
            SectionTitle(S.t("profile"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Store.profiles.forEachIndexed { i, pr ->
                    FilterChip(selected = i == Store.current, onClick = { Store.select(i) }, label = { Text(pr.name) })
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { Store.add(Profile(name = Store.nextName())) }, label = { Text("＋ " + S.t("new")) })
                AssistChip(onClick = { renaming = true }, label = { Text("✎ " + S.t("rename")) })
                AssistChip(onClick = {
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    cm.setPrimaryClip(ClipData.newPlainText("profile", p.toJson().toString()))
                    toast("copied")
                }, label = { Text("⧉ " + S.t("copy")) })
                AssistChip(onClick = {
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    val s = cm.primaryClip?.getItemAt(0)?.text?.toString()
                    val parsed = runCatching { Profile.fromJson(JSONObject(s ?: "")) }.getOrNull()
                    if (parsed != null && parsed.steps.isNotEmpty()) { Store.add(parsed); toast("pasted") } else toast("paste_err")
                }, label = { Text("⇩ " + S.t("paste")) })
                AssistChip(onClick = { Store.deleteCurrent() }, label = { Text("🗑 " + S.t("delete")) })
            }
        }

        val summary = (if (p.loops == 0) "∞" else "×${p.loops}") + " · ×" + "%.2f".format(p.speed) + " · ±${p.jitterPx}px"
        Expandable(S.t("params"), summary) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(S.t("loops"), p.loops, Modifier.weight(1f)) { set(p.copy(loops = it)) }
                NumField(S.t("stop_after"), p.stopAfterSec, Modifier.weight(1f)) { set(p.copy(stopAfterSec = it)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(S.t("start_delay"), p.startDelayMs, Modifier.weight(1f)) { set(p.copy(startDelayMs = it)) }
                NumField(S.t("loop_pause"), p.loopPauseMs, Modifier.weight(1f)) { set(p.copy(loopPauseMs = it)) }
            }
            LabeledSlider(S.t("speed") + " ×" + "%.2f".format(p.speed), p.speed, 0.25f..4f,
                { Store.updateCurrent(p.copy(speed = (it * 20).roundToInt() / 20f), persist = false, notify = false) },
                { Store.updateCurrent(Store.profile, notify = false) })
            LabeledSlider(S.t("jitter") + " ${p.jitterPx} px", p.jitterPx.toFloat(), 0f..50f,
                { Store.updateCurrent(p.copy(jitterPx = it.roundToInt()), persist = false, notify = false) },
                { Store.updateCurrent(Store.profile, notify = false) })
            LabeledSlider(S.t("tjitter") + " ${p.timeJitterPct}%", p.timeJitterPct.toFloat(), 0f..50f,
                { Store.updateCurrent(p.copy(timeJitterPct = it.roundToInt()), persist = false, notify = false) },
                { Store.updateCurrent(Store.profile, notify = false) })
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(S.t("steps"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("${p.steps.size}/$MAX_STEPS", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (p.steps.isEmpty()) {
            Text(S.t("no_steps"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        p.steps.forEachIndexed { i, s -> key(i) { StepCard(i, s, p) } }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    val x = dm.widthPixels / 2f; val y = dm.heightPixels / 2f
                    set(p.copy(steps = p.steps + Step(StepType.TAP, x, y, x, y, 50, 300)))
                },
                enabled = p.steps.size < MAX_STEPS,
                modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(16.dp),
            ) { Text(S.t("add_tap")) }
            Button(
                onClick = {
                    val x = dm.widthPixels / 2f; val y = dm.heightPixels / 2f
                    set(p.copy(steps = p.steps + Step(StepType.SWIPE, x, y, x, y - 400f, 300, 300)))
                },
                enabled = p.steps.size < MAX_STEPS,
                modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(16.dp),
            ) { Text(S.t("add_swipe")) }
        }
    }

    if (renaming) {
        var t by remember { mutableStateOf(p.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(S.t("rename")) },
            text = { OutlinedTextField(value = t, onValueChange = { t = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = { set(p.copy(name = t.ifBlank { p.name })); renaming = false }) { Text("OK") }
            },
        )
    }
}

@Composable
fun StepCard(i: Int, s: Step, p: Profile) {
    var open by rememberSaveable { mutableStateOf(false) }
    fun upd(f: (Step) -> Step) =
        Store.updateCurrent(p.copy(steps = p.steps.mapIndexed { j, x -> if (j == i) f(x) else x }))
    fun move(d: Int) {
        val l = p.steps.toMutableList(); Collections.swap(l, i, i + d)
        Store.updateCurrent(p.copy(steps = l))
    }
    val isCurve = s.type == StepType.SWIPE && s.path.size >= 4
    val title = when {
        isCurve -> S.t("curve") + " · ${s.path.size / 2} " + S.t("pts")
        s.type == StepType.SWIPE -> S.t("swipe")
        else -> S.t("tap")
    }
    val summary = "${s.x.roundToInt()}, ${s.y.roundToInt()} · ${s.durationMs} ms · +${s.delayMs} ms" + if (s.withPrev) " · ⇉" else ""
    val w = Modifier

    Panel(Modifier.animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(accentBrush()), contentAlignment = Alignment.Center) {
                Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Icon(if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("X", s.x.roundToInt(), w.weight(1f)) { v -> upd { it.withStart(v.toFloat(), it.y) } }
                NumField("Y", s.y.roundToInt(), w.weight(1f)) { v -> upd { it.withStart(it.x, v.toFloat()) } }
            }
            if (s.type == StepType.SWIPE && !isCurve) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("X2", s.x2.roundToInt(), w.weight(1f)) { v -> upd { it.copy(x2 = v.toFloat()) } }
                    NumField("Y2", s.y2.roundToInt(), w.weight(1f)) { v -> upd { it.copy(y2 = v.toFloat()) } }
                }
            }
            if (isCurve) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(S.t("curve_note"), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AssistChip(onClick = { upd { it.copy(path = emptyList()) } }, label = { Text(S.t("straighten")) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(S.t("duration"), s.durationMs, w.weight(1f)) { v -> upd { it.copy(durationMs = v) } }
                NumField(S.t("delay"), s.delayMs, w.weight(1f)) { v -> upd { it.copy(delayMs = v) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isCurve) FilterChip(
                    selected = s.type == StepType.SWIPE,
                    onClick = {
                        upd {
                            if (it.type == StepType.TAP) it.copy(type = StepType.SWIPE, x2 = it.x + 300f, y2 = it.y, durationMs = 300)
                            else it.copy(type = StepType.TAP, x2 = it.x, y2 = it.y, durationMs = 50)
                        }
                    },
                    label = { Text(S.t("swipe")) },
                )
                FilterChip(
                    selected = s.withPrev, enabled = i > 0,
                    onClick = { upd { it.copy(withPrev = !it.withPrev) } },
                    label = { Text(S.t("with_prev")) },
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { move(-1) }, enabled = i > 0) { Icon(Icons.Default.KeyboardArrowUp, null) }
                IconButton(onClick = { move(1) }, enabled = i < p.steps.lastIndex) { Icon(Icons.Default.KeyboardArrowDown, null) }
                IconButton(onClick = {
                    Store.updateCurrent(p.copy(steps = p.steps.filterIndexed { j, _ -> j != i }))
                }) { Icon(Icons.Default.Delete, null, tint = Color(0xFFE5484D)) }
            }
        }
    }
}

// ---------------- Settings ----------------
@Composable
fun SettingsScreen() {
    val st = Store.settings
    fun set(n: AppSettings, refresh: Boolean = true) = Store.setSettings(n, refresh)
    Page {
        Panel {
            SectionTitle(S.t("language"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = st.lang == "ru", onClick = { set(st.copy(lang = "ru")) }, label = { Text("Русский") })
                FilterChip(selected = st.lang == "en", onClick = { set(st.copy(lang = "en")) }, label = { Text("English") })
            }
        }
        Panel {
            SectionTitle(S.t("theme"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("sys", "light", "dark").forEachIndexed { i, k ->
                    FilterChip(selected = st.theme == i, onClick = { set(st.copy(theme = i)) }, label = { Text(S.t("theme_$k")) })
                }
            }
            SwitchRow(S.t("amoled"), st.amoled) { set(st.copy(amoled = it)) }
            Text(S.t("accent"), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ACCENTS.forEachIndexed { i, c ->
                    Box(
                        Modifier.size(38.dp).clip(CircleShape).background(Color(c))
                            .border(if (st.accent == i) 3.dp else 0.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                            .clickable { set(st.copy(accent = i)) }
                    )
                }
            }
        }
        Panel {
            SectionTitle(S.t("panel"))
            LabeledSlider(S.t("opacity") + " ${(st.opacity * 100).roundToInt()}%", st.opacity, 0.3f..1f,
                { set(st.copy(opacity = it), refresh = false) }, { Overlay.refreshAll() })
            SwitchRow(S.t("haptic"), st.haptic) { set(st.copy(haptic = it)) }
            SwitchRow(S.t("vol_stop"), st.volStop) { set(st.copy(volStop = it)) }
            SwitchRow(S.t("pass_through"), st.passThrough) { set(st.copy(passThrough = it)) }
        }
        Panel {
            SectionTitle(S.t("about"))
            Text(S.t("limits"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
