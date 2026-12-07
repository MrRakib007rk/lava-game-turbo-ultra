package com.rk.lavadashboard.ui

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.net.Uri
import android.os.Process
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rk.lavadashboard.haptics.HapticEngine
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

class BatteryStatsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.applySystemBars(this)

        setContent {
            val themeMode = ThemeManager.getActiveTheme(this)
            val fontMode = ThemeManager.getFontMode(this)
            val rgbSpeed = ThemeManager.getRgbCycleDurationMs(this)
            val theme = lavaComposeTheme(themeMode, fontMode, rgbSpeed)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.background)
                    .safeDrawingPadding()
            ) {
                BatteryDiagnosticsContent(theme = theme, onBack = { finish() })
            }
        }
    }
}

data class BatteryTelemetryState(
    val batteryPct: Int = 0,
    val isCharging: Boolean = false,
    val chargeSource: String = "Discharging",
    val chargingTierText: String = "DISCHARGING",
    val chargeTimeRemainingText: String = "Unplugged \u2022 Live Drain",
    val voltageMv: Int = 0,
    val currentMa: Int = 0,
    val signedCurrentMaText: String = "0 mA",
    val wattage: Float = 0f,
    val chargeCounterMah: Int = 0,
    val fullCapacityMah: Int = 0,
    val healthText: String = "Good",
    val cycleCount: Int = -1,
    val tempC: Float = 0f,
    val thermalHeadroomText: String = "Nominal",
    val appUsageList: List<AppUsageInfo> = emptyList(),
    val hasUsagePermission: Boolean = true,
    val isShizukuActive: Boolean = false
)

data class AppUsageInfo(
    val packageName: String,
    val appLabel: String,
    val iconBitmap: ImageBitmap?,
    val usagePercentage: Float,
    val detailText: String
)

@Composable
internal fun BatteryDiagnosticsContent(
    theme: LavaComposeTheme,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(BatteryTelemetryState()) }
    var isScreenActive by remember { mutableStateOf(true) }
    var lastUsageRefreshMs by remember { mutableStateOf(0L) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    lastUsageRefreshMs = 0L
                    isScreenActive = true
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isScreenActive = false
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            isScreenActive = false
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(isScreenActive) {
        if (!isScreenActive) return@LaunchedEffect
        while (isActive && isScreenActive) {
            val now = System.currentTimeMillis()
            val shouldRefreshUsage = (lastUsageRefreshMs == 0L) || (now - lastUsageRefreshMs >= 30_000L)
            val newState = withContext(Dispatchers.IO) {
                sampleBatteryTelemetry(
                    context = context,
                    includeAppUsage = shouldRefreshUsage,
                    previousState = state
                )
            }
            if (shouldRefreshUsage) {
                lastUsageRefreshMs = now
            }
            state = newState
            delay(2000L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        // TOP BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        if (AppConfigStore.isHapticsEnabled(context)) {
                            HapticEngine.getInstance(context).click()
                        }
                        onBack()
                    },
                    modifier = Modifier.height(34.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = theme.textPrimary
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border)
                ) {
                    Text(
                        text = "< BACK",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFamily
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "BATTERY DIAGNOSTICS & POWER CONTROL",
                    color = theme.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily
                )
            }

            Button(
                onClick = {
                    if (AppConfigStore.isHapticsEnabled(context)) {
                        HapticEngine.getInstance(context).click()
                    }
                    try {
                        context.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
                    } catch (e: Exception) {
                        try {
                            context.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
                        } catch (ignored: Exception) {}
                    }
                },
                modifier = Modifier.height(34.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.accent,
                    contentColor = androidx.compose.ui.graphics.Color.White
                )
            ) {
                Text(
                    text = "OPEN ANDROID BATTERY USAGE",
                    color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily
                )
            }
        }

        // MAIN TWO-PANE CONTENT
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT PANE (~42%): Hardware Power Telemetry
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.surface)
                    .border(1.dp, theme.border, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                HardwarePowerTelemetryPane(state = state, theme = theme)
            }

            // RIGHT PANE (~58%): Per-App Battery Usage
            Box(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.surface)
                    .border(1.dp, theme.border, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                PerAppBatteryUsagePane(state = state, theme = theme)
            }
        }
    }
}

