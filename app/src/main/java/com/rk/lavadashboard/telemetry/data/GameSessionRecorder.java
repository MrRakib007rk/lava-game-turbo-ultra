package com.rk.lavadashboard.telemetry.data;

import android.content.Context;

import com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Singleton Game Session Recorder:
 * Mirrors every game session into SQLite Room database asynchronously:
 * - Persists 1Hz telemetry snapshots (FPS, frame time, temps, power, thermals).
 * - Aggregates statistical report data (true 1% low, averages, thermal delta, battery drain).
 */
public class GameSessionRecorder {
    private static volatile GameSessionRecorder instance;

    private final Context context;
    private final TelemetryDatabase database;
    private final SessionDao dao;

    private volatile long activeSessionId = -1L;
    private volatile long lastSavedSessionId = -1L;
    private volatile boolean isRecording = false;

    private int elapsedSeconds = 0;
    private long startTimestampMillis = 0L;
    private String currentPackageName = "";
    private String currentGameTitle = "";
    private float initialBatteryTempC = 0f;
    private int initialBatteryLevel = 0;

    // In-memory cache for fast mathematical calculation upon session end
    private final List<Integer> sessionFpsList = new ArrayList<>();
    private final List<Float> sessionFrameTimesMs = new ArrayList<>();
    private float peakCpuTemp = 0f;
    private float peakGpuTemp = 0f;
    private float peakBatteryTemp = 0f;
    private float totalPowerWatts = 0f;
    private int powerSampleCount = 0;
    private int throttlingEvents = 0;

    private GameSessionRecorder(Context context) {
        this.context = context.getApplicationContext();
        this.database = TelemetryDatabase.getInstance(this.context);
        this.dao = database.sessionDao();
    }

    public static GameSessionRecorder getInstance(Context context) {
        if (instance == null) {
            synchronized (GameSessionRecorder.class) {
                if (instance == null) {
                    instance = new GameSessionRecorder(context);
                }
            }
        }
        return instance;
    }

    public synchronized void startSession(Context context, String gameName, float batteryTempC, int batteryLevel) {
        isRecording = true;
        elapsedSeconds = 0;
        startTimestampMillis = System.currentTimeMillis();
        currentGameTitle = (gameName != null && !gameName.isEmpty()) ? gameName : "Active Game";
        currentPackageName = currentGameTitle;
        initialBatteryTempC = batteryTempC;
        initialBatteryLevel = batteryLevel;

        sessionFpsList.clear();
        sessionFrameTimesMs.clear();
        peakCpuTemp = 0f;
        peakGpuTemp = 0f;
        peakBatteryTemp = batteryTempC;
        totalPowerWatts = 0f;
        powerSampleCount = 0;
        throttlingEvents = 0;

        TelemetryDatabase.databaseWriteExecutor.execute(() -> {
            GameSessionEntity entity = new GameSessionEntity();
            entity.gameName = currentGameTitle;
            entity.packageName = currentPackageName;
            entity.startTimeMillis = startTimestampMillis;
            entity.batteryStartPct = initialBatteryLevel;
            entity.peakBatteryTemp = initialBatteryTempC;

            long id = dao.insertSession(entity);
            activeSessionId = id;
        });
    }

    public synchronized void recordSample(Context context, int fps, float batteryTempC, int batteryLevel) {
        if (!isRecording) return;

        elapsedSeconds++;

        // Query real-time metrics from HardwareTelemetryEngine
        HardwareTelemetryEngine.LiveMetrics m = HardwareTelemetryEngine.getInstance(context).getLatestMetrics();
        if (m == null) m = new HardwareTelemetryEngine.LiveMetrics();

        int sampledFps = fps > 0 ? fps : (m.fps > 0 ? m.fps : 0);
        float frameTime = m.frameTimeMs > 0 ? m.frameTimeMs : (sampledFps > 0 ? 1000f / sampledFps : 0f);
        // Do not fake CPU/GPU thermals with battery temp; store 0f if not directly available from sysfs
        float cpuTemp = m.cpuTempC > 0 ? m.cpuTempC : 0f;
        float gpuTemp = m.gpuTempC > 0 ? m.gpuTempC : 0f;
        float battTemp = batteryTempC > 0 ? batteryTempC : 0f;
        float powerWatts = m.powerWatts;
        int thermalStatus = m.thermalStatus;
        Long gamePssKb = m.gamePssKb;

        if (sampledFps > 0) {
            sessionFpsList.add(sampledFps);
            sessionFrameTimesMs.add(frameTime);
        }

        if (cpuTemp > peakCpuTemp) peakCpuTemp = cpuTemp;
        if (gpuTemp > peakGpuTemp) peakGpuTemp = gpuTemp;
        if (battTemp > peakBatteryTemp) peakBatteryTemp = battTemp;
        if (powerWatts > 0f) {
            totalPowerWatts += powerWatts;
            powerSampleCount++;
        }
        if (thermalStatus >= 3) {
            throttlingEvents++;
        }

        final int sec = elapsedSeconds;
        final int fFps = sampledFps;
        final float fFt = frameTime;
        final float fCpu = cpuTemp;
        final float fGpu = gpuTemp;
        final float fBatt = battTemp;
        final float fWatts = powerWatts;
        final int fTherm = thermalStatus;

        // Queued in single-threaded FIFO executor to eliminate session ID race condition
        TelemetryDatabase.databaseWriteExecutor.execute(() -> {
            long targetSessionId = activeSessionId;
            if (targetSessionId <= 0) return;

            TelemetrySampleEntity s = new TelemetrySampleEntity();
            s.sessionId = targetSessionId;
            s.elapsedSeconds = sec;
            s.fps = fFps;
            s.frameTimeMs = fFt;
            s.cpuTemp = fCpu;
            s.gpuTemp = fGpu;
            s.batteryTemp = fBatt;
            s.powerWatts = fWatts;
            s.thermalStatus = fTherm;
            s.gamePssKb = gamePssKb;

            dao.insertSample(s);
        });
    }

