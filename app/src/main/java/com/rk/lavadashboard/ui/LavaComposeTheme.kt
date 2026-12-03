package com.rk.lavadashboard.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily

@Immutable
internal data class LavaComposeTheme(
    val background: Color,
    val surface: Color,
    val card: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val secondaryAccent: Color,
    val fontFamily: FontFamily
)

@Composable
internal fun lavaComposeTheme(themeMode: Int, fontMode: Int, rgbSpeedMs: Int): LavaComposeTheme {
    val context = LocalContext.current
    val background by animateColorAsState(
        targetValue = Color(ThemeManager.getBackgroundColor(context)),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "Lava background"
    )
    val surface by animateColorAsState(
        targetValue = Color(ThemeManager.getSurfaceColor(context)),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "Lava surface"
    )

    val accent: Color
    val secondaryAccent: Color
    if (themeMode == ThemeManager.THEME_RGB) {
        val transition = rememberInfiniteTransition(label = "Lava RGB cycle")
        val hue by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = rgbSpeedMs.coerceIn(1200, 12000), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "Lava RGB hue"
        )
        accent = Color(ThemeManager.getRgbSpectrumColor(hue))
        secondaryAccent = Color(ThemeManager.getRgbSpectrumColor(hue + 120f))
    } else {
        accent = Color(ThemeManager.getAccentColor(context))
        secondaryAccent = Color(ThemeManager.getAccentSecondary(context))
    }

    return LavaComposeTheme(
        background = background,
        surface = surface,
        card = Color(ThemeManager.getCardBackgroundColor(context)),
        border = Color(ThemeManager.getCardBorderColor(context)),
        textPrimary = Color(ThemeManager.getTextPrimary(context)),
        textSecondary = Color(ThemeManager.getTextSecondary(context)),
        accent = accent,
        secondaryAccent = secondaryAccent,
        fontFamily = when (fontMode) {
            ThemeManager.FONT_MONO -> FontFamily.Monospace
            ThemeManager.FONT_SERIF -> FontFamily.Serif
            else -> FontFamily.SansSerif
        }
    )
}