@Composable
private fun HardwarePowerTelemetryPane(
    state: BatteryTelemetryState,
    theme: LavaComposeTheme
) {
    val animatedPct by animateFloatAsState(
        targetValue = state.batteryPct / 100f,
        animationSpec = tween(durationMillis = 800),
        label = "Battery Ring Progress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact Ring Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(68.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = theme.card,
                        style = Stroke(width = 7.dp.toPx())
                    )
                    drawArc(
                        color = if (state.isCharging) theme.accent else theme.secondaryAccent,
                        startAngle = -90f,
                        sweepAngle = animatedPct * 360f,
                        useCenter = false,
                        style = Stroke(width = 7.dp.toPx())
                    )
                }
                Text(
                    text = "${state.batteryPct}%",
                    color = theme.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                val statusTitle = if (state.isCharging) {
                    String.format(Locale.US, "%s \u2022 %.1f W", state.chargingTierText, state.wattage)
                } else {
                    String.format(Locale.US, "DISCHARGING \u2022 %.1f W", state.wattage)
                }
                val statusColor = if (state.isCharging) theme.accent else theme.textPrimary
                Text(
                    text = statusTitle,
                    color = statusColor,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = state.chargeTimeRemainingText,
                    color = theme.textSecondary,
                    fontSize = 12.sp,
                    fontFamily = theme.fontFamily,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.voltageMv} mV  \u2022  ${state.signedCurrentMaText}",
                    color = theme.textSecondary,
                    fontSize = 11.sp,
                    fontFamily = theme.fontFamily,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 2x2 Metric Grid
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GridMetricCard(
                    label = "LIVE POWER",
                    value = String.format(Locale.US, "%.1f W", state.wattage),
                    subValue = if (state.isCharging) "Charging Input" else "Live Drain",
                    theme = theme,
                    modifier = Modifier.weight(1f)
                )
                GridMetricCard(
                    label = "CAPACITY",
                    value = "${state.chargeCounterMah} mAh",
                    subValue = "${state.fullCapacityMah} mAh Full",
                    theme = theme,
                    modifier = Modifier.weight(1f)
                )
            }

            // Row 2
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GridMetricCard(
                    label = "HEALTH",
                    value = state.healthText,
                    subValue = if (state.cycleCount >= 0) "Cycles: ${state.cycleCount}" else "Cycles: Unreported",
                    theme = theme,
                    modifier = Modifier.weight(1f)
                )
                GridMetricCard(
                    label = "TEMPERATURE",
                    value = String.format(Locale.US, "%.1f°C", state.tempC),
                    subValue = "Thermal: ${state.thermalHeadroomText}",
                    theme = theme,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun GridMetricCard(
    label: String,
    value: String,
    subValue: String,
    theme: LavaComposeTheme,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(theme.card)
            .border(1.dp, theme.border, RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Column {
            Text(
                text = label,
                color = theme.textSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = theme.fontFamily
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                color = theme.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = theme.fontFamily,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subValue,
                color = theme.textSecondary,
                fontSize = 9.5.sp,
                fontFamily = theme.fontFamily,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PerAppBatteryUsagePane(
    state: BatteryTelemetryState,
    theme: LavaComposeTheme
) {
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PER-APP POWER & ACTIVE USAGE",
                color = theme.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = theme.fontFamily
            )
            Text(
                text = if (state.isShizukuActive) "SHIZUKU BATTERYSTATS" else "USAGE STATS API",
                color = theme.accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = theme.fontFamily
            )
        }

        if (!state.isShizukuActive && !state.hasUsagePermission) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.card)
                    .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "USAGE ACCESS REQUIRED",
                        color = theme.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFamily
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Grant Usage Access permission to view per-app active battery drain ranking.",
                        color = theme.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = theme.fontFamily,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            if (AppConfigStore.isHapticsEnabled(context)) {
                                HapticEngine.getInstance(context).click()
                            }
                            try {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_USAGE_ACCESS_SETTINGS,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            } catch (e: Exception) {
                                try {
                                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                } catch (ignored: Exception) {}
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.accent,
                            contentColor = androidx.compose.ui.graphics.Color.White
                        )
                    ) {
                        Text(
                            text = "GRANT USAGE ACCESS",
                            color = androidx.compose.ui.graphics.Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = theme.fontFamily
                        )
                    }
                }
            }
        } else if (state.appUsageList.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Analyzing battery usage metrics...",
                    color = theme.textSecondary,
                    fontSize = 11.sp,
                    fontFamily = theme.fontFamily
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(state.appUsageList) { app ->
                    AppUsageRow(app = app, theme = theme)
                }
            }
        }
    }
}

