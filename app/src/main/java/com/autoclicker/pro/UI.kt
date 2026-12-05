package com.autoclicker.pro

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.util.Collections
import kotlin.math.roundToInt

private val AccentBrush get() = Brush.linearGradient(listOf(Pal.Accent, Pal.Accent2))

// ======================= Building blocks =======================
@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp), content = content,
)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier, strong: Boolean = false, tinted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tint = if (tinted) Brush.linearGradient(listOf(Pal.Accent.copy(alpha = 0.30f), Pal.Accent2.copy(alpha = 0.10f))) else null
    Column(
        modifier.fillMaxWidth().glass(RoundedCornerShape(28.dp), strong, tint).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
    )
}

@Composable
fun Label(t: String) = Text(
    t.uppercase(), style = MaterialTheme.typography.labelMedium, color = Pal.TextLo,
    fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp,
)

@Composable
fun Chip(text: String, selected: Boolean = false, @DrawableRes icon: Int? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val bg = if (selected) Brush.horizontalGradient(listOf(Pal.Accent.copy(alpha = 0.50f), Pal.Accent2.copy(alpha = 0.28f)))
    else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.07f)))
    Row(
        Modifier.clip(shape).background(bg)
            .border(1.dp, if (selected) Pal.Accent.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.14f), shape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Ic(icon, if (selected) Color.White else Pal.TextLo, 16.dp)
        Text(text, color = if (selected) Color.White else Pal.TextHi, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun GButton(
    text: String, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null,
    primary: Boolean = true, enabled: Boolean = true, onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val bg = if (primary) AccentBrush
    else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.05f)))
    Row(
        modifier.height(54.dp).alpha(if (enabled) 1f else 0.4f).clip(shape).background(bg)
            .border(1.dp, Color.White.copy(alpha = if (primary) 0.30f else 0.14f), shape)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (primary) Color(0xFF0B0B14) else Pal.TextHi
        if (icon != null) { Ic(icon, c, 20.dp); Spacer(Modifier.width(8.dp)) }
        Text(text, color = c, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Expandable(title: String, subtitle: String? = null, startOpen: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    GlassCard(Modifier.animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Label(title)
                if (subtitle != null && !open) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Pal.TextHi)
            }
            Ic(if (open) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down, Pal.TextLo, 20.dp)
        }
        if (open) content()
    }
}

@Composable
fun StatTile(@DrawableRes icon: Int, value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.glass(RoundedCornerShape(22.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Ic(icon, Pal.Accent2, 18.dp)
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = Pal.TextLo)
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
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Pal.TextHi, unfocusedTextColor = Pal.TextHi,
            focusedBorderColor = Pal.Accent, unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
            focusedLabelColor = Pal.Accent, unfocusedLabelColor = Pal.TextLo, cursorColor = Pal.Accent,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
fun GSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit, onFinish: () -> Unit = {},
) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange,
            valueRange = range, onValueChangeFinished = onFinish,
            colors = SliderDefaults.colors(
                thumbColor = Color.White, activeTrackColor = Pal.Accent, inactiveTrackColor = Color.White.copy(alpha = 0.14f),
            ),
        )
    }
}

@Composable
fun GSwitch(label: String, v: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f))
    Switch(
        checked = v, onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White, checkedTrackColor = Pal.Accent, checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = Pal.TextLo, uncheckedTrackColor = Color.White.copy(alpha = 0.08f),
            uncheckedBorderColor = Color.White.copy(alpha = 0.22f),
        ),
    )
}

private fun cycleMs(p: Profile): Long {
    var total = 0L; var maxDur = 0; var lastDelay = 0; var open = false
    for ((i, s) in p.steps.withIndex()) {
        if (!(s.withPrev && i > 0)) {
            if (open) total += maxDur + lastDelay
            maxDur = 0; open = true
        }
        maxDur = maxOf(maxDur, (if (s.withPrev) s.startMs else 0) + s.durationMs); lastDelay = s.delayMs
    }
    if (open) total += maxDur + lastDelay
    return total
}

// ======================= Root + floating nav =======================
@Composable
fun NavItem(selected: Boolean, @DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    val bg = if (selected) Brush.horizontalGradient(listOf(Pal.Accent.copy(alpha = 0.60f), Pal.Accent2.copy(alpha = 0.34f)))
    else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    Row(
        Modifier.clip(shape).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp).animateContentSize(),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Ic(icon, if (selected) Color.White else Pal.TextLo, 22.dp)
        if (selected) Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun Root() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().aurora()) {
        when (tab) { 0 -> HomeScreen(); 1 -> StepsScreen(); else -> SettingsScreen() }
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 14.dp)
                .glass(RoundedCornerShape(36.dp), strong = true).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NavItem(tab == 0, R.drawable.ic_home, S.t("tab_home")) { tab = 0 }
            NavItem(tab == 1, R.drawable.ic_actions, S.t("tab_steps")) { tab = 1 }
            NavItem(tab == 2, R.drawable.ic_settings, S.t("tab_settings")) { tab = 2 }
        }
    }
}

