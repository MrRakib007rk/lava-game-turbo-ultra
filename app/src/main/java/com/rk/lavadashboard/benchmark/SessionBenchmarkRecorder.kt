package com.rk.lavadashboard.benchmark

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Thread-safe, O(1)-memory match telemetry accumulator.
 * Uses a fixed 145-bucket FPS histogram (0..144 FPS) for exact O(145) 1% Low FPS
 * calculation and stride-compacted 120-point timeline storage.
 */
object SessionBenchmarkRecorder {

    private const val HISTOGRAM_BUCKETS = 145
    private const val TIMELINE_CAPACITY = 120

    data class SessionSummary(
        @JvmField val packageName: String,
        @JvmField val gameLabel: String,
        @JvmField val startTimeMs: Long,
        @JvmField val endTimeMs: Long,
        @JvmField val durationSec: Int,
        @JvmField val sampleCount: Int,
        @JvmField val minFps: Int,
        @JvmField val maxFps: Int,
        @JvmField val avgFps: Float,
        @JvmField val onePercentLowFps: Int,
        @JvmField val peakTempC: Float,
        @JvmField val startBatteryPct: Int,
        @JvmField val endBatteryPct: Int,
        @JvmField val avgPowerWatts: Float,
        @JvmField val timelinePoints: FloatArray,
        @JvmField val timelineCount: Int
    )

    private var recording = false
    private var activePkg = ""
    private var activeLabel = ""
    private var startTimeMs = 0L
    private var startBatteryPct = 0

    private val fpsHistogram = IntArray(HISTOGRAM_BUCKETS)
    private var sampleCount = 0
    private var fpsSum = 0L
    private var minFps = Int.MAX_VALUE
    private var maxFps = 0
    private var peakTempC = 0f
    private var powerSum = 0.0
    private var powerSamples = 0

    private val timeline = FloatArray(TIMELINE_CAPACITY)
    private var timelineCount = 0
    private var timelineStride = 1
    private var rawTickIndex = 0

    private var lastSummary: SessionSummary? = null

    @JvmStatic
    @Synchronized
    fun isRecording(): Boolean = recording

    @JvmStatic
    @Synchronized
    fun getActivePackage(): String? = if (recording) activePkg else null

    @JvmStatic
    @Synchronized
    fun startSession(pkg: String, label: String, batteryPct: Int, tempC: Float) {
        recording = true
        activePkg = pkg
        activeLabel = label.ifBlank { pkg }
        startTimeMs = System.currentTimeMillis()
        startBatteryPct = batteryPct.coerceIn(0, 100)

        fpsHistogram.fill(0)
        sampleCount = 0
        fpsSum = 0L
        minFps = Int.MAX_VALUE
        maxFps = 0
        peakTempC = if (tempC.isFinite() && tempC > 0f) tempC else 0f
        powerSum = 0.0
        powerSamples = 0

        timeline.fill(0f)
        timelineCount = 0
        timelineStride = 1
        rawTickIndex = 0
    }

    @JvmStatic
    @Synchronized
    fun recordSample(fps: Int, tempC: Float, powerWatts: Float) {
        if (!recording || fps <= 0) return

        val clampedFps = fps.coerceIn(0, HISTOGRAM_BUCKETS - 1)
        fpsHistogram[clampedFps]++
        sampleCount++
        fpsSum += fps
        if (fps < minFps) minFps = fps
        if (fps > maxFps) maxFps = fps

        if (tempC.isFinite() && tempC > peakTempC) {
            peakTempC = tempC
        }
        if (powerWatts.isFinite() && powerWatts > 0f) {
            powerSum += powerWatts
            powerSamples++
        }

        if (rawTickIndex % timelineStride == 0) {
            if (timelineCount >= TIMELINE_CAPACITY) {
                // Halve existing points into first 60 slots and double stride to stay O(1)
                var writeIdx = 0
                var readIdx = 0
                while (readIdx < TIMELINE_CAPACITY && writeIdx < TIMELINE_CAPACITY / 2) {
                    timeline[writeIdx] = timeline[readIdx]
                    writeIdx++
                    readIdx += 2
                }
                timelineCount = writeIdx
                timelineStride *= 2
            }
            if (timelineCount < TIMELINE_CAPACITY) {
                timeline[timelineCount++] = fps.toFloat()
            }
        }
        rawTickIndex++
    }

    @JvmStatic
    @Synchronized
    fun finishSession(endBatteryPct: Int): SessionSummary? {
        if (!recording) return null
        recording = false

        val endTimeMs = System.currentTimeMillis()
        val durationSec = max(0L, (endTimeMs - startTimeMs) / 1000L).toInt()
        if (durationSec < 5 || sampleCount <= 0) {
            return null
        }

        val avgFps = fpsSum.toFloat() / sampleCount.toFloat()
        val targetOnePctCount = max(1, ceil(sampleCount * 0.01).toInt())
        var cumulative = 0
        var onePercentLow = minFps
        for (bucket in 0 until HISTOGRAM_BUCKETS) {
            val freq = fpsHistogram[bucket]
            if (freq > 0) {
                cumulative += freq
                if (cumulative >= targetOnePctCount) {
                    onePercentLow = bucket
                    break
                }
            }
        }

        val summary = SessionSummary(
            packageName = activePkg,
            gameLabel = activeLabel,
            startTimeMs = startTimeMs,
            endTimeMs = endTimeMs,
            durationSec = durationSec,
            sampleCount = sampleCount,
            minFps = min(minFps, maxFps),
            maxFps = maxFps,
            avgFps = avgFps,
            onePercentLowFps = onePercentLow,
            peakTempC = peakTempC,
            startBatteryPct = startBatteryPct,
            endBatteryPct = endBatteryPct.coerceIn(0, 100),
            avgPowerWatts = if (powerSamples > 0) (powerSum / powerSamples).toFloat() else 0f,
            timelinePoints = timeline.copyOf(timelineCount),
            timelineCount = timelineCount
        )
        lastSummary = summary
        return summary
    }

    @JvmStatic
    @Synchronized
    fun getLastSummary(): SessionSummary? = lastSummary
}
