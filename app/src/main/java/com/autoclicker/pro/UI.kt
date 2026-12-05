package com.autoclicker.pro

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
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
        background = if (st.amoled) Color.Black else Color(0xFF0F0F17),
        surface = if (st.amoled) Color(0xFF0B0B10) else Color(0xFF191924),
        onBackground = Color(0xFFECECF4), onSurface = Color(0xFFECECF4),
        surfaceVariant = Color(0xFF252535), onSurfaceVariant = Color(0xFFB4B4C6),
        secondaryContainer = acc.copy(alpha = 0.28f), onSecondaryContainer = Color.White,
    ) else lightColorScheme(
        primary = acc, onPrimary = Color.White,
        background = Color(0xFFF4F4FA), surface = Color.White,
        onBackground = Color(0xFF14141C), onSurface = Color(0xFF14141C),
        surfaceVariant = Color(0xFFE9E9F3), onSurfaceVariant = Color(0xFF5A5A6E),
        secondaryContainer = acc.copy(alpha = 0.22f), onSecondaryContainer = Color(0xFF14141C),
    )
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography(),
        shapes = Shapes(small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(22.dp)),
        content = content,
    )
}

// ---------------- Helpers ----------------
@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
)

@Composable
fun Section(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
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
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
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
    val p = Store.profile
    Page {
        Text("AutoClicker Pro", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Section(S.t("status")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (svc != null) Icons.Default.CheckCircle else Icons.Default.Warning, null,
                    tint = if (svc != null) Color(0xFF2ECC71) else Color(0xFFFFB020),
                )
                Spacer(Modifier.width(10.dp))
                Text(if (svc != null) S.t("acc_on") else S.t("acc_off"))
            }
            if (svc == null) {
                Button(
                    onClick = {
                        ctx.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(S.t("enable")) }
            } else {
                Button(
                    onClick = { if (Overlay.shown) Overlay.hide() else Overlay.show(svc) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.Default.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (Overlay.shown) S.t("hide_panel") else S.t("show_panel"))
                }
            }
        }
        Section(S.t("active_profile")) {
            Text(p.name, style = MaterialTheme.typography.titleLarge)
            Text("${p.steps.size} / $MAX_STEPS", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Section(S.t("how")) {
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
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    fun set(n: Profile) = Store.updateCurrent(n)
    fun toast(k: String) = Toast.makeText(ctx, S.t(k), Toast.LENGTH_SHORT).show()

    Page {
        Section(S.t("profile")) {
            Box {
                OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(p.name, Modifier.weight(1f))
                    Icon(Icons.Default.KeyboardArrowDown, null)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    Store.profiles.forEachIndexed { i, pr ->
                        DropdownMenuItem(text = { Text(pr.name) }, onClick = { Store.select(i); menu = false })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(onClick = { Store.add(Profile(name = Store.nextName())) },
                    modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text("＋") }
                FilledTonalButton(onClick = { renaming = true },
                    modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text("✎") }
                FilledTonalButton(onClick = {
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    cm.setPrimaryClip(ClipData.newPlainText("profile", p.toJson().toString()))
                    toast("copied")
                }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text("⧉") }
                FilledTonalButton(onClick = {
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    val s = cm.primaryClip?.getItemAt(0)?.text?.toString()
                    val parsed = runCatching { Profile.fromJson(JSONObject(s ?: "")) }.getOrNull()
                    if (parsed != null && parsed.steps.isNotEmpty()) { Store.add(parsed); toast("pasted") } else toast("paste_err")
                }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text("⇩") }
                FilledTonalButton(onClick = { Store.deleteCurrent() },
                    modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text("🗑") }
            }
        }

        Section(S.t("params")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(S.t("loops"), p.loops, Modifier.weight(1f)) { set(p.copy(loops = it)) }
                NumField(S.t("stop_after"), p.stopAfterSec, Modifier.weight(1f)) { set(p.copy(stopAfterSec = it)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(S.t("start_delay"), p.startDelayMs, Modifier.weight(1f)) { set(p.copy(startDelayMs = it)) }
                NumField(S.t("loop_pause"), p.loopPauseMs, Modifier.weight(1f)) { set(p.copy(loopPauseMs = it)) }
            }
            LabeledSlider(S.t("speed") + " ×" + "%.2f".format(p.speed), p.speed, 0.25f..4f,
                { Store.updateCurrent(p.copy(speed = (it * 20).roundToInt() / 20f), persist = false) },
                { Store.updateCurrent(Store.profile) })
            LabeledSlider(S.t("jitter") + " ${p.jitterPx} px", p.jitterPx.toFloat(), 0f..50f,
                { Store.updateCurrent(p.copy(jitterPx = it.roundToInt()), persist = false) },
                { Store.updateCurrent(Store.profile) })
            LabeledSlider(S.t("tjitter") + " ${p.timeJitterPct}%", p.timeJitterPct.toFloat(), 0f..50f,
                { Store.updateCurrent(p.copy(timeJitterPct = it.roundToInt()), persist = false) },
                { Store.updateCurrent(Store.profile) })
        }

        Section(S.t("steps") + " (${p.steps.size}/$MAX_STEPS)") {
            if (p.steps.isEmpty()) Text(S.t("no_steps"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val x = dm.widthPixels / 2f; val y = dm.heightPixels / 2f
                        set(p.copy(steps = p.steps + Step(StepType.TAP, x, y, x, y, 50, 300)))
                    },
                    enabled = p.steps.size < MAX_STEPS, modifier = Modifier.weight(1f),
                ) { Text(S.t("add_tap")) }
                Button(
                    onClick = {
                        val x = dm.widthPixels / 2f; val y = dm.heightPixels / 2f
                        set(p.copy(steps = p.steps + Step(StepType.SWIPE, x, y, x, y - 400f, 300, 300)))
                    },
                    enabled = p.steps.size < MAX_STEPS, modifier = Modifier.weight(1f),
                ) { Text(S.t("add_swipe")) }
            }
        }
        p.steps.forEachIndexed { i, s -> StepCard(i, s, p) }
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
    fun upd(f: (Step) -> Step) =
        Store.updateCurrent(p.copy(steps = p.steps.mapIndexed { j, x -> if (j == i) f(x) else x }))
    fun move(d: Int) {
        val l = p.steps.toMutableList(); Collections.swap(l, i, i + d)
        Store.updateCurrent(p.copy(steps = l))
    }
    val w = Modifier
    Section("#${i + 1}  " + if (s.type == StepType.TAP) S.t("tap") else S.t("swipe")) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("X", s.x.roundToInt(), w.weight(1f)) { v ->
                upd { it.copy(x = v.toFloat(), x2 = if (it.type == StepType.TAP) v.toFloat() else it.x2) }
            }
            NumField("Y", s.y.roundToInt(), w.weight(1f)) { v ->
                upd { it.copy(y = v.toFloat(), y2 = if (it.type == StepType.TAP) v.toFloat() else it.y2) }
            }
        }
        if (s.type == StepType.SWIPE) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("X2", s.x2.roundToInt(), w.weight(1f)) { v -> upd { it.copy(x2 = v.toFloat()) } }
                NumField("Y2", s.y2.roundToInt(), w.weight(1f)) { v -> upd { it.copy(y2 = v.toFloat()) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField(S.t("duration"), s.durationMs, w.weight(1f)) { v -> upd { it.copy(durationMs = v) } }
            NumField(S.t("delay"), s.delayMs, w.weight(1f)) { v -> upd { it.copy(delayMs = v) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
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
            }) { Icon(Icons.Default.Delete, null) }
        }
    }
}

// ---------------- Settings ----------------
@Composable
fun SettingsScreen() {
    val st = Store.settings
    fun set(n: AppSettings, refresh: Boolean = true) = Store.setSettings(n, refresh)
    Page {
        Section(S.t("language")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = st.lang == "ru", onClick = { set(st.copy(lang = "ru")) }, label = { Text("Русский") })
                FilterChip(selected = st.lang == "en", onClick = { set(st.copy(lang = "en")) }, label = { Text("English") })
            }
        }
        Section(S.t("theme")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("sys", "light", "dark").forEachIndexed { i, k ->
                    FilterChip(selected = st.theme == i, onClick = { set(st.copy(theme = i)) },
                        label = { Text(S.t("theme_$k")) })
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
        Section(S.t("panel")) {
            LabeledSlider(S.t("opacity") + " ${(st.opacity * 100).roundToInt()}%", st.opacity, 0.3f..1f,
                { set(st.copy(opacity = it), refresh = false) }, { Overlay.refresh() })
            SwitchRow(S.t("haptic"), st.haptic) { set(st.copy(haptic = it)) }
            SwitchRow(S.t("vol_stop"), st.volStop) { set(st.copy(volStop = it)) }
            SwitchRow(S.t("pass_through"), st.passThrough) { set(st.copy(passThrough = it)) }
        }
        Section(S.t("about")) {
            Text(S.t("limits"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