// ======================= Home =======================
@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    val svc = ClickService.instance
    val on = svc != null
    val p = Store.profile
    Page {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(AccentBrush)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) { Ic(R.drawable.ic_crosshair, Color(0xFF0B0B14), 26.dp) }
            Column {
                Text("AutoClicker Pro", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(S.t("tagline"), style = MaterialTheme.typography.bodySmall, color = Pal.TextLo)
            }
        }

        GlassCard(strong = true, tinted = true) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (on) Pal.Good else Pal.Warn))
                Text(
                    if (ClickService.running) S.t("running") else if (on) S.t("acc_on") else S.t("acc_off"),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(if (on) S.t("hero_on") else S.t("hero_off"), color = Pal.TextHi.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium)
            GButton(
                text = if (svc == null) S.t("enable") else if (Overlay.shown) S.t("hide_panel") else S.t("show_panel"),
                icon = if (svc == null) R.drawable.ic_warn else if (Overlay.shown) R.drawable.ic_close else R.drawable.ic_play,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (svc == null) ctx.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                else if (Overlay.shown) Overlay.hide() else Overlay.show(svc)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(R.drawable.ic_crosshair, "${p.steps.size}/$MAX_STEPS", S.t("stat_points"), Modifier.weight(1f))
            StatTile(R.drawable.ic_layers, if (p.loops == 0) "∞" else "${p.loops}", S.t("stat_loops"), Modifier.weight(1f))
            StatTile(R.drawable.ic_bolt, "%.1f s".format(cycleMs(p) / 1000f), S.t("stat_cycle"), Modifier.weight(1f))
        }

        GlassCard {
            Label(S.t("profile"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Store.profiles.forEachIndexed { i, pr -> Chip(pr.name, selected = i == Store.current) { Store.select(i) } }
            }
        }

        Expandable(S.t("how")) { Text(S.t("how_text"), color = Pal.TextLo) }
    }
}

