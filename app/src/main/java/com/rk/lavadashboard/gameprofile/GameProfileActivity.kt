package com.rk.lavadashboard.gameprofile

import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.rk.lavadashboard.haptics.HapticEngine
import com.rk.lavadashboard.PerformanceGovernor
import com.rk.lavadashboard.audio.EsportsAudioEngine
import com.rk.lavadashboard.ui.GameTurboLaunchOverlay
import com.rk.lavadashboard.ui.ThemeManager

class GameProfileActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pkgName = intent.getStringExtra("package_name") ?: ""
        val title = intent.getStringExtra("game_title") ?: "Game Profile"

        var gameIcon: Drawable? = null
        try {
            gameIcon = packageManager.getApplicationIcon(pkgName)
        } catch (_: Exception) {}

        val initialProfile = GameProfileManager.loadProfile(this, pkgName, title)

        // Pull active dynamic colors from ThemeManager
        val bgColor = Color(ThemeManager.getBackgroundColor(this))
        val cardBg = Color(ThemeManager.getCardBackgroundColor(this))
        val accentColor = Color(ThemeManager.getAccentColor(this))
        val accentSecondary = Color(ThemeManager.getAccentSecondary(this))
        val textPrimary = Color(ThemeManager.getTextPrimary(this))
        val textSecondary = Color(ThemeManager.getTextSecondary(this))

        setContent {
            var refreshRate by remember { mutableStateOf(initialProfile.refreshRate) }
            var dpi by remember { mutableStateOf(initialProfile.dpi) }
            var fsrScale by remember { mutableStateOf(initialProfile.fsrScale) }
            var governorMode by remember { mutableStateOf(initialProfile.governorMode) }
            var touchBoost by remember { mutableStateOf(initialProfile.touchBoost) }
            var fpsgoLock by remember { mutableStateOf(initialProfile.fpsgoLock) }
            var dndShield by remember { mutableStateOf(initialProfile.dndShield) }
            var audioPreset by remember { mutableStateOf(initialProfile.audioPreset) }
            var hapticTransducer by remember { mutableStateOf(initialProfile.hapticTransducer) }
            var hyperEngineBoost by remember { mutableStateOf(initialProfile.hyperEngineBoost) }

            Surface(
                modifier = Modifier.fillMaxSize(),
                color = bgColor
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    // Header Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LAVA // PER-GAME PROFILE",
                                color = accentColor,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = title,
                                color = textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = pkgName,
                                color = textSecondary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        // Close button "X"
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
                                .clickable {
                                    HapticEngine.getInstance(this@GameProfileActivity).click()
                                    finish()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "X",
                                color = Color(0xFFFF5252),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Scrollable Tuning Sections
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Section 1: Display & Graphics
                        CardSection(
                            title = "DISPLAY & RENDERING ENGINE",
                            cardBg = cardBg,
                            accentColor = accentColor,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        ) {
                            // Refresh Rate
                            Text(
                                text = "Display Refresh Rate: ${refreshRate}Hz",
                                color = textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(60, 90, 120).forEach { hz ->
                                    SelectChip(
                                        label = "${hz}Hz",
                                        selected = (refreshRate == hz),
                                        accentColor = accentColor,
                                        modifier = Modifier.weight(1f)
                                    ) { refreshRate = hz }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // FSR Render Downscale
                            val pct = Math.round(fsrScale * 100f)
                            Text(
                                text = "FSR Render Scale: $pct% (GPU Relief: ${100 - pct}%)",
                                color = textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    1.00f to "100%",
                                    0.90f to "90%",
                                    0.85f to "85%",
                                    0.75f to "75%"
                                ).forEach { (scale, label) ->
                                    SelectChip(
                                        label = label,
                                        selected = Math.abs(fsrScale - scale) < 0.02f,
                                        accentColor = accentColor,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        fsrScale = scale
                                        if (scale < 1.0f) {
                                            PerformanceGovernor.ensurePrivilegeForFeature(this@GameProfileActivity, "FSR Downscale")
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Gaming DPI / FOV
                            Text(
                                text = "Gaming DPI: $dpi DPI",
                                color = textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    360 to "360",
                                    420 to "420",
                                    480 to "480",
                                    540 to "540",
                                    600 to "600"
                                ).forEach { (d, label) ->
                                    SelectChip(
                                        label = label,
                                        selected = (dpi == d),
                                        accentColor = accentSecondary,
                                        modifier = Modifier.weight(1f)
                                    ) { dpi = d }
                                }
                            }
                        }

                        // Section 2: Hardware Performance Profiles
                        CardSection(
                            title = "HARDWARE GOVERNOR & KERNEL",
                            cardBg = cardBg,
                            accentColor = accentColor,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        ) {
                            Text(
                                text = "Active Hardware Profile",
                                color = textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    PerformanceGovernor.MODE_TURBO to "TURBO",
                                    PerformanceGovernor.MODE_BALANCED to "BALANCED",
                                    PerformanceGovernor.MODE_ECO to "ECO (60Hz)"
                                ).forEach { (mode, label) ->
                                    SelectChip(
                                        label = label,
                                        selected = (governorMode == mode),
                                        accentColor = if (mode == PerformanceGovernor.MODE_TURBO) Color(0xFFFF1744) else accentColor,
                                        modifier = Modifier.weight(1f)
                                    ) { governorMode = mode }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            ToggleRow(
                                label = "FPSGO Kernel Governor Lock",
                                sublabel = "Locks MediaTek frame pacing pipeline for minimal jitter",
                                checked = fpsgoLock,
                                accentColor = accentColor,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            ) {
                                fpsgoLock = it
                                if (it) {
                                    PerformanceGovernor.ensurePrivilegeForFeature(this@GameProfileActivity, "FPSGO Kernel Lock")
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            ToggleRow(
                                label = "Esports Touch Booster (250ms)",
                                sublabel = "Accelerates touch tap latency to esports standard",
                                checked = touchBoost,
                                accentColor = accentColor,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            ) { touchBoost = it }

                            Spacer(modifier = Modifier.height(4.dp))

                            ToggleRow(
                                label = "MediaTek HyperEngine Acceleration",
                                sublabel = "Allocates maximum memory and bandwidth to foreground game",
                                checked = hyperEngineBoost,
                                accentColor = Color(0xFFFF1744),
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            ) { hyperEngineBoost = it }
                        }

                        // Section 3: Audio & In-Game Focus
                        CardSection(
                            title = "AUDIO & MATCH FOCUS",
                            cardBg = cardBg,
                            accentColor = accentColor,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        ) {
                            Text(
                                text = "3D Esports Audio Preset",
                                color = textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    -1 to "OFF",
                                    EsportsAudioEngine.PRESET_FOOTSTEPS to "STEPS",
                                    EsportsAudioEngine.PRESET_CINEMATIC to "CINEMA",
                                    EsportsAudioEngine.PRESET_VOICE_CHAT to "VOICE",
                                    EsportsAudioEngine.PRESET_BALANCED to "BALANCED"
                                ).forEach { (preset, label) ->
                                    SelectChip(
                                        label = label,
                                        selected = (audioPreset == preset),
                                        accentColor = Color(0xFF00E5FF),
                                        modifier = Modifier.weight(1f)
                                    ) { audioPreset = preset }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            ToggleRow(
                                label = "Auto Gaming DND Shield",
                                sublabel = "Silences incoming heads-up banners while playing",
                                checked = dndShield,
                                accentColor = Color(0xFF00E676),
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            ) { dndShield = it }
                        }

                        // Section 4: Tactile & Haptic Engine
                        CardSection(
                            title = "TACTILE & HAPTIC ENGINE",
                            cardBg = cardBg,
                            accentColor = accentColor,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        ) {
                            ToggleRow(
                                label = "In-Game 3D Audio-Haptics",
                                sublabel = "Translates low-frequency bass & gunfire audio into physical vibration pulses",
                                checked = hapticTransducer,
                                accentColor = Color(0xFFFF1744),
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            ) { hapticTransducer = it }
                        }
                    }

                    // Bottom Action Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // SAVE PROFILE
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .background(Color(0xFF1B252B), RoundedCornerShape(12.dp))
                                .border(1.dp, Color(0xFF354449), RoundedCornerShape(12.dp))
                                .clickable {
                                    HapticEngine.getInstance(this@GameProfileActivity).click()
                                    val updated = GameProfile(
                                        packageName = pkgName,
                                        title = title,
                                        refreshRate = refreshRate,
                                        dpi = dpi,
                                        fsrScale = fsrScale,
                                        governorMode = governorMode,
                                        touchBoost = touchBoost,
                                        fpsgoLock = fpsgoLock,
                                        dndShield = dndShield,
                                        audioPreset = audioPreset,
                                        hapticTransducer = hapticTransducer,
                                        hyperEngineBoost = hyperEngineBoost
                                    )
                                    GameProfileManager.saveProfile(this@GameProfileActivity, updated)
                                    Toast.makeText(this@GameProfileActivity, "Profile Saved for $title", Toast.LENGTH_SHORT).show()
                                    finish()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "SAVE PROFILE",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        // APPLY & LAUNCH
                        Box(
                            modifier = Modifier
                                .weight(1.3f)
                                .height(46.dp)
                                .background(Color(0xFF8B0000), RoundedCornerShape(12.dp))
                                .border(1.2.dp, Color(0xFFFF3D00), RoundedCornerShape(12.dp))
                            .clickable {
                                    HapticEngine.getInstance(this@GameProfileActivity).heavyClick()
                                    val updated = GameProfile(
                                        packageName = pkgName,
                                        title = title,
                                        refreshRate = refreshRate,
                                        dpi = dpi,
                                        fsrScale = fsrScale,
                                        governorMode = governorMode,
                                        touchBoost = touchBoost,
                                        fpsgoLock = fpsgoLock,
                                        dndShield = dndShield,
                                        audioPreset = audioPreset,
                                        hapticTransducer = hapticTransducer,
                                        hyperEngineBoost = hyperEngineBoost
                                    )
                                    GameProfileManager.saveProfile(this@GameProfileActivity, updated)
                                    GameProfileManager.applyProfile(this@GameProfileActivity, updated)
                                    GameTurboLaunchOverlay.launchGameWithOverdrive(
                                        this@GameProfileActivity,
                                        pkgName,
                                        title,
                                        gameIcon
                                    ) {
                                        finish()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "APPLY & LAUNCH",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CardSection(
    title: String,
    cardBg: Color,
    accentColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardBg, RoundedCornerShape(14.dp))
            .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Text(
            text = title,
            color = accentColor,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        content()
    }
}

@Composable
fun SelectChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .height(34.dp)
            .background(
                if (selected) accentColor.copy(alpha = 0.25f) else Color(0x11FFFFFF),
                RoundedCornerShape(8.dp)
            )
            .border(
                1.dp,
                if (selected) accentColor else Color(0x22888888),
                RoundedCornerShape(8.dp)
            )
            .clickable {
                HapticEngine.getInstance(context).tick()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) accentColor else Color(0xFFCFD8DC),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ToggleRow(
    label: String,
    sublabel: String,
    checked: Boolean,
    accentColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                HapticEngine.getInstance(context).click()
                onCheckedChange(!checked)
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = sublabel,
                color = textSecondary,
                fontSize = 10.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = {
                HapticEngine.getInstance(context).click()
                onCheckedChange(it)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = Color(0xFF90A4AE),
                uncheckedTrackColor = Color(0xFF263238)
            )
        )
    }
}
