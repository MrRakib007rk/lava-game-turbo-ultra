package com.rk.lavadashboard;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class BenchmarkEngine {
    private static final String PREFS = "lava_bench_prefs";
    private static final String KEY_LAST_REPORT = "last_bench_report";

    public interface OnBenchmarkFinishedListener {
        void onFinished(String reportCard);
    }

    private static boolean isRecording = false;
    private static int elapsedSeconds = 0;
    private static final int AUTO_FINISH_LIMIT_SEC = 3600; // 1 hour max session

    private static final List<Integer> sampledFpsList = new ArrayList<>();
    private static float startTempC = 0f;
    private static float peakTempC = 0f;
    private static int startBattery = -1;
    private static String recordedGame = "Active Game";
    private static OnBenchmarkFinishedListener finishedListener;

    public static boolean isRecording() {
        return isRecording;
    }

    public static int getElapsedSeconds() {
        return elapsedSeconds;
    }

    public static String getElapsedFormatted() {
        int m = elapsedSeconds / 60;
        int s = elapsedSeconds % 60;
        return String.format(Locale.US, "%02d:%02d", m, s);
    }

    public static void startSession(String gameName, float currentTempC, int batteryLevel, OnBenchmarkFinishedListener listener) {
        isRecording = true;
        elapsedSeconds = 0;
        sampledFpsList.clear();
        recordedGame = (gameName != null && !gameName.isEmpty()) ? gameName : "Active Game";
        startTempC = currentTempC;
        peakTempC = currentTempC;
        startBattery = batteryLevel;
        finishedListener = listener;
    }

    public static void recordSample(Context context, int fps, float currentTempC, int currentBattery) {
        if (!isRecording) return;

        if (fps > 0) {
            sampledFpsList.add(fps);
        }

        if (currentTempC > peakTempC) {
            peakTempC = currentTempC;
        }

        elapsedSeconds++;

        if (elapsedSeconds >= AUTO_FINISH_LIMIT_SEC) {
            stopAndGenerateReport(context, currentTempC, currentBattery);
        }
    }

    public static String stopAndGenerateReport(Context context, float endTempC, int endBattery) {
        if (!isRecording && sampledFpsList.isEmpty()) {
            return getLastReport(context);
        }

        isRecording = false;
        String report = generateReport(context, endTempC, endBattery);

        if (finishedListener != null) {
            finishedListener.onFinished(report);
            finishedListener = null;
        }

        return report;
    }

    public static void cancelBenchmark() {
        isRecording = false;
        elapsedSeconds = 0;
        sampledFpsList.clear();
        finishedListener = null;
    }

    private static String generateReport(Context context, float endTempC, int endBattery) {
        if (sampledFpsList.isEmpty()) {
            return "Session incomplete: No game frame data recorded.";
        }

        int total = 0;
        int minFps = Integer.MAX_VALUE;
        int maxFps = Integer.MIN_VALUE;

        for (int fps : sampledFpsList) {
            total += fps;
            if (fps < minFps) minFps = fps;
            if (fps > maxFps) maxFps = fps;
        }

        float avgFps = (float) total / sampledFpsList.size();

        // 1% Low and 0.1% Low
        List<Integer> sorted = new ArrayList<>(sampledFpsList);
        Collections.sort(sorted);

        int onePctIdx = Math.max(0, (int) Math.floor(sorted.size() * 0.05)); // 5th percentile
        int zeroOnePctIdx = 0; // Worst sample

        int onePctLow = sorted.get(onePctIdx);
        int zeroOnePctLow = sorted.get(zeroOnePctIdx);

        // Frame Time Variance (Jitter in ms)
        float avgMs = 1000f / Math.max(1f, avgFps);
        float sumSqDiff = 0f;
        for (int fps : sampledFpsList) {
            float ms = 1000f / Math.max(1f, fps);
            float diff = ms - avgMs;
            sumSqDiff += diff * diff;
        }
        float jitterMs = (float) Math.sqrt(sumSqDiff / sampledFpsList.size());

        // Thermal Delta & Profile
        float tempDelta = endTempC - startTempC;
        String deltaStr = (tempDelta >= 0 ? "+" : "") + String.format(Locale.US, "%.1f°C", tempDelta);

        // Battery Drain
        int batStart = startBattery > 0 ? startBattery : 0;
        int batEnd = endBattery > 0 ? endBattery : batStart;
        int batDrain = Math.max(0, batStart - batEnd);
        int approxMah = Math.round((batDrain / 100f) * 5000); // 5000 mAh typical Lava battery

        // Stability Percentage (1% Low divided by Average FPS)
        float stabilityPct = Math.max(0, Math.min(100f, (avgFps > 0 ? (onePctLow / avgFps) * 100f : 0f)));

        // Stability Tag
        String stabilityGrade;
        if (stabilityPct >= 90f) {
            stabilityGrade = "EXCELLENT (Flawless)";
        } else if (stabilityPct >= 80f) {
            stabilityGrade = "VERY GOOD (Smooth)";
        } else if (stabilityPct >= 65f) {
            stabilityGrade = "STABLE (Minor Drops)";
        } else {
            stabilityGrade = "JANKY (Heavy Drops)";
        }

        String timeStr = new SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(new Date());
        int minutes = elapsedSeconds / 60;
        int seconds = elapsedSeconds % 60;
        String durationStr = (minutes > 0) ? (minutes + "m " + seconds + "s") : (seconds + "s");

        String report = String.format(Locale.US,
                "════════════════════════════════════\n"
                + "  RK GamerXtec • Game Turbo Ultra Report \n"
                + "════════════════════════════════════\n"
                + "• Game Title   : %s\n"
                + "• Session Time : %s (%d Samples)\n"
                + "• Date & Time  : %s\n"
                + "────────────────────────────────────\n"
                + "• Average FPS  : %.1f FPS\n"
                + "• Highest FPS  : %d FPS (Peak Rate)\n"
                + "• Lowest FPS   : %d FPS (Worst Dip)\n"
                + "• P5 sampled FPS  : %d FPS \n"
                + "• Minimum sample    : %d FPS \n"
                + "────────────────────────────────────\n"
                + "• Stability    : %.1f%%  [%s]\n"
                + "• Sample interval variation : ±%.2f ms\n"
                + "────────────────────────────────────\n"
                + "• Battery Temp : %.1f°C  Peak %.1f°C (%s)\n"
                + "• Battery Drop : %d%%  %d%% (-%d%% / ~%d mAh)\n"
                + "• Device Model : %s\n"
                + "• SoC Platform : %s\n"
                + "════════════════════════════════════",
                recordedGame, durationStr, sampledFpsList.size(), timeStr,
                avgFps, maxFps, minFps, onePctLow, zeroOnePctLow,
                stabilityPct, stabilityGrade, jitterMs,
                startTempC, peakTempC, deltaStr,
                batStart, batEnd, batDrain, approxMah,
                com.rk.lavadashboard.telemetry.engine.DevicePlatformHelper.resolveDeviceLabel(),
                com.rk.lavadashboard.telemetry.engine.DevicePlatformHelper.resolveSocLabel());

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_LAST_REPORT, report).apply();

        // Export and append match session to persistent logs
        try {
            File dir = context.getExternalFilesDir(null);
            if (dir == null) dir = context.getFilesDir();
            File txtLog = new File(dir, "LavaMatchHistory.txt");
            try (java.io.FileWriter fw = new java.io.FileWriter(txtLog, true)) {
                fw.write(report + "\n\n");
            }
            File csvLog = new File(dir, "LavaMatchHistory.csv");
            boolean writeHeader = !csvLog.exists();
            try (java.io.FileWriter fw = new java.io.FileWriter(csvLog, true)) {
                if (writeHeader) {
                    fw.write("Date,Game,Duration,AvgFPS,MaxFPS,MinFPS,OnePctLow,StabilityPct,JitterMs,StartTemp,PeakTemp,BatDrain\n");
                }
                fw.write(String.format(Locale.US, "\"%s\",\"%s\",\"%s\",%.1f,%d,%d,%d,%.1f,%.2f,%.1f,%.1f,%d\n",
                        timeStr, recordedGame, durationStr, avgFps, maxFps, minFps, onePctLow, stabilityPct, jitterMs, startTempC, peakTempC, batDrain));
            }
        } catch (Exception ignored) {}

        try {
            String csvLine = String.format(Locale.US, "\"%s\",\"%s\",\"%s\",%.1f,%d,%d,%d,%.1f,%.2f,%.1f,%.1f,%d",
                    timeStr, recordedGame, durationStr, avgFps, maxFps, minFps, onePctLow, stabilityPct, jitterMs, startTempC, peakTempC, batDrain);
            PerformanceGovernor.logMatchSession(csvLine);
        } catch (Exception ignored) {}

        return report;
    }

    public static String getLastReport(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LAST_REPORT, "No game session recorded yet. Tap [ SESSION ] on the HUD to track your next match!");
    }

    public static String getFullHistory(Context context) {
        try {
            File dir = context.getExternalFilesDir(null);
            if (dir == null) dir = context.getFilesDir();
            File txtLog = new File(dir, "LavaMatchHistory.txt");
            if (txtLog.exists() && txtLog.canRead()) {
                StringBuilder sb = new StringBuilder();
                try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(txtLog))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line).append("\n");
                    }
                }
                if (sb.length() > 0) return sb.toString();
            }
        } catch (Exception ignored) {}
        return getLastReport(context);
    }

    public static String getFullCsv(Context context) {
        try {
            File dir = context.getExternalFilesDir(null);
            if (dir == null) dir = context.getFilesDir();
            File csvLog = new File(dir, "LavaMatchHistory.csv");
            if (csvLog.exists() && csvLog.canRead()) {
                StringBuilder sb = new StringBuilder();
                try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(csvLog))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line).append("\n");
                    }
                }
                if (sb.length() > 0) return sb.toString();
            }
        } catch (Exception ignored) {}
        return "Date,Game,Duration,AvgFPS,MaxFPS,MinFPS,OnePctLow,StabilityPct,JitterMs,StartTemp,PeakTemp,BatDrain\n";
    }
}
