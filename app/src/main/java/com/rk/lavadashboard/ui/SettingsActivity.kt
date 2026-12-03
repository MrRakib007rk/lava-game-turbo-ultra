package com.rk.lavadashboard.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rk.lavadashboard.BuildConfig
import com.rk.lavadashboard.LegalPolicyDialog
import com.rk.lavadashboard.haptics.HapticEngine
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager
import com.rk.lavadashboard.telemetry.privilege.PrivilegeMode
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class SettingsActivity : ComponentActivity() {

    private val ioExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.applySystemBars(this)

        setContent {
            SettingsScreen(
                onThemeOrLayoutChanged = {
                    ThemeManager.applySystemBars(this)
                    setResult(Activity.RESULT_OK)
                },
                onCheckUpdates = { callback -> checkForUpdates(callback) },
                onBack = { finish() }
            )
        }
    }

    private fun checkForUpdates(onResult: (String) -> Unit) {
        val endpoint = AppConfigStore.getString(this, AppConfigStore.KEY_UPDATE_URL, "").trim()
        if (endpoint.isEmpty()) {
            onResult("v2.1 (Build 4) installed. Configure a GitHub Releases JSON URL to enable OTA checks.")
            return
        }
        ioExecutor.execute {
            try {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4000
                    readTimeout = 4000
                    requestMethod = "GET"
                }
                val code = conn.responseCode
                conn.disconnect()
                val msg = if (code in 200..299) {
                    "Connected to release server (HTTP $code). Current: v2.1 (Build 4)."
                } else {
                    "Update check returned HTTP $code."
                }
                runOnUiThread { onResult(msg) }
            } catch (e: Exception) {
                runOnUiThread { onResult("Update check failed: ${e.message ?: "Network unavailable"}") }
            }
        }
    }

    override fun onDestroy() {
        ioExecutor.shutdownNow()
        super.onDestroy()
    }
}

private enum class SettingsCategory(val title: String, val badge: String) {
    FEATURES("Features", "ON/OFF"),
    APPEARANCE("Appearance", "THEME"),
    GAME_SPACE("Game Space", "UI"),
    PRIVILEGE("Privilege & Root", "SYS"),
    ABOUT("About & Legal", "INFO")
}