@Composable
private fun AppUsageRow(
    app: AppUsageInfo,
    theme: LavaComposeTheme
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(theme.card)
            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
            .padding(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(theme.surface),
                contentAlignment = Alignment.Center
            ) {
                if (app.iconBitmap != null) {
                    androidx.compose.foundation.Image(
                        bitmap = app.iconBitmap,
                        contentDescription = app.appLabel,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Text(
                        text = app.appLabel.take(1).uppercase(Locale.US),
                        color = theme.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = app.appLabel,
                        color = theme.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = app.detailText,
                        color = theme.accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFamily,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(theme.surface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(app.usagePercentage.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(theme.accent)
                    )
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// TELEMETRY SAMPLING & SHIZUKU / USAGESTATS PARSER
// -----------------------------------------------------------------------------

private fun sampleBatteryTelemetry(
    context: Context,
    includeAppUsage: Boolean = true,
    previousState: BatteryTelemetryState? = null
): BatteryTelemetryState {
    val pm = PrivilegeManager.getInstance(context)
    val isElevated = pm.isElevated

    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 0

    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

    val plugType = when (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)) {
        BatteryManager.BATTERY_PLUGGED_AC -> "Charging AC"
        BatteryManager.BATTERY_PLUGGED_USB -> "Charging USB"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Charging Wireless"
        else -> if (isCharging) "Charging" else "Discharging"
    }

    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val rawVoltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val voltageMv = if (rawVoltageMv > 0) rawVoltageMv else 3800

    val rawCurrent = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
    val currentMaFloat = if (Math.abs(rawCurrent) > 20_000) rawCurrent / 1000f else rawCurrent.toFloat()
    val absCurrentMaFloat = Math.abs(currentMaFloat)
    val absCurrentMaInt = Math.round(absCurrentMaFloat)
    val signedCurrentMa = if (isCharging) absCurrentMaInt else -absCurrentMaInt
    val signedCurrentMaText = if (isCharging) "+$absCurrentMaInt mA" else "-$absCurrentMaInt mA"
    val watts = (absCurrentMaFloat / 1000f) * (voltageMv / 1000f)

    val chargingTierText = when {
        !isCharging -> "DISCHARGING"
        watts >= 15.0f -> "FAST CHARGING"
        watts >= 7.5f -> "STANDARD CHARGING"
        else -> "SLOW / USB CHARGING"
    }

    val chargeCounterUah = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) ?: 0
    val chargeCounterMah = Math.abs(chargeCounterUah / 1000)

    val sysCapacityMah = readSysFileCapacity()
    val fullCapacityMah = if (sysCapacityMah > 0) {
        sysCapacityMah
    } else if (chargeCounterMah > 0 && batteryPct > 0) {
        (chargeCounterMah / (batteryPct / 100.0f)).toInt()
    } else {
        4850
    }

    val currentMah = if (chargeCounterMah > 0) {
        chargeCounterMah.toFloat()
    } else {
        fullCapacityMah * (batteryPct / 100.0f)
    }

    val chargeTimeRemainingText = when {
        !isCharging -> "Unplugged \u2022 Live Drain"
        batteryPct >= 100 -> "Fully Charged (100%)"
        else -> {
            val osMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                bm?.computeChargeTimeRemaining() ?: -1L
            } else -1L

            val estMs = if (osMs > 0L) {
                osMs
            } else if (absCurrentMaFloat > 50f) {
                val remainingMah = (fullCapacityMah - currentMah).coerceAtLeast(0f)
                val hours = (remainingMah / absCurrentMaFloat) * 1.15f
                (hours * 3_600_000f).toLong().coerceIn(60_000L, 12L * 3_600_000L)
            } else -1L

            if (estMs > 0L) {
                val mins = ((estMs + 59_999L) / 60_000L).coerceAtLeast(1L)
                val hrs = mins / 60L
                val remMins = mins % 60L
                val durStr = if (hrs > 0L) "${hrs}h ${remMins}m" else "${remMins}m"
                val targetClock = SimpleDateFormat("h:mm a", Locale.getDefault())
                    .format(Date(System.currentTimeMillis() + estMs))
                "Full in $durStr (by $targetClock)"
            } else {
                "Estimating charge time..."
            }
        }
    }

    val health = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
        BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
        else -> "Normal"
    }

    val cycleCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        intent?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1) ?: -1
    } else -1

    val tempC = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0f

    val powerMgr = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val thermalHeadroomText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && powerMgr != null) {
        val statusInt = powerMgr.currentThermalStatus
        when (statusInt) {
            PowerManager.THERMAL_STATUS_NONE -> "Nominal"
            PowerManager.THERMAL_STATUS_LIGHT -> "Light Warmth"
            PowerManager.THERMAL_STATUS_MODERATE -> "Moderate Warmth"
            PowerManager.THERMAL_STATUS_SEVERE -> "Severe Throttle"
            PowerManager.THERMAL_STATUS_CRITICAL -> "Critical Heat"
            else -> "Normal"
        }
    } else "Nominal"

    // PER-APP BATTERY USAGE PARSING (sampled on initial load / resume / max every 30s)
    val hasUsagePerm = checkUsageAccessPermission(context)
    val appList: List<AppUsageInfo>
    val isShizukuActive: Boolean
    if (includeAppUsage || previousState == null) {
        val freshList = mutableListOf<AppUsageInfo>()
        if (isElevated) {
            parseBatterystatsShizuku(context, pm, freshList)
        }
        if (freshList.isEmpty() && hasUsagePerm) {
            parseUsageStatsManager(context, freshList)
        }
        appList = freshList
        isShizukuActive = isElevated && freshList.isNotEmpty()
    } else {
        appList = previousState.appUsageList
        isShizukuActive = previousState.isShizukuActive
    }

    return BatteryTelemetryState(
        batteryPct = batteryPct,
        isCharging = isCharging,
        chargeSource = plugType,
        chargingTierText = chargingTierText,
        chargeTimeRemainingText = chargeTimeRemainingText,
        voltageMv = voltageMv,
        currentMa = signedCurrentMa,
        signedCurrentMaText = signedCurrentMaText,
        wattage = watts,
        chargeCounterMah = chargeCounterMah,
        fullCapacityMah = fullCapacityMah,
        healthText = health,
        cycleCount = cycleCount,
        tempC = tempC,
        thermalHeadroomText = thermalHeadroomText,
        appUsageList = appList,
        hasUsagePermission = hasUsagePerm,
        isShizukuActive = isShizukuActive
    )
}

