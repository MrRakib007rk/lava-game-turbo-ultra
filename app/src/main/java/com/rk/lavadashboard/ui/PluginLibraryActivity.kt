package com.rk.lavadashboard.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rk.lavadashboard.haptics.HapticEngine
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager

/**
 * RedMagic-inspired Landscape Two-Pane Plugin Library & In-Game Customization Hub.
 * Left Pane (~36%): Live Canvas visual preview, applicability, tier badge, and instant On/Off control.
 * Right Pane (~64%): 3-column interactive tile grid of 100% functional Tier 1 & Tier 2 plugins.
 */
class PluginLibraryActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.applySystemBars(this)

        setContent {
            PluginLibraryScreen(
                onChanged = { setResult(Activity.RESULT_OK) },
                onOpenSettings = {
                    startActivity(Intent(this, SettingsActivity::class.java))
                },
                onBack = { finish() }
            )
        }
    }
}

private data class GamePluginSpec(
    val id: String,
    val title: String,
    val glyph: String,
    val prefKey: String,
    val defaultEnabled: Boolean,
    val tierLabel: String,
    val requiresElevated: Boolean,
    val scope: String,
    val shortDesc: String,
    val fullDesc: String
)

private val VERIFIED_PLUGINS = listOf(
    GamePluginSpec(
        id = "crosshair",
        title = "Crosshair",
        glyph = "⊕",
        prefKey = AppConfigStore.KEY_CROSSHAIR,
        defaultEnabled = false,
        tierLabel = "STANDARD API",
        requiresElevated = false,
        scope = "FPS & Shooters",
        shortDesc = "Center reticle overlay for hip-fire precision.",
        fullDesc = "Renders a low-overhead hardware-accelerated aiming reticle directly over the center of the screen with zero game file modification."
    ),
    GamePluginSpec(
        id = "sound_eq",
        title = "Sound Equalizer",
        glyph = "ılı",
        prefKey = AppConfigStore.KEY_FOOTSTEPS_EQ,
        defaultEnabled = false,
        tierLabel = "STANDARD API",
        requiresElevated = false,
        scope = "All Games",
        shortDesc = "Boosts 2.5kHz–4kHz footsteps & reloads.",
        fullDesc = "Uses Android's native AudioEffect Equalizer to attenuate low-end explosion rumble while clarifying directional footsteps and weapon reloads."
    ),
    GamePluginSpec(
        id = "cockpit_hud",
        title = "Cockpit HUD",
        glyph = "◈",
        prefKey = AppConfigStore.KEY_FLOATING_HUD,
        defaultEnabled = true,
        tierLabel = "STANDARD API",
        requiresElevated = false,
        scope = "All Games",
        shortDesc = "Dual-wing edge drawer & live FPS pill.",
        fullDesc = "Swipe from the screen edge mid-match to open translucent left/right cockpit wings for CPU/FPS gauges, sliders, and quick toggles."
    ),
    GamePluginSpec(
        id = "dnd_shield",
        title = "Gaming DND",
        glyph = "⊘",
        prefKey = AppConfigStore.KEY_DND_SHIELD,
        defaultEnabled = true,
        tierLabel = "STANDARD API",
        requiresElevated = false,
        scope = "All Games",
        shortDesc = "Silences heads-up banners & popups.",
        fullDesc = "Intercepts distracting notification banners during active matches via NotificationListenerService and restores normal alerts on exit."
    ),
    GamePluginSpec(
        id = "anti_dim",
        title = "Anti-Dim Lock",
        glyph = "☀",
        prefKey = AppConfigStore.KEY_AUTO_BRIGHTNESS_LOCK,
        defaultEnabled = true,
        tierLabel = "STANDARD API",
        requiresElevated = false,
        scope = "All Games",
        shortDesc = "Locks adaptive brightness during play.",
        fullDesc = "Prevents sudden screen dimming when your hand covers the ambient light sensor in landscape grip; restores auto-brightness on exit."
    ),
    GamePluginSpec(
        id = "mute_calls",
        title = "Call Silence",
        glyph = "✆",
        prefKey = AppConfigStore.KEY_MUTE_CALLS,
        defaultEnabled = false,
        tierLabel = "STANDARD API",
        requiresElevated = false,
        scope = "All Games",
        shortDesc = "Suppresses ringtones while in-match.",
        fullDesc = "Automatically silences incoming call ringtones during gameplay sessions so voice comms and game audio remain uninterrupted."
    ),
    GamePluginSpec(
        id = "render_scale",
        title = "Render Scale",
        glyph = "▣",
        prefKey = AppConfigStore.KEY_RENDER_SCALE,
        defaultEnabled = false,
        tierLabel = "SHIZUKU UID 2000",
        requiresElevated = true,
        scope = "Heavy 3D / UE",
        shortDesc = "GameManager SurfaceFlinger downscale.",
        fullDesc = "Applies official Android GameManager resolution scaling (90% / 85% / 75%) via Shizuku to cut Mali-G615 pixel load with 0% ban risk."
    ),
    GamePluginSpec(
        id = "fps_sync",
        title = "FPS & Hz Sync",
        glyph = "⚡",
        prefKey = AppConfigStore.KEY_FPS_CAP,
        defaultEnabled = false,
        tierLabel = "SHIZUKU UID 2000",
        requiresElevated = true,
        scope = "All Games",
        shortDesc = "Matches display Hz to frame pacing.",
        fullDesc = "Synchronizes refresh rate (60/90/120Hz) with GameManager frame caps (exact divisors like 45 FPS @ 90Hz) to eliminate 3:2 frame judder."
    ),
    GamePluginSpec(
        id = "net_shield",
        title = "Net Shield",
        glyph = "⇅",
        prefKey = AppConfigStore.KEY_BG_NET_SHIELD,
        defaultEnabled = false,
        tierLabel = "SHIZUKU UID 2000",
        requiresElevated = true,
        scope = "Online Multi",
        shortDesc = "Restricts background data via netpolicy.",
        fullDesc = "Activates Android's verified cmd netpolicy background data restriction during online matches to prevent background sync ping spikes."
    )
)