// ======================= Actions =======================
@Composable
fun StepsScreen() {
    val ctx = LocalContext.current
    val dm = ctx.resources.displayMetrics
    val p = Store.profile
    var renaming by remember { mutableStateOf(false) }
    fun set(n: Profile) = Store.updateCurrent(n)
    fun toast(k: String) = Toast.makeText(ctx, S.t(k), Toast.LENGTH_SHORT).show()

    Page {
        GlassCard {
            Label(S.t("profile"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Store.profiles.forEachIndexed { i, pr -> Chip(pr.name, selected = i == Store.current) { Store.select(i) } }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(S.t("new"), icon = R.drawable.ic_plus) { Store.add(Profile(name = Store.nextName())) }
                Chip(S.t("rename"), icon = R.drawable.ic_edit) { renaming = true }
                Chip(S.t("copy"), icon = R.drawable.ic_copy) {
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    cm.setPrimaryClip(ClipData.newPlainText("profile", p.toJson().toString()))
                    toast("copied")
                }
                Chip(S.t("paste"), icon = R.drawable.ic_paste) {
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    val s = cm.primaryClip?.getItemAt(0)?.text?.toString()
                    val parsed = runCatching { Profile.fromJson(JSONObject(s ?: "")) }.getOrNull()
                    if (parsed != null && parsed.steps.isNotEmpty()) { Store.add(parsed); toast("pasted") } else toast("paste_err")
                }
                Chip(S.t("delete"), icon = R.drawable.ic_trash) { Store.deleteCurrent() }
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
            GSlider(S.t("speed") + " ×" + "%.2f".format(p.speed), p.speed, 0.25f..4f,
                { Store.updateCurrent(p.copy(speed = (it * 20).roundToInt() / 20f), persist = false, notify = false) },
                { Store.updateCurrent(Store.profile, notify = false) })
            GSlider(S.t("jitter") + " ${p.jitterPx} px", p.jitterPx.toFloat(), 0f..50f,
                { Store.updateCurrent(p.copy(jitterPx = it.roundToInt()), persist = false, notify = false) },
                { Store.updateCurrent(Store.profile, notify = false) })
            GSlider(S.t("tjitter") + " ${p.timeJitterPct}%", p.timeJitterPct.toFloat(), 0f..50f,
                { Store.updateCurrent(p.copy(timeJitterPct = it.roundToInt()), persist = false, notify = false) },
                { Store.updateCurrent(Store.profile, notify = false) })
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(S.t("steps"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("${p.steps.size}/$MAX_STEPS", color = Pal.TextLo)
        }
        if (p.steps.isEmpty()) Text(S.t("no_steps"), color = Pal.TextLo)
        p.steps.forEachIndexed { i, s -> key(i) { StepCard(i, s, p) } }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GButton(S.t("add_tap"), Modifier.weight(1f), R.drawable.ic_tap, primary = true, enabled = p.steps.size < MAX_STEPS) {
                val x = dm.widthPixels / 2f; val y = dm.heightPixels / 2f
                set(p.copy(steps = p.steps + Step(StepType.TAP, x, y, x, y, 50, 300)))
            }
            GButton(S.t("add_swipe"), Modifier.weight(1f), R.drawable.ic_swipe, primary = false, enabled = p.steps.size < MAX_STEPS) {
                val x = dm.widthPixels / 2f; val y = dm.heightPixels / 2f
                set(p.copy(steps = p.steps + Step(StepType.SWIPE, x, y, x, y - 400f, 300, 300)))
            }
        }
    }

    if (renaming) {
        var t by remember { mutableStateOf(p.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            containerColor = Color(0xFF1B1B28), titleContentColor = Pal.TextHi, textContentColor = Pal.TextHi,
            title = { Text(S.t("rename")) },
            text = {
                OutlinedTextField(
                    value = t, onValueChange = { t = it }, singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Pal.TextHi, unfocusedTextColor = Pal.TextHi,
                        focusedBorderColor = Pal.Accent, unfocusedBorderColor = Color.White.copy(alpha = 0.2f), cursorColor = Pal.Accent,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { set(p.copy(name = t.ifBlank { p.name })); renaming = false }) { Text("OK", color = Pal.Accent) }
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
    val icon = when { isCurve -> R.drawable.ic_curve; s.type == StepType.SWIPE -> R.drawable.ic_swipe; else -> R.drawable.ic_tap }
    val summary = "${s.x.roundToInt()}, ${s.y.roundToInt()} · ${s.durationMs} ms · +${s.delayMs} ms" +
        if (s.withPrev) " · ⇉ +${s.startMs} ms" else ""
    val w = Modifier

    GlassCard(Modifier.animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(AccentBrush), contentAlignment = Alignment.Center) {
                Text("${i + 1}", color = Color(0xFF0B0B14), fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = Pal.TextLo, maxLines = 1)
            }
            Ic(icon, Pal.Accent2, 20.dp)
            Ic(if (open) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down, Pal.TextLo, 20.dp)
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
                    Text(S.t("curve_note"), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = Pal.TextLo)
                    Chip(S.t("straighten"), icon = R.drawable.ic_swipe) { upd { it.copy(path = emptyList()) } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(S.t("duration"), s.durationMs, w.weight(1f)) { v -> upd { it.copy(durationMs = v) } }
                NumField(S.t("delay"), s.delayMs, w.weight(1f)) { v -> upd { it.copy(delayMs = v) } }
            }
            if (s.withPrev) NumField(S.t("offset"), s.startMs, Modifier.fillMaxWidth()) { v -> upd { it.copy(startMs = v) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isCurve) Chip(S.t("swipe"), selected = s.type == StepType.SWIPE, icon = R.drawable.ic_swipe) {
                        upd {
                            if (it.type == StepType.TAP) it.copy(type = StepType.SWIPE, x2 = it.x + 300f, y2 = it.y, durationMs = 300)
                            else it.copy(type = StepType.TAP, x2 = it.x, y2 = it.y, durationMs = 50)
                        }
                    }
                    if (i > 0) Chip(S.t("with_prev"), selected = s.withPrev) { upd { it.copy(withPrev = !it.withPrev, startMs = 0) } }
                }
                if (i > 0) IconTap(R.drawable.ic_chevron_up) { move(-1) }
                if (i < p.steps.lastIndex) IconTap(R.drawable.ic_chevron_down) { move(1) }
                IconTap(R.drawable.ic_trash, Pal.Bad) { Store.updateCurrent(p.copy(steps = p.steps.filterIndexed { j, _ -> j != i })) }
            }
        }
    }
}

@Composable
fun IconTap(@DrawableRes icon: Int, tint: Color = Pal.TextHi, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.07f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Ic(icon, tint, 18.dp) }
}

// ======================= Settings =======================
@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val st = Store.settings
    val ver = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
    fun set(n: AppSettings, refresh: Boolean = true) = Store.setSettings(n, refresh)
    Page {
        Text(S.t("tab_settings"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        GlassCard {
            Label(S.t("language"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Русский", selected = st.lang == "ru", icon = R.drawable.ic_globe) { set(st.copy(lang = "ru")) }
                Chip("English", selected = st.lang == "en", icon = R.drawable.ic_globe) { set(st.copy(lang = "en")) }
            }
        }
        GlassCard {
            Label(S.t("panel"))
            GSlider(S.t("opacity") + " ${(st.opacity * 100).roundToInt()}%", st.opacity, 0.3f..1f,
                { set(st.copy(opacity = it), refresh = false) }, { Overlay.refreshAll() })
            GSwitch(S.t("haptic"), st.haptic) { set(st.copy(haptic = it)) }
            GSwitch(S.t("vol_stop"), st.volStop) { set(st.copy(volStop = it)) }
            GSwitch(S.t("pass_through"), st.passThrough) { set(st.copy(passThrough = it)) }
        }
        GlassCard {
            Label(S.t("about"))
            Text("AutoClicker Pro" + if (ver.isNotEmpty()) "  v$ver" else "", fontWeight = FontWeight.SemiBold)
            Text(S.t("about_text"), color = Pal.TextLo, style = MaterialTheme.typography.bodyMedium)
            Text(S.t("limits"), color = Pal.TextLo, style = MaterialTheme.typography.bodySmall)
        }
    }
}
