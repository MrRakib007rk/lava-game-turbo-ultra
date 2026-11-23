package com.rk.lavadashboard.gameprofile

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rk.lavadashboard.PerformanceGovernor
import com.rk.lavadashboard.audio.EsportsAudioEngine
import com.rk.lavadashboard.display.GamingDpiManager
import com.rk.lavadashboard.haptics.HapticEngine
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager
import com.rk.lavadashboard.ui.AppConfigStore
import com.rk.lavadashboard.ui.GameTurboLaunchOverlay
import com.rk.lavadashboard.ui.ThemeManager

/**
 * Ban-safe, Dimensity 7300 (MT6878) + Mali-G615 MC2 + 6GB RAM recommendation descriptor.
 * Uses exact display Hz divisors (e.g., 45 FPS @ 90Hz, 60 FPS @ 60Hz) to eliminate frame judder.
 */
private data class RecommendedPreset(
    val genreTag: String,
    val governorMode: Int,
    val refreshRate: Int,
    val renderScale: Float,
    val audioPreset: Int,
    val dndShield: Boolean,
    val inGameGuide: String
)

private fun resolveRecommendation(packageName: String): RecommendedPreset {
    val pkg = packageName.lowercase()
    return when {
        pkg.contains("callofduty") || pkg.contains("activision") -> RecommendedPreset(
            genreTag = "COMPETITIVE FPS",
            governorMode = PerformanceGovernor.MODE_TURBO,
            refreshRate = 90,
            renderScale = 0.85f,
            audioPreset = EsportsAudioEngine.PRESET_FOOTSTEPS,
            dndShield = true,
            inGameGuide = "In-Game: Graphics Low/Medium • Frame Rate Max/Ultra • AA Off"
        )
        pkg.contains("pubg") || pkg.contains("imobile") || pkg.contains("bgmi") -> RecommendedPreset(
            genreTag = "BATTLE ROYALE",
            governorMode = PerformanceGovernor.MODE_TURBO,
            refreshRate = 90,
            renderScale = 0.85f,
            audioPreset = EsportsAudioEngine.PRESET_FOOTSTEPS,
            dndShield = true,
            inGameGuide = "In-Game: Smooth Graphics • Extreme/90 FPS • Shadows Off"
        )
        pkg.contains("freefire") || pkg.contains("dts") -> RecommendedPreset(
            genreTag = "BATTLE ROYALE",
            governorMode = PerformanceGovernor.MODE_TURBO,
            refreshRate = 90,
            renderScale = 0.90f,
            audioPreset = EsportsAudioEngine.PRESET_FOOTSTEPS,
            dndShield = true,
            inGameGuide = "In-Game: Standard/Ultra • High FPS On • Shadow Off"
        )
        pkg.contains("deltaforce") || pkg.contains("dfm") || pkg.contains("arena") || pkg.contains("bloodstrike") -> RecommendedPreset(
            genreTag = "TACTICAL SHOOTER",
            governorMode = PerformanceGovernor.MODE_TURBO,
            refreshRate = 90,
            renderScale = 0.85f,
            audioPreset = EsportsAudioEngine.PRESET_FOOTSTEPS,
            dndShield = true,
            inGameGuide = "In-Game: Smooth/Balanced • Max Frame Rate • Bloom Off"
        )
        pkg.contains("mobile.legends") || pkg.contains("wildrift") || pkg.contains("hok") -> RecommendedPreset(
            genreTag = "5V5 MOBA",
            governorMode = PerformanceGovernor.MODE_TURBO,
            refreshRate = 120,
            renderScale = 0.90f,
            audioPreset = EsportsAudioEngine.PRESET_VOICE_CHAT,
            dndShield = true,
            inGameGuide = "In-Game: Medium/High • Ultra 120Hz Refresh • Outline On"
        )
        pkg.contains("wuthering") || pkg.contains("genshin") || pkg.contains("honkai") || pkg.contains("kingsroad") -> RecommendedPreset(
            genreTag = "HEAVY 3D / UE",
            governorMode = PerformanceGovernor.MODE_BALANCED,
            refreshRate = 90, // 45 FPS on 90Hz = clean 2:1 frame pacing
            renderScale = 0.75f,
            audioPreset = EsportsAudioEngine.PRESET_CINEMATIC,
            dndShield = true,
            inGameGuide = "In-Game: Low/Medium • 45 FPS (paired with 90Hz) • Motion Blur Off"
        )
        pkg.contains("winlator") || pkg.contains("dolphin") || pkg.contains("ppsspp") -> RecommendedPreset(
            genreTag = "EMULATION",
            governorMode = PerformanceGovernor.MODE_TURBO,
            refreshRate = 60,
            renderScale = 1.0f,
            audioPreset = EsportsAudioEngine.PRESET_BALANCED,
            dndShield = true,
            inGameGuide = "In-App: 60Hz VSync • Native Scale • Close Background Apps"
        )
        else -> RecommendedPreset(
            genreTag = "ESPORTS BALANCED",
            governorMode = PerformanceGovernor.MODE_BALANCED,
            refreshRate = 90,
            renderScale = 1.0f,
            audioPreset = EsportsAudioEngine.PRESET_BALANCED,
            dndShield = true,
            inGameGuide = "In-Game: Medium Graphics • 60–90 FPS • Adaptive Brightness Locked"
        )
    }
}

class GameProfileActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.applySystemBars(this)

        val pkgName = intent.getStringExtra("package_name") ?: ""
        val rawTitle = intent.getStringExtra("game_title") ?: ""
        val resolvedTitle = rawTitle.ifBlank {
            try {
                val ai = packageManager.getApplicationInfo(pkgName, 0)
                packageManager.getApplicationLabel(ai).toString()
            } catch (_: Exception) {
                "Game Profile"
            }
        }

        val initialProfile = GameProfileManager.loadProfile(this, pkgName, resolvedTitle)
        val recommendation = resolveRecommendation(pkgName)

        setContent {
            GameProfileScreen(
                pkgName = pkgName,
                title = resolvedTitle,
                initialProfile = initialProfile,
                recommendation = recommendation,
                onSave = { profile ->
                    GameProfileManager.saveProfile(this, profile)
                    Toast.makeText(this, "Profile saved for $resolvedTitle", Toast.LENGTH_SHORT).show()
                },
                onApplyAndLaunch = { profile ->
                    GameProfileManager.saveProfile(this, profile)
                    GameProfileManager.applyProfile(this, profile)
                    if (AppConfigStore.getBoolean(this, AppConfigStore.KEY_LAUNCH_ANIM, true)) {
                        GameTurboLaunchOverlay.launchWithAnimation(this, pkgName, resolvedTitle, null)
                    } else {
                        PerformanceGovernor.launchGameWithTurbo(this, pkgName)
                    }
                    finish()
                },
                onClose = { finish() }
            )
        }
    }
}