@Composable
private fun PluginLibraryScreen(
    onChanged: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isElevated = remember { PrivilegeManager.getInstance(context).isElevated }
    val themeMode = remember { ThemeManager.getActiveTheme(context) }
    val fontMode = remember { ThemeManager.getFontMode(context) }
    val rgbSpeedMs = remember { ThemeManager.getRgbCycleDurationMs(context) }

    val isRgb = themeMode == ThemeManager.THEME_RGB
    val infiniteTransition = rememberInfiniteTransition(label = "pluginRgb")
    val rgbHue by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = rgbSpeedMs.coerceIn(1200, 12000), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pluginRgbHue"
    )

    val bgColor = Color(ThemeManager.getBackgroundColor(context))
    val surfaceColor = Color(ThemeManager.getSurfaceColor(context))
    val cardColor = Color(ThemeManager.getCardBackgroundColor(context))
    val borderColor = Color(ThemeManager.getCardBorderColor(context))
    val textPrimary = Color(ThemeManager.getTextPrimary(context))
    val textSecondary = Color(ThemeManager.getTextSecondary(context))
    val accentColor = if (isRgb) Color(ThemeManager.getRgbSpectrumColor(rgbHue)) else Color(ThemeManager.getAccentColor(context))
    val secondaryAccent = if (isRgb) Color(ThemeManager.getRgbSpectrumColor(rgbHue + 120f)) else Color(ThemeManager.getAccentSecondary(context))

    val fontFamily = remember(fontMode) {
        when (fontMode) {
            ThemeManager.FONT_MONO -> FontFamily.Monospace
            ThemeManager.FONT_SERIF -> FontFamily.Serif
            else -> FontFamily.SansSerif
        }
    }

    var selectedIndex by remember { mutableIntStateOf(0) }
    val toggleStates = remember {
        mutableStateMapOf<String, Boolean>().apply {
            VERIFIED_PLUGINS.forEach { p ->
                put(p.id, AppConfigStore.getBoolean(context, p.prefKey, p.defaultEnabled))
            }
        }
    }
    val selectedPlugin = VERIFIED_PLUGINS[selectedIndex]
    val selectedEnabled = toggleStates[selectedPlugin.id] ?: selectedPlugin.defaultEnabled

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .safeDrawingPadding()
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .background(surfaceColor)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(cardColor)
                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                    .clickable {
                        if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                        onBack()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("←", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "PLUGIN LIBRARY & OVERLAY SUITE",
                color = textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                fontFamily = fontFamily,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(cardColor)
                    .border(1.dp, accentColor, RoundedCornerShape(10.dp))
                    .clickable {
                        if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                        onOpenSettings()
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("⚙ SETTINGS", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            }
        }

        HorizontalDivider(color = borderColor, thickness = 1.dp)

        // Two-Pane RedMagic Layout
        Row(modifier = Modifier.fillMaxSize()) {
            // Left Preview & Control Pane (~36%)
            val leftScrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .weight(0.36f)
                    .fillMaxHeight()
                    .background(surfaceColor.copy(alpha = 0.9f))
                    .verticalScroll(leftScrollState)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live Canvas Preview Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgColor)
                        .border(1.5.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    PluginLivePreviewCanvas(
                        pluginId = selectedPlugin.id,
                        accent = accentColor,
                        secondary = secondaryAccent,
                        border = borderColor,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Title + Toggle Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedPlugin.title,
                            color = textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniBadge(selectedPlugin.scope, textSecondary, cardColor, borderColor, fontFamily)
                            MiniBadge(
                                text = selectedPlugin.tierLabel,
                                textColor = if (selectedPlugin.requiresElevated && !isElevated) Color(0xFFFFB74D) else accentColor,
                                bgColor = accentColor.copy(alpha = 0.12f),
                                borderColor = accentColor.copy(alpha = 0.5f),
                                fontFamily = fontFamily
                            )
                        }
                    }

                    Switch(
                        checked = selectedEnabled,
                        onCheckedChange = { checked ->
                            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                            toggleStates[selectedPlugin.id] = checked
                            AppConfigStore.setBoolean(context, selectedPlugin.prefKey, checked)
                            onChanged()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = accentColor
                        )
                    )
                }

                HorizontalDivider(color = borderColor, thickness = 1.dp)

                Text(
                    text = selectedPlugin.fullDesc,
                    color = textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    fontFamily = fontFamily
                )

                if (selectedPlugin.requiresElevated && !isElevated) {
                    Text(
                        text = "Requires Shizuku or ADB daemon (UID 2000) to execute at runtime.",
                        color = Color(0xFFFFB74D),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = fontFamily
                    )
                }
            }

            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(borderColor))

            // Right 3-Column Plugin Tile Grid (~64%)
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .weight(0.64f)
                    .fillMaxHeight()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(VERIFIED_PLUGINS) { plugin ->
                    val idx = VERIFIED_PLUGINS.indexOf(plugin)
                    val isSelected = idx == selectedIndex
                    val isEnabled = toggleStates[plugin.id] ?: plugin.defaultEnabled

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) accentColor.copy(alpha = 0.14f) else cardColor)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) accentColor else borderColor,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).tick()
                                selectedIndex = idx
                            }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = if (isEnabled) 0.24f else 0.10f))
                                    .border(1.dp, if (isEnabled) accentColor else borderColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(plugin.glyph, color = if (isEnabled) accentColor else textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isEnabled) accentColor else borderColor)
                            )
                        }

                        Text(
                            text = plugin.title,
                            color = if (isSelected) accentColor else textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontFamily = fontFamily
                        )

                        Text(
                            text = plugin.shortDesc,
                            color = textSecondary,
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniBadge(
    text: String,
    textColor: Color,
    bgColor: Color,
    borderColor: Color,
    fontFamily: FontFamily
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, color = textColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
    }
}

