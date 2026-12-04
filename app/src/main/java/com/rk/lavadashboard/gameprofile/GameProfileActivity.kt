package com.rk.lavadashboard.gameprofile

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rk.lavadashboard.PerformanceGovernor
import com.rk.lavadashboard.audio.EsportsAudioEngine
import com.rk.lavadashboard.display.GamingDpiManager
import com.rk.lavadashboard.haptics.HapticEngine
import com.rk.lavadashboard.intelligence.BanRiskClassifier
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager
import com.rk.lavadashboard.ui.AppConfigStore
import com.rk.lavadashboard.ui.GameTurboLaunchOverlay
import com.rk.lavadashboard.ui.ThemeManager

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
        val recommendation = GameProfileCatalog.getProfile(this, pkgName).toRecommendedPreset()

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
                    val launch = Runnable {
                        PerformanceGovernor.launchGameWithTurbo(this, pkgName) {
                            GameProfileManager.applyProfile(this, profile)
                        }
                        finish()
                    }
                    if (AppConfigStore.getBoolean(this, AppConfigStore.KEY_LAUNCH_ANIM, true)) {
                        GameTurboLaunchOverlay.launchGameWithOverdrive(this, pkgName, resolvedTitle, null, launch)
                    } else {
                        launch.run()
                    }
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
    val isElevated = remember { PrivilegeManager.getInstance(context).isElevated() }
    val themeMode = remember { ThemeManager.getActiveTheme(context) }
    val fontMode = remember { ThemeManager.getFontMode(context) }
    val rgbSpeedMs = remember { ThemeManager.getRgbCycleDurationMs(context) }

    val accentColor = if (themeMode == ThemeManager.THEME_RGB) {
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
        Color(ThemeManager.getRgbSpectrumColor(rgbHue))
    } else {
        Color(ThemeManager.getAccentColor(context))
    }

    val bgColor = Color(ThemeManager.getBackgroundColor(context))
    val cardColor = Color(ThemeManager.getCardBackgroundColor(context))
    val borderColor = Color(ThemeManager.getCardBorderColor(context))
    val textPrimary = Color(ThemeManager.getTextPrimary(context))
    val textSecondary = Color(ThemeManager.getTextSecondary(context))

    val fontFamily = remember(fontMode) {
        when (fontMode) {
            ThemeManager.FONT_MONO -> FontFamily.Monospace
            ThemeManager.FONT_SERIF -> FontFamily.Serif
            else -> FontFamily.SansSerif
        }
    }

    var governorMode by rememberSaveable(pkgName) { mutableIntStateOf(initialProfile.governorMode) }
    var refreshRate by rememberSaveable(pkgName) { mutableIntStateOf(initialProfile.refreshRate) }
    var renderScale by rememberSaveable(pkgName) { mutableFloatStateOf(initialProfile.fsrScale) }
    var dpi by rememberSaveable(pkgName) { mutableIntStateOf(initialProfile.dpi) }
    var dndShield by rememberSaveable(pkgName) { mutableStateOf(initialProfile.dndShield) }
    var audioPreset by rememberSaveable(pkgName) { mutableIntStateOf(initialProfile.audioPreset) }

    var launchPending by remember { mutableStateOf(false) }
    var savedOptionsExpanded by rememberSaveable(pkgName) { mutableStateOf(false) }
    var riskResult by remember(pkgName) { mutableStateOf<BanRiskClassifier.RiskResult?>(null) }
    var tuningReport by remember(pkgName) { mutableStateOf<SmartTuningAnalyzer.AdaptiveTuningReport?>(null) }
    val adpfStatus = remember(pkgName) { SmartTuningAnalyzer.readLiveThermalHeadroom(context) }

    LaunchedEffect(pkgName) {
        BanRiskClassifier.classifyAsync(context, pkgName) { result ->
            riskResult = result
        }
        SmartTuningAnalyzer.analyzeForPackageAsync(
            context = context,
            packageName = pkgName,
            baselineTargetFps = GameProfileCatalog.getProfile(context, pkgName).targetFps,
            baselineDisplayHz = initialProfile.refreshRate,
            baselineRenderScale = initialProfile.fsrScale,
            baselineGovernorMode = initialProfile.governorMode,
            gameTitle = title
        ) { report ->
            tuningReport = report
        }
    }

    fun buildCurrentProfile(): GameProfile = initialProfile.copy(
        refreshRate = refreshRate,
        dpi = dpi,
        fsrScale = renderScale,
        governorMode = governorMode,
        dndShield = dndShield,
        audioPreset = audioPreset
    )

    val primaryOptions: @Composable () -> Unit = {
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
            label = "GAMING DPI (WM DENSITY)",
            options = listOf("Default" to GamingDpiManager.DEFAULT_DPI, "440" to 440, "400" to 400, "360" to 360),
            selectedValue = dpi,
            cardColor = cardColor,
            borderColor = borderColor,
            accentColor = accentColor,
            textPrimary = textPrimary,
            fontFamily = fontFamily,
            onSelect = { dpi = it }
        )
        Text(
            if (isElevated) "Launch requests the power mode and DPI. Refresh changes depend on system permission."
            else "Launch requests the power mode. Live DPI requires elevated access.",
            color = textSecondary, fontFamily = fontFamily, fontSize = 12.sp
        )
    }
    val additionalOptions: @Composable () -> Unit = {
        // ADAPTIVE TUNING ADVISOR (ADPF Thermal Headroom + Room Session Bottleneck)
        val adpfChipColor = when {
            adpfStatus.isThrottleRisk -> Color(0xFFFF1744)
            adpfStatus.label == "WARM" -> Color(0xFFFFB300)
            adpfStatus.label == "COOL" -> Color(0xFF00E676)
            else -> textSecondary
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(cardColor)
                .border(1.5.dp, accentColor, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "ADAPTIVE TUNING ADVISOR",
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    fontFamily = fontFamily
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(adpfChipColor.copy(alpha = 0.16f))
                        .border(1.dp, adpfChipColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "ADPF: ${adpfStatus.label}",
                        color = adpfChipColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
            }

            val hasProAccess = remember {
                com.rk.lavadashboard.billing.EntitlementManager.isProOrTrialActive(context)
            }
            val report = tuningReport
            if (!hasProAccess) {
                Text(
                    text = "PRO FEATURE LOCKED -- Unlock Pro Lifetime to view ADPF telemetry tuning recommendations and apply 1-tap adaptive presets.",
                    color = textSecondary,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontFamily = fontFamily
                )
                Button(
                    onClick = {
                        if (AppConfigStore.isHapticsEnabled(context)) {
                            HapticEngine.getInstance(context).click()
                        }
                        com.rk.lavadashboard.billing.EntitlementManager.openUnlockScreen(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "UNLOCK PRO FOR ADAPTIVE ADVISOR",
                        color = Color(ThemeManager.getOnAccentTextColor(context)),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
            } else if (report == null) {
                Text(
                    text = "Analyzing recent match telemetry...",
                    color = textSecondary,
                    fontSize = 11.sp,
                    fontFamily = fontFamily
                )
            } else {
                Text(
                    text = report.summaryHeadline,
                    color = textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Text(
                    text = report.boosterRecommendation,
                    color = textSecondary,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    fontFamily = fontFamily
                )
                Text(
                    text = report.inGameRecommendation,
                    color = textSecondary,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    fontFamily = fontFamily
                )
                if (report.bottleneck != SmartTuningAnalyzer.BottleneckType.NO_DATA
                    && report.bottleneck != SmartTuningAnalyzer.BottleneckType.OPTIMAL) {
                    Button(
                        onClick = {
                            if (AppConfigStore.isHapticsEnabled(context)) {
                                HapticEngine.getInstance(context).click()
                            }
                            governorMode = report.suggestedGovernorMode
                            refreshRate = report.suggestedRefreshRate
                            renderScale = report.suggestedRenderScale
                            val updated = initialProfile.copy(
                                refreshRate = report.suggestedRefreshRate,
                                dpi = dpi,
                                fsrScale = report.suggestedRenderScale,
                                governorMode = report.suggestedGovernorMode,
                                dndShield = dndShield,
                                audioPreset = audioPreset
                            )
                            onSave(updated)
                            Toast.makeText(context, "Adaptive tuning applied and saved", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "APPLY SUGGESTED TUNING",
                            color = Color(ThemeManager.getOnAccentTextColor(context)),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
        }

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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                Text(
                    text = "Hardware Profile Tuned",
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
                    Toast.makeText(context, "Recommended values selected", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                shape = RoundedCornerShape(9.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(
                    text = "Use recommended values",
                    color = Color(ThemeManager.getOnAccentTextColor(context)),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }
        OutlinedButton(
            onClick = { savedOptionsExpanded = !savedOptionsExpanded },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text(if (savedOptionsExpanded) "Hide saved preferences" else "Show saved preferences",
                color = textPrimary, fontFamily = fontFamily)
        }
        AnimatedVisibility(savedOptionsExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Refresh target, render scale, DND and audio are saved with this profile.",
                    color = textSecondary, fontFamily = fontFamily, fontSize = 12.sp)
                // Gaming DND preference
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
                        Text("Gaming DND preference", color = textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                        Text("Saved with this profile", color = textSecondary, fontSize = 10.sp, fontFamily = fontFamily)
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
                    label = "RENDER SCALE",
                    options = listOf("100%" to 1.0f, "90%" to 0.90f, "85%" to 0.85f, "75%" to 0.75f),
                    selectedValue = renderScale,
                    cardColor = cardColor,
                    borderColor = borderColor,
                    accentColor = accentColor,
                    textPrimary = textPrimary,
                    fontFamily = fontFamily,
                    onSelect = { renderScale = it }
                )
            }
        }
    }
    val launchButton: @Composable (Modifier) -> Unit = { modifier ->
        Button(
            onClick = {
                if (!launchPending) {
                    launchPending = true
                    if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).heavyClick()
                    onApplyAndLaunch(buildCurrentProfile())
                }
            },
            enabled = !launchPending,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = Color(ThemeManager.getOnAccentTextColor(context))
            ),
            modifier = modifier.heightIn(min = 48.dp),
            shape = RoundedCornerShape(11.dp)
        ) {
            Text(if (launchPending) "Launching…" else "Apply Display & Launch", fontFamily = fontFamily)
        }
    }
    val saveButton: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedButton(
            onClick = {
                if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                onSave(buildCurrentProfile())
            },
            enabled = !launchPending,
            modifier = modifier.heightIn(min = 48.dp),
            shape = RoundedCornerShape(11.dp)
        ) {
            Text("Save Profile", color = textPrimary, fontFamily = fontFamily)
        }
    }

    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        Modifier.fillMaxSize().background(bgColor).safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        val twoColumns = maxWidth >= 620.dp && fontScale <= 1.3f
        val stackActions = maxWidth < 350.dp || (maxWidth < 550.dp && fontScale > 1.3f)
        val scrollActions = maxHeight < (if (stackActions) 220.dp else 160.dp)
        val actions: @Composable () -> Unit = {
            if (stackActions) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    launchButton(Modifier.fillMaxWidth())
                    saveButton(Modifier.fillMaxWidth())
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    saveButton(Modifier.weight(0.4f))
                    launchButton(Modifier.weight(0.6f))
                }
            }
        }
        val header: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(recommendation.genreTag, color = accentColor, fontFamily = fontFamily)
                        riskResult?.let { risk ->
                            val badgeColor = when (risk.tier) {
                                BanRiskClassifier.RiskTier.TIER_1_SAFE -> Color(0xFF00E676)
                                BanRiskClassifier.RiskTier.TIER_2_ONLINE -> Color(0xFFFFB300)
                                BanRiskClassifier.RiskTier.TIER_3_STRICT -> Color(0xFFFF1744)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(badgeColor.copy(alpha = 0.16f))
                                    .border(1.dp, badgeColor, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${risk.tier.code}: ${risk.tier.badgeLabel}",
                                    color = badgeColor,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily
                                )
                            }
                        }
                    }
                    Text(title, color = textPrimary, fontSize = 18.sp,
                        fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                    riskResult?.let { risk ->
                        Text(
                            text = risk.tier.guidance,
                            color = textSecondary,
                            fontSize = 10.5.sp,
                            fontFamily = fontFamily
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Close", color = textPrimary, fontFamily = fontFamily)
                }
            }
        }

        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (twoColumns && !scrollActions) {
                header()
                HorizontalDivider(color = borderColor)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) { primaryOptions() }
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) { additionalOptions() }
                }
            } else {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    header()
                    if (scrollActions) actions()
                    primaryOptions()
                    additionalOptions()
                }
            }
            if (!scrollActions) actions()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (title, value) ->
                val selected = value == selectedValue
                val selectionOpacity by animateFloatAsState(
                    targetValue = if (selected) 0.18f else 0f,
                    animationSpec = tween(140),
                    label = "Profile selection"
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = selectionOpacity))
                        .border(if (selected) 1.5.dp else 1.dp, if (selected) accentColor else borderColor, RoundedCornerShape(8.dp))
                        .selectable(selected = selected, role = Role.RadioButton) {
                            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).tick()
                            onSelect(value)
                        }
                        .padding(vertical = 8.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (selected) accentColor else textPrimary,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = fontFamily
                    )
                }
            }
        }
    }
}
