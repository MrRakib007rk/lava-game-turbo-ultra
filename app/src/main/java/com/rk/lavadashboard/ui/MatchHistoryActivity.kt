package com.rk.lavadashboard.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rk.lavadashboard.benchmark.BenchmarkCardRenderer
import com.rk.lavadashboard.benchmark.SessionBenchmarkRecorder
import com.rk.lavadashboard.haptics.HapticEngine
import com.rk.lavadashboard.telemetry.data.GameSessionEntity
import com.rk.lavadashboard.telemetry.data.TelemetryDatabase
import com.rk.lavadashboard.telemetry.ui.SessionAnalyticsActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class MatchHistoryActivity : ComponentActivity() {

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
                MatchHistoryContent(theme = theme, onBack = { finish() })
            }
        }
    }
}

@Composable
private fun MatchHistoryContent(
    theme: LavaComposeTheme,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sessions by remember { mutableStateOf<List<GameSessionEntity>>(emptyList()) }
    var selectedSessionId by remember { mutableStateOf<Long?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(refreshTrigger) {
        isLoading = true
        val loaded = withContext(Dispatchers.IO) {
            try {
                TelemetryDatabase.getInstance(context).sessionDao().getAllSessionsNewestFirst()
            } catch (_: Throwable) {
                emptyList()
            }
        }
        sessions = loaded
        if (loaded.isNotEmpty() && loaded.none { it.sessionId == selectedSessionId }) {
            selectedSessionId = loaded.first().sessionId
        } else if (loaded.isEmpty()) {
            selectedSessionId = null
        }
        isLoading = false
    }

    val selectedSession = remember(sessions, selectedSessionId) {
        sessions.firstOrNull { it.sessionId == selectedSessionId } ?: sessions.firstOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        // TOP HEADER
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
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textPrimary),
                    border = BorderStroke(1.dp, theme.border)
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
                    text = "MATCH HISTORY & TELEMETRY ARCHIVE",
                    color = theme.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.card)
                    .border(1.dp, theme.accent, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "${sessions.size} MATCHES",
                    color = theme.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily
                )
            }
        }

        // TWO-PANE BODY (42% LEFT LIST / 58% RIGHT DETAILS)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT PANE (42%)
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.surface)
                    .border(1.dp, theme.border, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                if (isLoading && sessions.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Loading match archive...",
                            color = theme.textSecondary,
                            fontSize = 12.sp,
                            fontFamily = theme.fontFamily
                        )
                    }
                } else if (sessions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Canvas(modifier = Modifier.size(width = 64.dp, height = 42.dp)) {
                                val barWidth = size.width * 0.16f
                                val gap = (size.width - barWidth * 4f) / 3f
                                val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                                val heights = floatArrayOf(0.42f, 0.70f, 0.56f, 0.94f)
                                for (i in heights.indices) {
                                    val barH = size.height * heights[i]
                                    val x = i * (barWidth + gap)
                                    val y = size.height - barH
                                    drawRoundRect(
                                        color = if (i == heights.lastIndex || i == 1) theme.accent else theme.border,
                                        topLeft = Offset(x, y),
                                        size = Size(barWidth, barH),
                                        cornerRadius = corner
                                    )
                                }
                            }
                            Text(
                                text = "Launch any game with HUD active to record your first match card",
                                color = theme.textSecondary,
                                fontSize = 12.sp,
                                fontFamily = theme.fontFamily,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(sessions, key = { it.sessionId }) { session ->
                            MatchSessionListCard(
                                session = session,
                                isSelected = selectedSession?.sessionId == session.sessionId,
                                theme = theme,
                                onClick = {
                                    if (AppConfigStore.isHapticsEnabled(context)) {
                                        HapticEngine.getInstance(context).click()
                                    }
                                    selectedSessionId = session.sessionId
                                }
                            )
                        }
                    }
                }
            }

            // RIGHT PANE (58%)
            Box(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.surface)
                    .border(1.dp, theme.border, RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                if (selectedSession == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Select a recorded session from the left archive to inspect KPI metrics or export a 1080x640 PNG telemetry card.",
                            color = theme.textSecondary,
                            fontSize = 12.5.sp,
                            fontFamily = theme.fontFamily
                        )
                    }
                } else {
                    MatchSessionDetailPane(
                        session = selectedSession,
                        theme = theme,
                        isExporting = isExporting,
                        onExportShare = {
                            if (!com.rk.lavadashboard.billing.EntitlementManager.isProOrTrialActive(context)) {
                                Toast.makeText(
                                    context,
                                    "30-day Pro trial expired -- unlock Pro to export PNG cards",
                                    Toast.LENGTH_SHORT
                                ).show()
                                com.rk.lavadashboard.billing.EntitlementManager.openUnlockScreen(context)
                            } else if (!isExporting) {
                                isExporting = true
                                scope.launch {
                                    val pngFile = withContext(Dispatchers.IO) {
                                        val summary = buildSessionSummary(context, selectedSession)
                                        BenchmarkCardRenderer.renderAndSavePng(context, summary)
                                    }
                                    isExporting = false
                                    if (pngFile != null) {
                                        BenchmarkCardRenderer.shareReportCard(context, pngFile)
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Failed to render match telemetry card.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        },
                        onViewGraphs = {
                            if (AppConfigStore.isHapticsEnabled(context)) {
                                HapticEngine.getInstance(context).click()
                            }
                            val i = Intent(context, SessionAnalyticsActivity::class.java)
                            i.putExtra("session_id", selectedSession.sessionId)
                            context.startActivity(i)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchSessionListCard(
    session: GameSessionEntity,
    isSelected: Boolean,
    theme: LavaComposeTheme,
    onClick: () -> Unit
) {
    val borderColor = if (isSelected) theme.accent else theme.border
    val borderWidth = if (isSelected) 2.dp else 1.dp
    val fpsColor = fpsSemanticColor(session.avgFps)
    val gameTitle = session.gameName?.takeIf { it.isNotBlank() }
        ?: session.packageName?.takeIf { it.isNotBlank() }
        ?: "Unknown Game"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(theme.card)
            .border(borderWidth, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = gameTitle,
                color = theme.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = theme.fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${formatTimestamp(session.startTimeMillis)}  \u2022  ${formatDurationMmSs(session.durationSeconds)}",
                color = theme.textSecondary,
                fontSize = 10.5.sp,
                fontFamily = theme.fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            val tempStr = if (session.peakBatteryTemp > 0f) {
                String.format(Locale.US, "%.1f\u00B0C", session.peakBatteryTemp)
            } else {
                "--\u00B0C"
            }
            Text(
                text = "1% Low: ${session.fps1PercentLow} FPS  \u2022  Peak: $tempStr",
                color = theme.textSecondary,
                fontSize = 10.5.sp,
                fontFamily = theme.fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = String.format(Locale.US, "%.1f", session.avgFps),
                color = fpsColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = theme.fontFamily,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = "AVG FPS",
                color = theme.textSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = theme.fontFamily
            )
        }
    }
}

@Composable
private fun MatchSessionDetailPane(
    session: GameSessionEntity,
    theme: LavaComposeTheme,
    isExporting: Boolean,
    onExportShare: () -> Unit,
    onViewGraphs: () -> Unit
) {
    val gameTitle = session.gameName?.takeIf { it.isNotBlank() }
        ?: session.packageName?.takeIf { it.isNotBlank() }
        ?: "Unknown Game"
    val avgColor = fpsSemanticColor(session.avgFps)
    val lowColor = fpsSemanticColor(session.fps1PercentLow.toFloat())
    val peakTempText = if (session.peakBatteryTemp > 0f) {
        String.format(Locale.US, "%.1f \u00B0C", session.peakBatteryTemp)
    } else {
        "-- \u00B0C"
    }
    val throttleTag = when {
        session.throttlingEventsCount > 0 -> "THROTTLED"
        session.peakBatteryTemp >= 39.0f -> "STABLE"
        else -> "COOL"
    }
    val throttleColor = when (throttleTag) {
        "THROTTLED" -> Color(0xFFFF1744)
        "STABLE" -> Color(0xFFFFB300)
        else -> Color(0xFF00E676)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Selected match header
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = gameTitle,
                color = theme.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = theme.fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${formatTimestamp(session.startTimeMillis)}  \u2022  Duration ${formatDurationMmSs(session.durationSeconds)}",
                color = theme.textSecondary,
                fontSize = 11.5.sp,
                fontFamily = theme.fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // 2x2 KPI Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HistoryKpiCard(
                label = "AVG FPS",
                value = String.format(Locale.US, "%.1f FPS", session.avgFps),
                subValue = "Min ${session.minFps} / Max ${session.maxFps}",
                valueColor = avgColor,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
            HistoryKpiCard(
                label = "1% LOW FPS",
                value = "${session.fps1PercentLow} FPS",
                subValue = "Frame Pacing Floor",
                valueColor = lowColor,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HistoryKpiCard(
                label = "PEAK BATTERY TEMP",
                value = peakTempText,
                subValue = "Session Thermal Peak",
                valueColor = theme.textPrimary,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
            HistoryKpiCard(
                label = "THROTTLE EVENTS",
                value = "${session.throttlingEventsCount}",
                subValue = throttleTag,
                valueColor = throttleColor,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Action Row: Primary Export & Share + Subtle Secondary View Graphs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onExportShare,
                enabled = !isExporting,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.accent,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = if (isExporting) "RENDERING 1080x640 PNG..." else "EXPORT & SHARE 1080x640 PNG CARD",
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onViewGraphs,
                modifier = Modifier.height(42.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textPrimary),
                border = BorderStroke(1.dp, theme.border)
            ) {
                Text(
                    text = "VIEW GRAPHS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily
                )
            }
        }
    }
}

@Composable
private fun HistoryKpiCard(
    label: String,
    value: String,
    subValue: String,
    valueColor: Color,
    theme: LavaComposeTheme,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(theme.card)
            .border(1.dp, theme.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = theme.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = theme.fontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 17.sp,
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
            fontSize = 10.5.sp,
            fontFamily = theme.fontFamily,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun fpsSemanticColor(fps: Float): Color {
    return when {
        fps >= 55f -> Color(0xFF00E676)
        fps >= 35f -> Color(0xFFFFB300)
        else -> Color(0xFFFF1744)
    }
}

private fun formatTimestamp(millis: Long): String {
    if (millis <= 0L) return "--"
    return SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(millis))
}

private fun formatDurationMmSs(seconds: Int): String {
    val safeSec = seconds.coerceAtLeast(0)
    val mins = safeSec / 60
    val rem = safeSec % 60
    return String.format(Locale.US, "%02d:%02d", mins, rem)
}

private fun buildSessionSummary(
    context: Context,
    entity: GameSessionEntity
): SessionBenchmarkRecorder.SessionSummary {
    val samples = try {
        TelemetryDatabase.getInstance(context).sessionDao().getSamplesForSession(entity.sessionId)
    } catch (_: Throwable) {
        emptyList()
    }

    val validSampleFps = samples.mapNotNull { s -> if (s.fps > 0) s.fps.toFloat() else null }
    val timelineCapacity = 120
    val timelinePoints = FloatArray(timelineCapacity)
    val timelineCount: Int
    val sampleCount: Int

    if (validSampleFps.size >= 2) {
        if (validSampleFps.size <= timelineCapacity) {
            timelineCount = validSampleFps.size
            for (i in 0 until timelineCount) {
                timelinePoints[i] = validSampleFps[i]
            }
        } else {
            timelineCount = timelineCapacity
            val step = (validSampleFps.size - 1).toFloat() / (timelineCapacity - 1).toFloat()
            for (i in 0 until timelineCapacity) {
                val idx = (i * step).roundToInt().coerceIn(0, validSampleFps.lastIndex)
                timelinePoints[i] = validSampleFps[idx]
            }
        }
        sampleCount = validSampleFps.size
    } else {
        val fallback = if (entity.avgFps > 0f) entity.avgFps else 60f
        timelinePoints[0] = fallback
        timelinePoints[1] = fallback
        timelineCount = 2
        sampleCount = entity.durationSeconds.coerceAtLeast(1)
    }

    val pkg = entity.packageName?.takeIf { it.isNotBlank() } ?: "com.rk.lavadashboard"
    val label = entity.gameName?.takeIf { it.isNotBlank() } ?: pkg
    val fallbackFps = if (entity.avgFps > 0f) entity.avgFps.roundToInt() else 0
    val minFps = if (entity.minFps > 0) entity.minFps else fallbackFps
    val maxFps = if (entity.maxFps > 0) entity.maxFps else fallbackFps

    return SessionBenchmarkRecorder.SessionSummary(
        pkg,
        label,
        entity.startTimeMillis,
        entity.endTimeMillis,
        entity.durationSeconds,
        sampleCount,
        minFps,
        maxFps,
        entity.avgFps,
        entity.fps1PercentLow,
        entity.peakBatteryTemp,
        entity.batteryStartPct,
        entity.batteryEndPct,
        entity.avgPowerWatts,
        timelinePoints,
        timelineCount
    )
}
