package com.rk.lavadashboard.gameprofile

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import com.rk.lavadashboard.PerformanceGovernor
import com.rk.lavadashboard.telemetry.data.GameSessionEntity
import com.rk.lavadashboard.telemetry.data.TelemetryDatabase
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * Combines Android Dynamic Performance Framework (ADPF) thermal headroom
 * with Room match session telemetry to classify bottlenecks and suggest safe tuning.
 */
object SmartTuningAnalyzer {

    private const val TAG = "SmartTuningAnalyzer"
    private const val MAX_SESSIONS = 3
    private const val MIN_DURATION_SECONDS = 60
    private const val THERMAL_FORECAST_SECONDS = 10
    private const val THERMAL_SAMPLE_INTERVAL_MS = 10_000L

    enum class BottleneckType {
        NO_DATA,
        THERMAL_BOUND,
        GPU_BOUND,
        RAM_STUTTER_BOUND,
        HEADROOM_AVAILABLE,
        OPTIMAL
    }

    data class ThermalHeadroomStatus(
        val headroomRatio: Float,
        val label: String,
        val isThrottleRisk: Boolean
    )

    data class AdaptiveTuningReport(
        val bottleneck: BottleneckType,
        val sessionsAnalyzed: Int,
        val avgFps: Float,
        val avg1PctLow: Int,
        val peakBatteryTempC: Float,
        val summaryHeadline: String,
        val boosterRecommendation: String,
        val inGameRecommendation: String,
        val suggestedGovernorMode: Int,
        val suggestedRefreshRate: Int,
        val suggestedRenderScale: Float
    )

    private val dbExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastThermalSample: Pair<Long, ThermalHeadroomStatus>? = null