@Composable
private fun PluginLivePreviewCanvas(
    pluginId: String,
    accent: Color,
    secondary: Color,
    border: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.padding(14.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        when (pluginId) {
            "crosshair" -> {
                val r = minOf(w, h) * 0.30f
                drawCircle(accent, radius = r, center = Offset(cx, cy), style = Stroke(width = 3f))
                drawLine(accent, Offset(cx - r * 1.5f, cy), Offset(cx - r * 0.45f, cy), strokeWidth = 3f)
                drawLine(accent, Offset(cx + r * 0.45f, cy), Offset(cx + r * 1.5f, cy), strokeWidth = 3f)
                drawLine(accent, Offset(cx, cy - r * 1.5f), Offset(cx, cy - r * 0.45f), strokeWidth = 3f)
                drawLine(accent, Offset(cx, cy + r * 0.45f), Offset(cx, cy + r * 1.5f), strokeWidth = 3f)
                drawCircle(secondary, radius = 4f, center = Offset(cx, cy))
            }
            "sound_eq" -> {
                val bars = floatArrayOf(0.28f, 0.42f, 0.60f, 0.92f, 0.85f, 0.55f, 0.35f)
                val barW = w / (bars.size * 2f)
                bars.forEachIndexed { i, level ->
                    val x = (w * 0.12f) + i * (barW * 1.65f)
                    val bh = h * 0.82f * level
                    drawRoundRect(
                        color = if (level > 0.7f) accent else secondary.copy(alpha = 0.7f),
                        topLeft = Offset(x, h - bh),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
            "cockpit_hud" -> {
                // Dual-wing cockpit miniature preview
                drawRoundRect(accent.copy(alpha = 0.25f), Offset(0f, 8f), Size(w * 0.28f, h - 16f), CornerRadius(10f, 10f))
                drawRoundRect(accent, Offset(0f, 8f), Size(w * 0.28f, h - 16f), CornerRadius(10f, 10f), style = Stroke(2.5f))
                drawRoundRect(accent.copy(alpha = 0.25f), Offset(w * 0.72f, 8f), Size(w * 0.28f, h - 16f), CornerRadius(10f, 10f))
                drawRoundRect(accent, Offset(w * 0.72f, 8f), Size(w * 0.28f, h - 16f), CornerRadius(10f, 10f), style = Stroke(2.5f))
                drawRoundRect(border, Offset(w * 0.34f, h * 0.78f), Size(w * 0.32f, h * 0.14f), CornerRadius(8f, 8f))
            }
            "render_scale" -> {
                drawRoundRect(border, Offset(w * 0.12f, h * 0.10f), Size(w * 0.76f, h * 0.80f), CornerRadius(8f, 8f), style = Stroke(2.5f))
                drawRoundRect(accent.copy(alpha = 0.20f), Offset(w * 0.20f, h * 0.20f), Size(w * 0.60f, h * 0.60f), CornerRadius(8f, 8f))
                drawRoundRect(accent, Offset(w * 0.20f, h * 0.20f), Size(w * 0.60f, h * 0.60f), CornerRadius(8f, 8f), style = Stroke(3f))
            }
            else -> {
                val r = minOf(w, h) * 0.36f
                drawCircle(border, radius = r, center = Offset(cx, cy), style = Stroke(2.5f))
                drawCircle(accent.copy(alpha = 0.22f), radius = r * 0.72f, center = Offset(cx, cy))
                drawCircle(accent, radius = r * 0.72f, center = Offset(cx, cy), style = Stroke(3f))
            }
        }
    }
}
