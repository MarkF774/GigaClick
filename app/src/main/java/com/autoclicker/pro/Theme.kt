package com.autoclicker.pro

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Единая тёмная палитра. Тему менять нельзя — только стекло и аврора. */
object Pal {
    val Bg = Color(0xFF07070D)
    val Accent = Color(0xFF8B7CFF)
    val Accent2 = Color(0xFF3DD6F5)
    val Good = Color(0xFF3DDC97)
    val Warn = Color(0xFFFFB454)
    val Bad = Color(0xFFFF5D73)
    val TextHi = Color(0xFFF2F2FA)
    val TextLo = Color(0xFF9A9AB4)
    val accentInt = 0xFF8B7CFF.toInt()
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Pal.Accent, onPrimary = Color(0xFF0B0B14),
            background = Pal.Bg, surface = Color(0xFF14141E),
            onBackground = Pal.TextHi, onSurface = Pal.TextHi, onSurfaceVariant = Pal.TextLo,
            outlineVariant = Color(0x22FFFFFF),
        ),
        typography = Typography(),
        shapes = Shapes(small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(22.dp)),
        content = content,
    )
}

/** Фон: чёрный с мягкими цветными «аврорами», сквозь которые «стекло» выглядит стеклом. */
fun Modifier.aurora(): Modifier = this.background(Pal.Bg).drawBehind {
    val w = size.width
    val h = size.height
    drawRect(Brush.radialGradient(listOf(Pal.Accent.copy(alpha = 0.34f), Color.Transparent), Offset(w * 0.92f, h * 0.04f), w * 0.95f))
    drawRect(Brush.radialGradient(listOf(Pal.Accent2.copy(alpha = 0.20f), Color.Transparent), Offset(w * 0.02f, h * 0.38f), w * 0.85f))
    drawRect(Brush.radialGradient(listOf(Color(0xFFFF5CAA).copy(alpha = 0.16f), Color.Transparent), Offset(w * 0.85f, h * 0.90f), w * 0.9f))
}

/** «Жидкое стекло»: полупрозрачная заливка + светящаяся градиентная кромка. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp), strong: Boolean = false, tint: Brush? = null): Modifier {
    var m = this.clip(shape).background(
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = if (strong) 0.17f else 0.10f), Color.White.copy(alpha = if (strong) 0.07f else 0.04f))
        )
    )
    if (tint != null) m = m.background(tint)
    return m.border(
        1.dp,
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.18f))),
        shape,
    )
}

@Composable
fun Ic(@DrawableRes id: Int, tint: Color = Pal.TextHi, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    Icon(painterResource(id), null, modifier.size(size), tint)
}