    @JvmStatic
    @Synchronized
    fun readLiveThermalHeadroom(context: Context): ThermalHeadroomStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return ThermalHeadroomStatus(Float.NaN, "STD", false)
        }
        val now = SystemClock.elapsedRealtime()
        lastThermalSample?.let { (sampleTime, cached) ->
            if (now - sampleTime < THERMAL_SAMPLE_INTERVAL_MS) {
                return cached
            }
        }

        val status = try {
            val pm = context.getSystemService(PowerManager::class.java)
            val ratio = pm?.getThermalHeadroom(THERMAL_FORECAST_SECONDS) ?: Float.NaN
            interpretThermalHeadroom(ratio)
        } catch (t: RuntimeException) {
            Log.w(TAG, "Thermal headroom query failed", t)
            ThermalHeadroomStatus(Float.NaN, "STD", false)
        }
        lastThermalSample = now to status
        return status
    }

    internal fun interpretThermalHeadroom(ratio: Float): ThermalHeadroomStatus {
        if (!ratio.isFinite() || ratio < 0f) {
            return ThermalHeadroomStatus(Float.NaN, "STD", false)
        }
        return when {
            ratio >= 1.0f -> ThermalHeadroomStatus(ratio, "THROTTLING", true)
            ratio >= 0.88f -> ThermalHeadroomStatus(ratio, "THROTTLE RISK", true)
            ratio >= 0.72f -> ThermalHeadroomStatus(ratio, "WARM", false)
            else -> ThermalHeadroomStatus(ratio, "COOL", false)
        }
    }

    @JvmStatic
    @JvmOverloads
    fun analyzeForPackageAsync(
        context: Context,
        packageName: String,
        baselineTargetFps: Int,
        baselineDisplayHz: Int,
        baselineRenderScale: Float,
        baselineGovernorMode: Int,
        gameTitle: String? = null,
        onResult: (AdaptiveTuningReport) -> Unit
    ) {
        val appContext = context.applicationContext ?: context
        val resolvedTitle = gameTitle?.takeIf { it.isNotBlank() } ?: resolveAppLabel(appContext, packageName)

        dbExecutor.execute {
            val report = try {
                val allSessions = TelemetryDatabase.getInstance(appContext)
                    .sessionDao()
                    .getAllSessionsNewestFirst()
                analyzeHistory(
                    newestFirst = allSessions,
                    packageName = packageName,
                    gameTitle = resolvedTitle,
                    baselineTargetFps = baselineTargetFps,
                    baselineDisplayHz = baselineDisplayHz,
                    baselineRenderScale = baselineRenderScale,
                    baselineGovernorMode = baselineGovernorMode
                )
            } catch (t: RuntimeException) {
                Log.w(TAG, "Could not analyze session history", t)
                noDataReport(baselineGovernorMode, baselineDisplayHz, baselineRenderScale)
            }
            mainHandler.post { onResult(report) }
        }
    }

    internal fun analyzeHistory(
        newestFirst: List<GameSessionEntity>,
        packageName: String,
        gameTitle: String?,
        baselineTargetFps: Int,
        baselineDisplayHz: Int,
        baselineRenderScale: Float,
        baselineGovernorMode: Int
    ): AdaptiveTuningReport {
        val cleanPkg = packageName.trim()
        val cleanTitle = gameTitle?.trim().orEmpty()

        val sessions = newestFirst.asSequence()
            .filter { s ->
                s.durationSeconds >= MIN_DURATION_SECONDS &&
                    s.avgFps.isFinite() && s.avgFps > 5f &&
                    matchesSession(s, cleanPkg, cleanTitle)
            }
            .take(MAX_SESSIONS)
            .toList()

        if (sessions.isEmpty()) {
            return noDataReport(baselineGovernorMode, baselineDisplayHz, baselineRenderScale)
        }

        val avgFps = sessions.map { it.avgFps }.average().toFloat()
        val lowSamples = sessions.filter { it.fps1PercentLow > 0 }
        val avg1PctLow = if (lowSamples.isNotEmpty()) {
            lowSamples.map { it.fps1PercentLow }.average().roundToInt()
        } else {
            0
        }
        val peakBattTemp = sessions
            .map { it.peakBatteryTemp }
            .filter { it.isFinite() && it > 0f }
            .maxOrNull() ?: 0f
        val totalThrottles = sessions.sumOf { it.throttlingEventsCount.coerceAtLeast(0) }

        val targetFps = (if (baselineTargetFps > 0) baselineTargetFps else baselineDisplayHz.coerceAtLeast(60)).toFloat()
        val coolerScale = stepDownRenderScale(baselineRenderScale)
        val coolerHz = if (baselineDisplayHz >= 120) 90 else 60
        val avgFpsInt = avgFps.roundToInt()

        return when {
            peakBattTemp >= 42.5f || totalThrottles >= 2 -> {
                AdaptiveTuningReport(
                    bottleneck = BottleneckType.THERMAL_BOUND,
                    sessionsAnalyzed = sessions.size,
                    avgFps = avgFps,
                    avg1PctLow = avg1PctLow,
                    peakBatteryTempC = peakBattTemp,
                    summaryHeadline = String.format(
                        Locale.US,
                        "Thermal Bound (%d sessions, Peak %.1fC, %d throttle events)",
                        sessions.size,
                        peakBattTemp,
                        totalThrottles
                    ),
                    boosterRecommendation = "Booster: Step down to ${coolerHz}Hz + ${(coolerScale * 100).toInt()}% Render Scale (Balanced mode).",
                    inGameRecommendation = "In-Game: Lower shadows/post-processing one notch and avoid charging while playing.",
                    suggestedGovernorMode = PerformanceGovernor.MODE_BALANCED,
                    suggestedRefreshRate = coolerHz,
                    suggestedRenderScale = coolerScale
                )
            }

            avgFps < targetFps * 0.85f -> {
                AdaptiveTuningReport(
                    bottleneck = BottleneckType.GPU_BOUND,
                    sessionsAnalyzed = sessions.size,
                    avgFps = avgFps,
                    avg1PctLow = avg1PctLow,
                    peakBatteryTempC = peakBattTemp,
                    summaryHeadline = String.format(
                        Locale.US,
                        "GPU Bound (%d sessions, Avg %d FPS vs %d target)",
                        sessions.size,
                        avgFpsInt,
                        targetFps.roundToInt()
                    ),
                    boosterRecommendation = "Booster: Step down to ${(coolerScale * 100).toInt()}% Render Scale at ${baselineDisplayHz}Hz (Turbo mode).",
                    inGameRecommendation = "In-Game: Drop resolution scale or AA/shadows by one tier to sustain target FPS.",
                    suggestedGovernorMode = PerformanceGovernor.MODE_TURBO,
                    suggestedRefreshRate = baselineDisplayHz,
                    suggestedRenderScale = coolerScale
                )
            }

            avg1PctLow > 0 && avg1PctLow < avgFps * 0.68f -> {
                AdaptiveTuningReport(
                    bottleneck = BottleneckType.RAM_STUTTER_BOUND,
                    sessionsAnalyzed = sessions.size,
                    avgFps = avgFps,
                    avg1PctLow = avg1PctLow,
                    peakBatteryTempC = peakBattTemp,
                    summaryHeadline = "Frame Pacing / RAM Bound ($avg1PctLow FPS 1% Low vs $avgFpsInt Avg)",
                    boosterRecommendation = "Booster: Run RAM Clean before launch and enable Net Shield to keep 6 GB LPDDR4X clear.",
                    inGameRecommendation = "In-Game: Set Textures to Medium to reduce streaming hitches within 6 GB RAM headroom.",
                    suggestedGovernorMode = baselineGovernorMode,
                    suggestedRefreshRate = baselineDisplayHz,
                    suggestedRenderScale = baselineRenderScale
                )
            }

            avgFps >= targetFps * 0.95f && peakBattTemp > 0f && peakBattTemp < 38.5f -> {
                AdaptiveTuningReport(
                    bottleneck = BottleneckType.HEADROOM_AVAILABLE,
                    sessionsAnalyzed = sessions.size,
                    avgFps = avgFps,
                    avg1PctLow = avg1PctLow,
                    peakBatteryTempC = peakBattTemp,
                    summaryHeadline = String.format(
                        Locale.US,
                        "Thermal & GPU Headroom Available (Avg %d FPS, Peak %.1fC)",
                        avgFpsInt,
                        peakBattTemp
                    ),
                    boosterRecommendation = "Booster: Safe to push 100% Native Render Scale + 120Hz (Turbo mode).",
                    inGameRecommendation = "In-Game: Safe to raise frame rate cap or texture clarity while thermals remain under 38.5C.",
                    suggestedGovernorMode = PerformanceGovernor.MODE_TURBO,
                    suggestedRefreshRate = 120,
                    suggestedRenderScale = 1.0f
                )
            }

            else -> {
                AdaptiveTuningReport(
                    bottleneck = BottleneckType.OPTIMAL,
                    sessionsAnalyzed = sessions.size,
                    avgFps = avgFps,
                    avg1PctLow = avg1PctLow,
                    peakBatteryTempC = peakBattTemp,
                    summaryHeadline = "Optimal Pacing ($avgFpsInt Avg FPS across ${sessions.size} sessions)",
                    boosterRecommendation = "Booster: Current profile holds stable frame pacing and safe thermals.",
                    inGameRecommendation = "In-Game: Keep current graphics preset; no further adjustment needed.",
                    suggestedGovernorMode = baselineGovernorMode,
                    suggestedRefreshRate = baselineDisplayHz,
                    suggestedRenderScale = baselineRenderScale
                )
            }
        }
    }

    private fun matchesSession(session: GameSessionEntity, cleanPkg: String, cleanTitle: String): Boolean {
        val sPkg = session.packageName?.trim().orEmpty()
        val sName = session.gameName?.trim().orEmpty()
        if (cleanPkg.isNotEmpty() && (sPkg.equals(cleanPkg, ignoreCase = true) || sName.equals(cleanPkg, ignoreCase = true))) {
            return true
        }
        if (cleanTitle.isNotEmpty() && (sPkg.equals(cleanTitle, ignoreCase = true) || sName.equals(cleanTitle, ignoreCase = true))) {
            return true
        }
        return false
    }

    private fun stepDownRenderScale(currentScale: Float): Float {
        return when {
            currentScale > 0.92f -> 0.85f
            currentScale > 0.80f -> 0.75f
            else -> currentScale
        }
    }

    private fun noDataReport(
        baselineGovernorMode: Int,
        baselineDisplayHz: Int,
        baselineRenderScale: Float
    ): AdaptiveTuningReport {
        return AdaptiveTuningReport(
            bottleneck = BottleneckType.NO_DATA,
            sessionsAnalyzed = 0,
            avgFps = 0f,
            avg1PctLow = 0,
            peakBatteryTempC = 0f,
            summaryHeadline = "No Match Telemetry Recorded Yet",
            boosterRecommendation = "Play at least 1 match (>= 1 min) with Cockpit HUD active to unlock adaptive tuning.",
            inGameRecommendation = "In-Game: Baseline Dimensity 7300 preset is active below.",
            suggestedGovernorMode = baselineGovernorMode,
            suggestedRefreshRate = baselineDisplayHz,
            suggestedRenderScale = baselineRenderScale
        )
    }

    private fun resolveAppLabel(context: Context, packageName: String): String? {
        if (packageName.isBlank()) return null
        return try {
            val pm = context.packageManager
            val ai = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(ai).toString()
        } catch (_: Throwable) {
            null
        }
    }
}