private fun readSysFileCapacity(): Int {
    return try {
        val f = File("/sys/class/power_supply/battery/charge_full")
        if (f.exists() && f.canRead()) {
            val raw = f.readText().trim()
            val valInt = raw.toIntOrNull() ?: 0
            if (valInt > 50000) valInt / 1000 else valInt
        } else 0
    } catch (e: Exception) {
        0
    }
}

private fun checkUsageAccessPermission(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    } else {
        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    }
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun parseBatterystatsShizuku(
    context: Context,
    pm: PrivilegeManager,
    outList: MutableList<AppUsageInfo>
) {
    try {
        val raw = pm.executeShellCommand("dumpsys batterystats --charged") ?: return
        val pkgMgr = context.packageManager

        // Parse per-UID lines: e.g. Uid u0a123: 45.2 ( cpu=30.1 ... )
        val pattern = Pattern.compile("(?m)^\\s*Uid\\s+u\\d+a(\\d+):\\s+([0-9.]+)")
        val matcher = pattern.matcher(raw)

        val rawItems = mutableListOf<Pair<Int, Float>>()
        var maxMah = 0.1f

        while (matcher.find()) {
            val appUidOffset = matcher.group(1)?.toIntOrNull() ?: continue
            val mah = matcher.group(2)?.toFloatOrNull() ?: continue
            val uid = 10000 + appUidOffset
            if (mah > 0.1f) {
                rawItems.add(Pair(uid, mah))
                if (mah > maxMah) maxMah = mah
            }
        }

        rawItems.sortByDescending { it.second }

        for ((uid, mah) in rawItems.take(15)) {
            val pkgs = pkgMgr.getPackagesForUid(uid) ?: continue
            val pkg = pkgs.firstOrNull() ?: continue
            if (pkg == context.packageName || pkg.startsWith("com.android.systemui")) continue

            val appInfo = try { pkgMgr.getApplicationInfo(pkg, 0) } catch (e: Exception) { null } ?: continue
            val appLabel = pkgMgr.getApplicationLabel(appInfo).toString()
            val drawable = try { pkgMgr.getApplicationIcon(appInfo) } catch (e: Exception) { null }
            val imageBitmap = drawableToImageBitmap(drawable)

            outList.add(
                AppUsageInfo(
                    packageName = pkg,
                    appLabel = appLabel,
                    iconBitmap = imageBitmap,
                    usagePercentage = (mah / maxMah).coerceIn(0f, 1f),
                    detailText = String.format(Locale.US, "%.1f mAh", mah)
                )
            )
        }
    } catch (e: Exception) {
        // Fallback to UsageStats
    }
}