    public synchronized void stopSession(Context context, float endBatteryTempC, int endBatteryLevel) {
        if (!isRecording) return;

        isRecording = false;

        final long endTime = System.currentTimeMillis();
        final int duration = elapsedSeconds;
        final int batEnd = endBatteryLevel > 0 ? endBatteryLevel : initialBatteryLevel;
        final int batDrain = Math.max(0, initialBatteryLevel - batEnd);

        // Compute metrics
        float avgFps = 0f;
        int minFps = 0;
        int maxFps = 0;
        int fps1PctLow = 0;
        float avgFt = 0f;

        if (!sessionFpsList.isEmpty()) {
            int total = 0;
            minFps = Integer.MAX_VALUE;
            maxFps = Integer.MIN_VALUE;
            for (int f : sessionFpsList) {
                total += f;
                if (f < minFps) minFps = f;
                if (f > maxFps) maxFps = f;
            }
            avgFps = (float) total / sessionFpsList.size();

            // True 1% Low FPS: Average of the lowest 1% of samples
            List<Integer> sorted = new ArrayList<>(sessionFpsList);
            Collections.sort(sorted);
            int low1pCount = Math.max(1, (int) Math.ceil(sorted.size() * 0.01));
            int low1pSum = 0;
            for (int i = 0; i < low1pCount; i++) {
                low1pSum += sorted.get(i);
            }
            fps1PctLow = Math.round((float) low1pSum / low1pCount);

            float totalFt = 0f;
            for (float ft : sessionFrameTimesMs) totalFt += ft;
            avgFt = totalFt / Math.max(1, sessionFrameTimesMs.size());
        }

        final float finalAvgFps = avgFps;
        final int finalMinFps = minFps == Integer.MAX_VALUE ? 0 : minFps;
        final int finalMaxFps = maxFps == Integer.MIN_VALUE ? 0 : maxFps;
        final int final1PctLow = fps1PctLow;
        final float finalAvgFt = avgFt;
        final float finalAvgWatts = powerSampleCount > 0 ? totalPowerWatts / powerSampleCount : 0f;
        final float finalPeakCpu = peakCpuTemp;
        final float finalPeakGpu = peakGpuTemp;
        final float finalPeakBatt = Math.max(peakBatteryTemp, endBatteryTempC);
        final int finalThrottling = throttlingEvents;

        TelemetryDatabase.databaseWriteExecutor.execute(() -> {
            long targetSessionId = activeSessionId;
            if (targetSessionId <= 0) return;
            lastSavedSessionId = targetSessionId;
            activeSessionId = -1L;

            GameSessionEntity entity = dao.getSessionById(targetSessionId);
            if (entity != null) {
                entity.endTimeMillis = endTime;
                entity.durationSeconds = duration;
                entity.avgFps = finalAvgFps;
                entity.minFps = finalMinFps;
                entity.maxFps = finalMaxFps;
                entity.fps1PercentLow = final1PctLow;
                entity.avgFrameTimeMs = finalAvgFt;
                entity.peakCpuTemp = finalPeakCpu;
                entity.peakGpuTemp = finalPeakGpu;
                entity.peakBatteryTemp = finalPeakBatt;
                entity.batteryEndPct = batEnd;
                entity.batteryDrainPercent = batDrain;
                entity.avgPowerWatts = finalAvgWatts;
                entity.throttlingEventsCount = finalThrottling;

                dao.updateSession(entity);
            }
        });
    }

    public synchronized void cancelSession() {
        if (activeSessionId > 0) {
            final long id = activeSessionId;
            activeSessionId = -1L;
            isRecording = false;
            TelemetryDatabase.databaseWriteExecutor.execute(() -> dao.deleteSession(id));
        }
        isRecording = false;
        elapsedSeconds = 0;
    }

    public long getActiveSessionId() {
        return activeSessionId;
    }

    public long getLastSavedSessionId() {
        return lastSavedSessionId;
    }

    public boolean isRecording() {
        return isRecording;
    }
}