@Composable
private fun GameProfileScreen(
    pkgName: String,
    title: String,
    initialProfile: GameProfile,
    recommendation: RecommendedPreset,
    onSave: (GameProfile) -> Unit,
    onApplyAndLaunch: (GameProfile) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val isElevated = remember { PrivilegeManager.getInstance(context).isElevated }
    val themeMode = remember { ThemeManager.getActiveTheme(context) }
    val fontMode = remember { ThemeManager.getFontMode(context) }
    val rgbSpeedMs = remember { ThemeManager.getRgbCycleDurationMs(context) }

    val isRgb = themeMode == ThemeManager.THEME_RGB
    val infiniteTransition = rememberInfiniteTransition(label = "profRgb")
    val rgbHue by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = rgbSpeedMs.coerceIn(1200, 12000), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "profRgbHue"
    )

    val bgColor = Color(ThemeManager.getBackgroundColor(context))
    val surfaceColor = Color(ThemeManager.getSurfaceColor(context))
    val cardColor = Color(ThemeManager.getCardBackgroundColor(context))
    val borderColor = Color(ThemeManager.getCardBorderColor(context))
    val textPrimary = Color(ThemeManager.getTextPrimary(context))
    val textSecondary = Color(ThemeManager.getTextSecondary(context))
    val accentColor = if (isRgb) Color(ThemeManager.getRgbSpectrumColor(rgbHue)) else Color(ThemeManager.getAccentColor(context))

    val fontFamily = remember(fontMode) {
        when (fontMode) {
            ThemeManager.FONT_MONO -> FontFamily.Monospace
            ThemeManager.FONT_SERIF -> FontFamily.Serif
            else -> FontFamily.SansSerif
        }
    }

    var governorMode by remember { mutableIntStateOf(initialProfile.governorMode) }
    var refreshRate by remember { mutableIntStateOf(initialProfile.refreshRate) }
    var renderScale by remember { mutableFloatStateOf(initialProfile.fsrScale) }
    var dpi by remember { mutableIntStateOf(initialProfile.dpi) }
    var dndShield by remember { mutableStateOf(initialProfile.dndShield) }
    var audioPreset by remember { mutableIntStateOf(initialProfile.audioPreset) }

    fun buildCurrentProfile(): GameProfile = GameProfile(
        packageName = pkgName,
        title = title,
        refreshRate = refreshRate,
        dpi = dpi,
        fsrScale = renderScale,
        governorMode = governorMode,
        touchBoost = false,         // Removed gimmick
        fpsgoLock = (governorMode == PerformanceGovernor.MODE_TURBO),
        dndShield = dndShield,
        audioPreset = audioPreset,
        hapticTransducer = false,   // Removed gimmick
        hyperEngineBoost = false    // Removed unverified flag
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .safeDrawingPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        // Header Row (Full Unclipped Title)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LAVA // PER-GAME PROFILE  •  ${recommendation.genreTag}",
                    color = accentColor,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.0.sp,
                    fontFamily = fontFamily
                )
                Text(
                    text = title,
                    color = textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontFamily = fontFamily
                )
                Text(
                    text = pkgName,
                    color = textSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(cardColor)
                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                    .clickable {
                        if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                        onClose()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("✕", color = accentColor, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = borderColor, thickness = 1.dp)
        Spacer(modifier = Modifier.height(10.dp))

        // Two-Column Landscape Body
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Left Column (~45%): Recommended Engine + Standard Controls
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Smart [RECOMMENDED] Preset Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.10f))
                        .border(1.5.dp, accentColor, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accentColor)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "RECOMMENDED",
                                color = Color(ThemeManager.getOnAccentTextColor(context)),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                fontFamily = fontFamily
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Dimensity 7300 Tuned",
                            color = textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }

                    Text(
                        text = recommendation.inGameGuide,
                        color = textSecondary,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        fontFamily = fontFamily
                    )

                    Button(
                        onClick = {
                            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                            governorMode = recommendation.governorMode
                            refreshRate = recommendation.refreshRate
                            renderScale = recommendation.renderScale
                            audioPreset = recommendation.audioPreset
                            dndShield = recommendation.dndShield
                            dpi = GamingDpiManager.DEFAULT_DPI
                            Toast.makeText(context, "Applied Dimensity 7300 recommended preset", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.fillMaxWidth().height(34.dp)
                    ) {
                        Text(
                            text = "APPLY RECOMMENDED PRESET",
                            color = Color(ThemeManager.getOnAccentTextColor(context)),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }

                // Auto Gaming DND Shield
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardColor)
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto Gaming DND Shield", color = textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Text("Silences incoming banners while playing", color = textSecondary, fontSize = 10.sp, fontFamily = fontFamily)
                    }
                    Switch(
                        checked = dndShield,
                        onCheckedChange = {
                            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                            dndShield = it
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor)
                    )
                }

                // Audio Equalizer Preset
                ProfileOptionGroup(
                    label = "ESPORTS AUDIO EQUALIZER",
                    options = listOf(
                        "Off" to -1,
                        "Footsteps" to EsportsAudioEngine.PRESET_FOOTSTEPS,
                        "Voice" to EsportsAudioEngine.PRESET_VOICE_CHAT,
                        "Cinematic" to EsportsAudioEngine.PRESET_CINEMATIC
                    ),
                    selectedValue = audioPreset,
                    cardColor = cardColor,
                    borderColor = borderColor,
                    accentColor = accentColor,
                    textPrimary = textPrimary,
                    fontFamily = fontFamily,
                    onSelect = { audioPreset = it }
                )
            }

            // Right Column (~55%): Elevated System Tuning (Shizuku / ADB)
            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "SYSTEM PERFORMANCE TUNING",
                        color = accentColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp,
                        fontFamily = fontFamily,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (isElevated) "SHIZUKU / ADB ACTIVE" else "NEEDS SHIZUKU UID 2000",
                        color = if (isElevated) accentColor else Color(0xFFFFB74D),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }

                ProfileOptionGroup(
                    label = "POWER PROFILE",
                    options = listOf(
                        "Eco (Cool)" to PerformanceGovernor.MODE_ECO,
                        "Balanced" to PerformanceGovernor.MODE_BALANCED,
                        "Turbo" to PerformanceGovernor.MODE_TURBO
                    ),
                    selectedValue = governorMode,
                    cardColor = cardColor,
                    borderColor = borderColor,
                    accentColor = accentColor,
                    textPrimary = textPrimary,
                    fontFamily = fontFamily,
                    onSelect = { governorMode = it }
                )

                ProfileOptionGroup(
                    label = "DISPLAY REFRESH TARGET",
                    options = listOf("60Hz" to 60, "90Hz" to 90, "120Hz" to 120),
                    selectedValue = refreshRate,
                    cardColor = cardColor,
                    borderColor = borderColor,
                    accentColor = accentColor,
                    textPrimary = textPrimary,
                    fontFamily = fontFamily,
                    onSelect = { refreshRate = it }
                )

                ProfileOptionGroup(
                    label = "GAMEMANAGER RENDER SCALE (BAN-SAFE)",
                    options = listOf("100%" to 1.0f, "90%" to 0.90f, "85%" to 0.85f, "75%" to 0.75f),
                    selectedValue = renderScale,
                    cardColor = cardColor,
                    borderColor = borderColor,
                    accentColor = accentColor,
                    textPrimary = textPrimary,
                    fontFamily = fontFamily,
                    onSelect = { renderScale = it }
                )

                ProfileOptionGroup(
                    label = "GAMING DPI (WM DENSITY)",
                    options = listOf("480 (Native)" to 480, "440" to 440, "400" to 400, "360" to 360),
                    selectedValue = dpi,
                    cardColor = cardColor,
                    borderColor = borderColor,
                    accentColor = accentColor,
                    textPrimary = textPrimary,
                    fontFamily = fontFamily,
                    onSelect = { dpi = it }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Bottom Action Bar (Theme-Synced)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = {
                    if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                    onSave(buildCurrentProfile())
                },
                modifier = Modifier.weight(0.4f).height(42.dp),
                shape = RoundedCornerShape(11.dp)
            ) {
                Text("SAVE PROFILE", color = textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            }

            Button(
                onClick = {
                    if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).heavyClick()
                    onApplyAndLaunch(buildCurrentProfile())
                },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                modifier = Modifier.weight(0.6f).height(42.dp),
                shape = RoundedCornerShape(11.dp)
            ) {
                Text(
                    text = "▶  APPLY & LAUNCH",
                    color = Color(ThemeManager.getOnAccentTextColor(context)),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    fontFamily = fontFamily
                )
            }
        }
    }
}

@Composable
private fun <T> ProfileOptionGroup(
    label: String,
    options: List<Pair<String, T>>,
    selectedValue: T,
    cardColor: Color,
    borderColor: Color,
    accentColor: Color,
    textPrimary: Color,
    fontFamily: FontFamily,
    onSelect: (T) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            color = textPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            fontFamily = fontFamily
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (title, value) ->
                val selected = value == selectedValue
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accentColor.copy(alpha = 0.18f) else Color.Transparent)
                        .border(if (selected) 1.5.dp else 1.dp, if (selected) accentColor else borderColor, RoundedCornerShape(8.dp))
                        .clickable {
                            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).tick()
                            onSelect(value)
                        }
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (selected) accentColor else textPrimary,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontFamily = fontFamily
                    )
                }
            }
        }
    }
}