private fun parseUsageStatsManager(
    context: Context,
    outList: MutableList<AppUsageInfo>
) {
    try {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
        val endTime = System.currentTimeMillis()
        val startTime = endTime - (24 * 60 * 60 * 1000L) // 24 hours
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startTime, endTime) ?: return

        val pkgMgr = context.packageManager
        val filtered = stats.filter { it.totalTimeInForeground > 10_000L }
            .sortedByDescending { it.totalTimeInForeground }

        val maxTime = filtered.firstOrNull()?.totalTimeInForeground?.toFloat() ?: 1.0f

        for (u in filtered.take(15)) {
            val pkg = u.packageName
            if (pkg == context.packageName || pkg.startsWith("com.android.systemui") || pkg == "android") continue

            val appInfo = try { pkgMgr.getApplicationInfo(pkg, 0) } catch (e: Exception) { null } ?: continue
            val appLabel = pkgMgr.getApplicationLabel(appInfo).toString()
            val drawable = try { pkgMgr.getApplicationIcon(appInfo) } catch (e: Exception) { null }
            val imageBitmap = drawableToImageBitmap(drawable)

            val mins = u.totalTimeInForeground / (1000 * 60)
            val hrs = mins / 60
            val remMins = mins % 60
            val timeText = if (hrs > 0) "${hrs}h ${remMins}m active" else "${remMins}m active"

            outList.add(
                AppUsageInfo(
                    packageName = pkg,
                    appLabel = appLabel,
                    iconBitmap = imageBitmap,
                    usagePercentage = (u.totalTimeInForeground / maxTime).coerceIn(0f, 1f),
                    detailText = timeText
                )
            )
        }
    } catch (e: Exception) {
        // Ignore
    }
}

private fun drawableToImageBitmap(drawable: Drawable?): ImageBitmap? {
    if (drawable == null) return null
    return try {
        val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 48
        val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 48
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap.asImageBitmap()
    } catch (e: Exception) {
        null
    }
}