@Composable
private fun SettingsScreen(
    onThemeOrLayoutChanged: () -> Unit,
    onCheckUpdates: ((String) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(SettingsCategory.FEATURES) }
    var themeVersion by remember { mutableIntStateOf(ThemeManager.getActiveTheme(context)) }
    var fontVersion by remember { mutableIntStateOf(ThemeManager.getFontMode(context)) }
    var rgbSpeedMs by remember { mutableIntStateOf(ThemeManager.getRgbCycleDurationMs(context)) }
    var privMode by remember { mutableStateOf(PrivilegeManager.getInstance(context).currentMode) }

    val theme = lavaComposeTheme(themeVersion, fontVersion, rgbSpeedMs)
    val bgColor = theme.background
    val surfaceColor = theme.surface
    val cardColor = theme.card
    val borderColor = theme.border
    val textPrimary = theme.textPrimary
    val textSecondary = theme.textSecondary
    val accentColor = theme.accent
    val secondaryAccent = theme.secondaryAccent
    val fontFamily = theme.fontFamily

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .safeDrawingPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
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
                text = "GAME TURBO SETTINGS",
                color = textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                fontFamily = fontFamily,
                modifier = Modifier.weight(1f)
            )

            val tierLabel = when (privMode) {
                PrivilegeMode.ROOT -> "ROOT (UID 0)"
                PrivilegeMode.BUILT_IN_ADB -> "ADB DAEMON"
                PrivilegeMode.SHIZUKU -> "SHIZUKU (UID 2000)"
                else -> "STANDARD API"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(1.dp, accentColor, RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(tierLabel, color = accentColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, fontFamily = fontFamily)
            }
        }

        HorizontalDivider(color = borderColor, thickness = 1.dp)

        Row(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .weight(0.28f)
                    .fillMaxHeight()
                    .background(surfaceColor.copy(alpha = 0.85f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(SettingsCategory.entries.size) { index ->
                    val cat = SettingsCategory.entries[index]
                    val active = cat == selectedCategory
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) accentColor.copy(alpha = 0.16f) else Color.Transparent)
                            .border(if (active) 1.5.dp else 1.dp, if (active) accentColor else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable {
                                if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).tick()
                                selectedCategory = cat
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = cat.title,
                            color = if (active) accentColor else textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontFamily = fontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(cat.badge, color = if (active) accentColor else textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                    }
                }
            }

            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(borderColor))

            Box(modifier = Modifier.weight(0.72f).fillMaxHeight().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Crossfade(targetState = selectedCategory, label = "settingsPane") { category ->
                    when (category) {
                        SettingsCategory.FEATURES -> FeaturesPane(cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily)
                        SettingsCategory.APPEARANCE -> AppearancePane(
                            activeTheme = themeVersion,
                            activeFont = fontVersion,
                            rgbSpeedMs = rgbSpeedMs,
                            cardColor = cardColor,
                            borderColor = borderColor,
                            accentColor = accentColor,
                            secondaryAccent = secondaryAccent,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            fontFamily = fontFamily,
                            onSelectTheme = { newTheme ->
                                ThemeManager.setActiveTheme(context, newTheme)
                                themeVersion = newTheme
                                onThemeOrLayoutChanged()
                            },
                            onSelectFont = { newFont ->
                                ThemeManager.setFontMode(context, newFont)
                                fontVersion = newFont
                                onThemeOrLayoutChanged()
                            },
                            onSelectRgbSpeed = { newSpeed ->
                                ThemeManager.setRgbCycleDurationMs(context, newSpeed)
                                rgbSpeedMs = newSpeed
                                onThemeOrLayoutChanged()
                            }
                        )
                        SettingsCategory.GAME_SPACE -> GameSpacePane(cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily, onThemeOrLayoutChanged)
                        SettingsCategory.PRIVILEGE -> PrivilegePane(
                            privMode = privMode,
                            cardColor = cardColor,
                            borderColor = borderColor,
                            accentColor = accentColor,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            fontFamily = fontFamily,
                            onRefreshPrivilege = {
                                privMode = PrivilegeManager.getInstance(context).detectHighestTier()
                                onThemeOrLayoutChanged()
                            },
                            onRootToggleChanged = onThemeOrLayoutChanged
                        )
                        SettingsCategory.ABOUT -> AboutPane(cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily, onCheckUpdates)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturesPane(
    cardColor: Color, borderColor: Color, accentColor: Color,
    textPrimary: Color, textSecondary: Color, fontFamily: FontFamily
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item { SectionLabel("CORE GAMING FEATURES (STANDARD API)", accentColor, fontFamily) }
        item { ToggleCard("In-Game Cockpit Overlay HUD", "Enable floating edge pill and dual-wing cockpit drawer while gaming", AppConfigStore.KEY_FLOATING_HUD, true, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
        item { ToggleCard("Always-On Mini-Stats Strip", "Draggable 1-line FPS, CPU GHz, Temp and RAM bar during gameplay", AppConfigStore.KEY_MINI_STATS_STRIP, false, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
        item { ToggleCard("Gaming DND Shield", "Block heads-up banners and notification interruptions during matches", AppConfigStore.KEY_DND_SHIELD, true, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
        item { ToggleCard("Mute Incoming Calls", "Silence call ringtones while a game session is active", AppConfigStore.KEY_MUTE_CALLS, false, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
        item { ToggleCard("Footsteps Audio Equalizer", "Apply Android AudioEffect EQ curve tuned for 2.5kHz–4kHz clarity", AppConfigStore.KEY_FOOTSTEPS_EQ, false, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
        item { ToggleCard("Custom Crosshair Overlay", "Allow hardware-accelerated center aiming reticle in FPS titles", AppConfigStore.KEY_CROSSHAIR, false, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
        item { ToggleCard("Turbo Launch Overdrive Sequence", "Display live status boot animation when launching games from Game Space", AppConfigStore.KEY_LAUNCH_ANIM, true, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
        item { ToggleCard("Auto-Brightness Lock (Anti-Dim)", "Pause adaptive brightness during matches so thumb placement won't dim screen", AppConfigStore.KEY_AUTO_BRIGHTNESS_LOCK, true, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
        item { ToggleCard("Auto-Restore System State on Game Exit", "Automatically restore DPI, refresh rate, DND, and brightness after gameplay", AppConfigStore.KEY_AUTO_RESTORE_EXIT, true, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionLabel("ELEVATED FEATURES (SHIZUKU / ADB UID 2000)", accentColor, fontFamily)
        }
        item { ToggleCard("Android GameManager Render Scale", "Apply ban-safe SurfaceFlinger resolution scaling (90% / 85% / 75%)", AppConfigStore.KEY_RENDER_SCALE, false, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
        item { ToggleCard("Per-Game Refresh Rate & FPS Cap", "Synchronize display Hz with target frame pacing via GameManager", AppConfigStore.KEY_FPS_CAP, false, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
    }
}

@Composable
private fun AppearancePane(
    activeTheme: Int, activeFont: Int, rgbSpeedMs: Int,
    cardColor: Color, borderColor: Color, accentColor: Color, secondaryAccent: Color,
    textPrimary: Color, textSecondary: Color, fontFamily: FontFamily,
    onSelectTheme: (Int) -> Unit, onSelectFont: (Int) -> Unit, onSelectRgbSpeed: (Int) -> Unit
) {
    val context = LocalContext.current
    val themes = listOf(
        ThemeManager.THEME_ESPORTS_RED, ThemeManager.THEME_SYSTEM_LIGHT,
        ThemeManager.THEME_SYSTEM_DARK, ThemeManager.THEME_RGB, ThemeManager.THEME_CARBON_FIBRE
    )
    val fonts = listOf(ThemeManager.FONT_SYSTEM, ThemeManager.FONT_CONDENSED, ThemeManager.FONT_MONO, ThemeManager.FONT_SERIF)

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item { SectionLabel("UI THEME PALETTE", accentColor, fontFamily) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                themes.chunked(2).forEach { rowThemes ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowThemes.forEach { tId ->
                            val selected = tId == activeTheme
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardColor)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) accentColor else borderColor, RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                                        onSelectTheme(tId)
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val swatchMod = Modifier.size(18.dp).clip(CircleShape).let { mod ->
                                    if (tId == ThemeManager.THEME_RGB) {
                                        mod.background(Brush.linearGradient(listOf(accentColor, secondaryAccent, Color(0xFF00E676))))
                                    } else {
                                        val dotColor = when (tId) {
                                            ThemeManager.THEME_SYSTEM_LIGHT -> Color(0xFF1A56DB)
                                            ThemeManager.THEME_SYSTEM_DARK -> Color(0xFF58A6FF)
                                            ThemeManager.THEME_CARBON_FIBRE -> Color(ThemeManager.CARBON_ACCENT)
                                            else -> Color(0xFFFF1744)
                                        }
                                        mod.background(dotColor)
                                    }
                                }
                                Box(modifier = swatchMod)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(ThemeManager.getThemeName(tId), color = if (selected) accentColor else textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                                    Text(ThemeManager.getThemeSubtitle(tId), color = textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = fontFamily)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeTheme == ThemeManager.THEME_RGB) {
            item {
                SectionLabel("RGB MOTION CYCLE SPEED", accentColor, fontFamily)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Slow" to ThemeManager.RGB_SPEED_SLOW, "Normal" to ThemeManager.RGB_SPEED_NORMAL, "Fast" to ThemeManager.RGB_SPEED_FAST).forEach { (label, ms) ->
                        SelectableChip(label, rgbSpeedMs == ms, cardColor, borderColor, accentColor, textPrimary, fontFamily, Modifier.weight(1f)) { onSelectRgbSpeed(ms) }
                    }
                }
            }
        }

        item { SectionLabel("INTERFACE TYPOGRAPHY (BUILT-IN)", accentColor, fontFamily) }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fonts.forEach { fId ->
                    SelectableChip(ThemeManager.getFontName(fId), fId == activeFont, cardColor, borderColor, accentColor, textPrimary, fontFamily, Modifier.weight(1f)) { onSelectFont(fId) }
                }
            }
        }
    }
}

@Composable
private fun GameSpacePane(
    cardColor: Color, borderColor: Color, accentColor: Color,
    textPrimary: Color, textSecondary: Color, fontFamily: FontFamily,
    onLayoutChanged: () -> Unit
) {
    val context = LocalContext.current
    var defaultMode by remember { mutableIntStateOf(AppConfigStore.getDefaultSpaceMode(context)) }
    var cardCount by remember { mutableIntStateOf(AppConfigStore.getReactorVisibleCardCount(context)) }
    var overlayStyle by remember { mutableIntStateOf(AppConfigStore.getInt(context, AppConfigStore.KEY_OVERLAY_STYLE, 0)) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item { SectionLabel("IN-GAME OVERLAY STYLE", accentColor, fontFamily) }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectableChip("Tactical Blade", overlayStyle == 0, cardColor, borderColor, accentColor, textPrimary, fontFamily, Modifier.weight(1f)) {
                    overlayStyle = 0
                    AppConfigStore.setInt(context, AppConfigStore.KEY_OVERLAY_STYLE, 0)
                    onLayoutChanged()
                }
                SelectableChip("Dual-Wing Cockpit", overlayStyle == 1, cardColor, borderColor, accentColor, textPrimary, fontFamily, Modifier.weight(1f)) {
                    overlayStyle = 1
                    AppConfigStore.setInt(context, AppConfigStore.KEY_OVERLAY_STYLE, 1)
                    onLayoutChanged()
                }
            }
        }

        item { SectionLabel("DEFAULT GAME SPACE VIEW", accentColor, fontFamily) }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectableChip("Reactor Core (Live Icon)", defaultMode == 0, cardColor, borderColor, accentColor, textPrimary, fontFamily, Modifier.weight(1f)) {
                    defaultMode = 0
                    AppConfigStore.setInt(context, AppConfigStore.KEY_DEFAULT_SPACE_MODE, 0)
                    onLayoutChanged()
                }
                SelectableChip("3D Tile Carousel", defaultMode == 1, cardColor, borderColor, accentColor, textPrimary, fontFamily, Modifier.weight(1f)) {
                    defaultMode = 1
                    AppConfigStore.setInt(context, AppConfigStore.KEY_DEFAULT_SPACE_MODE, 1)
                    onLayoutChanged()
                }
            }
        }

        item { SectionLabel("REACTOR VISIBLE GAME CARDS", accentColor, fontFamily) }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectableChip("2 Cards (Recommended)", cardCount == 2, cardColor, borderColor, accentColor, textPrimary, fontFamily, Modifier.weight(1f)) {
                    cardCount = 2
                    AppConfigStore.setInt(context, AppConfigStore.KEY_REACTOR_CARD_COUNT, 2)
                    onLayoutChanged()
                }
                SelectableChip("3 Cards (Compact)", cardCount == 3, cardColor, borderColor, accentColor, textPrimary, fontFamily, Modifier.weight(1f)) {
                    cardCount = 3
                    AppConfigStore.setInt(context, AppConfigStore.KEY_REACTOR_CARD_COUNT, 3)
                    onLayoutChanged()
                }
            }
        }

        item { SectionLabel("INTERACTION & VISUALS", accentColor, fontFamily) }
        item { ToggleCard("3D Scroll & Click Haptic Feedback", "Trigger tactile detents when scrolling game tiles and locking into Reactor Core", AppConfigStore.KEY_HAPTICS_ENABLED, true, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
        item { ToggleCard("Cybernetic Perspective Grid Backdrop", "Render animated perspective grid lines behind 3D game tiles", AppConfigStore.KEY_BG_GRID_ENABLED, true, cardColor, borderColor, accentColor, textPrimary, textSecondary, fontFamily) }
    }
}

@Composable
private fun OpenSetupChecklistButton(accentColor: Color, fontFamily: FontFamily) {
    val context = LocalContext.current
    OutlinedButton(
        onClick = {
            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
            context.startActivity(Intent(context, SetupWizardActivity::class.java))
        },
        border = BorderStroke(1.dp, accentColor),
        shape = RoundedCornerShape(10.dp)
    ) {
        Text("OPEN SETUP CHECKLIST", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
    }
}

@Composable
private fun PrivilegePane(
    privMode: PrivilegeMode, cardColor: Color, borderColor: Color, accentColor: Color,
    textPrimary: Color, textSecondary: Color, fontFamily: FontFamily,
    onRefreshPrivilege: () -> Unit, onRootToggleChanged: () -> Unit
) {
    val context = LocalContext.current
    var rootEnabled by remember { mutableStateOf(AppConfigStore.isRootFeaturesEnabled(context)) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item { SectionLabel("ACTIVE PRIVILEGE TIER", accentColor, fontFamily) }
        if (!BuildConfig.ENABLE_SHIZUKU_TOOLS) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cardColor).border(1.dp, borderColor, RoundedCornerShape(12.dp)).padding(14.dp)
                ) {
                    Text("Detected Mode: BASIC_API (${BuildConfig.DISTRIBUTION_CHANNEL})", color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Play Store Edition: Standard Android APIs active. Shizuku and Root tools are disabled in this build.", color = textSecondary, fontSize = 11.5.sp, fontFamily = fontFamily)
                    Spacer(modifier = Modifier.height(10.dp))
                    OpenSetupChecklistButton(accentColor, fontFamily)
                }
            }
        } else {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cardColor).border(1.dp, borderColor, RoundedCornerShape(12.dp)).padding(14.dp)
            ) {
                Text("Detected Mode: ${privMode.name}", color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Tier 1 works on all devices. Tier 2 (Shizuku / ADB UID 2000) unlocks GameManager downscaling, netpolicy shield, cpufreq readout, and SurfaceFlinger FPS.", color = textSecondary, fontSize = 11.sp, fontFamily = fontFamily)
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                        onRefreshPrivilege()
                        Toast.makeText(context, "Privilege tier refreshed", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("RE-SCAN SHIZUKU / ADB / ROOT", color = Color(ThemeManager.getOnAccentTextColor(context)), fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                }
            }
        }

        item { OpenSetupChecklistButton(accentColor, fontFamily) }
        item { SectionLabel("TIER 3 — ROOTED DEVICE FEATURES (UID 0)", accentColor, fontFamily) }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cardColor)
                    .border(1.dp, if (rootEnabled) accentColor else borderColor, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Enable Rooted Device Controls", color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                    Text("Exposes kernel cpufreq/GPU OPP controls only when Magisk/KernelSU root is present. Keep OFF on stock unrooted devices.", color = textSecondary, fontSize = 11.sp, fontFamily = fontFamily)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = rootEnabled,
                    onCheckedChange = { checked ->
                        if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                        rootEnabled = checked
                        AppConfigStore.setBoolean(context, AppConfigStore.KEY_ROOT_FEATURES_ENABLED, checked)
                        onRootToggleChanged()
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor)
                )
            }
        }
        }
    }
}

@Composable
private fun AboutPane(
    cardColor: Color, borderColor: Color, accentColor: Color,
    textPrimary: Color, textSecondary: Color, fontFamily: FontFamily,
    onCheckUpdates: ((String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var updateStatus by remember { mutableStateOf("Installed: Game Turbo Ultra v2.1 (Build 4) • SDK 36") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item { SectionLabel("APPLICATION & DEVELOPER INFO", accentColor, fontFamily) }
        item {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cardColor).border(1.dp, borderColor, RoundedCornerShape(12.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Game Turbo Ultra (v2.1 • Build 4 • ${BuildConfig.DISTRIBUTION_CHANNEL})", color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                Text("Developer: RK GamerXtec  •  Organization: Xtech Technologies", color = accentColor, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = fontFamily)
                Text("Engineered for MediaTek Dimensity 7300 (MT6878) • Zero-Gimmick, Ban-Safe Architecture.", color = textSecondary, fontSize = 11.sp, fontFamily = fontFamily)
            }
        }

        item { SectionLabel("APP UPDATES", accentColor, fontFamily) }
        item {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cardColor).border(1.dp, borderColor, RoundedCornerShape(12.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(updateStatus, color = textSecondary, fontSize = 11.5.sp, fontFamily = fontFamily)
                Button(
                    onClick = {
                        if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                        updateStatus = "Checking for updates..."
                        onCheckUpdates { msg -> updateStatus = msg }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("CHECK FOR APP UPDATES", color = Color(ThemeManager.getOnAccentTextColor(context)), fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                }
            }
        }

        item { SectionLabel("LEGAL & POLICIES", accentColor, fontFamily) }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                        LegalPolicyDialog.show(context, false)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("TERMS & CONDITIONS", color = textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                }
                OutlinedButton(
                    onClick = {
                        if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                        LegalPolicyDialog.show(context, true)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("PRIVACY POLICY", color = textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, accentColor: Color, fontFamily: FontFamily) {
    Text(text, color = accentColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp, fontFamily = fontFamily, modifier = Modifier.padding(vertical = 2.dp))
}

@Composable
private fun ToggleCard(
    title: String, subtitle: String, prefKey: String, defaultVal: Boolean,
    cardColor: Color, borderColor: Color, accentColor: Color,
    textPrimary: Color, textSecondary: Color, fontFamily: FontFamily
) {
    val context = LocalContext.current
    var checked by remember { mutableStateOf(AppConfigStore.getBoolean(context, prefKey, defaultVal)) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardColor)
            .border(1.dp, if (checked) accentColor.copy(alpha = 0.45f) else borderColor, RoundedCornerShape(12.dp))
            .clickable {
                if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                checked = !checked
                AppConfigStore.setBoolean(context, prefKey, checked)
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            Text(subtitle, color = textSecondary, fontSize = 10.5.sp, fontFamily = fontFamily)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = { newVal ->
                if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click()
                checked = newVal
                AppConfigStore.setBoolean(context, prefKey, newVal)
            },
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor)
        )
    }
}

@Composable
private fun SelectableChip(
    label: String, selected: Boolean, cardColor: Color, borderColor: Color,
    accentColor: Color, textPrimary: Color, fontFamily: FontFamily,
    modifier: Modifier = Modifier, onClick: () -> Unit
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accentColor.copy(alpha = 0.16f) else cardColor)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) accentColor else borderColor, RoundedCornerShape(10.dp))
            .clickable {
                if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).tick()
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) accentColor else textPrimary, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = fontFamily)
    }
}
