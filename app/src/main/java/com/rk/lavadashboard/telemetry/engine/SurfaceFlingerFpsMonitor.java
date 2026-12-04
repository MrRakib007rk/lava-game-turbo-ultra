package com.rk.lavadashboard.telemetry.engine;

import com.rk.lavadashboard.BuildConfig;
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;

import android.content.Context;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Monitors true presented FPS via SurfaceFlinger BLAST/SurfaceView layer latency
 * and MediaTek Mali-G615 GPU busy loads on Android 15/16.
 */
public class SurfaceFlingerFpsMonitor {
    private final Context context;
    private final PrivilegeManager privilegeManager;
    private String lastPackage = null;
    private String lastLayer = null;
    private boolean timestatsEnabled = false;
    private long lastTimestatsClearMs = 0L;

    public SurfaceFlingerFpsMonitor(PrivilegeManager privilegeManager) {
        this(null, privilegeManager);
    }

    public SurfaceFlingerFpsMonitor(Context context, PrivilegeManager privilegeManager) {
        this.context = context != null ? context.getApplicationContext() : null;
        this.privilegeManager = privilegeManager;
    }

    public static class FpsResult {
        public int fps = -1;
        public int fps1PercentLow = -1;
        public float avgFrameTimeMs = -1f;
        public String activeLayer = null;
        public String activePackage = null;
    }

    public FpsResult sampleFps() {
        return sampleFps(1_000_000_000L);
    }

    public FpsResult sampleFps(long windowNs) {
        FpsResult result = new FpsResult();
        if (!privilegeManager.isElevated()) {
            return result;
        }

        String activePkg = detectActivePackage();
        result.activePackage = activePkg;
        if (activePkg == null || activePkg.isEmpty() || !isTrackableForegroundApp(activePkg)) {
            return result;
        }

        String layer = findSurfaceFlingerLayerForPackage(activePkg);
        if (layer != null) {
            result.activeLayer = layer;
            String quotedLayer = "'" + layer.replace("'", "'\\''") + "'";
            String raw = privilegeManager.executeShellCommand("dumpsys SurfaceFlinger --latency " + quotedLayer);
            if (raw != null && !raw.trim().isEmpty()) {
                String[] lines = raw.split("\n");
                if (lines.length >= 3) {
                    parseLatencyLines(lines, windowNs, result);
                }
            }
        } else {
            lastLayer = null;
            lastPackage = null;
        }

        if (result.fps <= 0) {
            sampleFpsFromTimestats(activePkg, result);
        }

        return result;
    }

    private void parseLatencyLines(String[] lines, long windowNs, FpsResult result) {
        try {
            List<Long> presentedTimestampsNs = new ArrayList<>();
            for (int i = 1; i < lines.length; i++) {
                String line = lines[i].trim();
                if (line.isEmpty()) continue;
                String[] parts = line.split("\\s+");
                if (parts.length >= 3) {
                    try {
                        long presentedNs = Long.parseLong(parts[1]);
                        if (presentedNs > 0L && presentedNs != Long.MAX_VALUE) {
                            presentedTimestampsNs.add(presentedNs);
                        }
                    } catch (NumberFormatException ignored) {}
                }
            }

            if (presentedTimestampsNs.size() < 2) return;

            long newestNs = presentedTimestampsNs.get(presentedTimestampsNs.size() - 1);
            long ageNs = System.nanoTime() - newestNs;
            if (ageNs < 0 || ageNs > 2_000_000_000L) return;

            // Sample within the most recent window
            long cutoffNs = newestNs - Math.max(windowNs, 1_000_000_000L);
            List<Float> durationsMs = new ArrayList<>();
            float totalMs = 0f;
            for (int i = 1; i < presentedTimestampsNs.size(); i++) {
                long t1 = presentedTimestampsNs.get(i - 1);
                long t2 = presentedTimestampsNs.get(i);
                if (t2 < cutoffNs) continue;
                float dtMs = (t2 - t1) / 1_000_000f;
                // Discard unrealistic anomalies (> 150ms or <= 0.5ms)
                if (dtMs > 0.5f && dtMs < 150.0f) {
                    durationsMs.add(dtMs);
                    totalMs += dtMs;
                }
            }

            if (!durationsMs.isEmpty()) {
                float avgMs = totalMs / durationsMs.size();
                result.avgFrameTimeMs = avgMs;
                result.fps = Math.round(1000f / avgMs);

                // True 1% Low FPS from slowest 5% frame intervals
                Collections.sort(durationsMs, Collections.reverseOrder());
                int p99Count = Math.max(1, (int) Math.ceil(durationsMs.size() * 0.05));
                float slowSum = 0f;
                for (int i = 0; i < p99Count; i++) slowSum += durationsMs.get(i);
                float p99Ms = slowSum / p99Count;
                result.fps1PercentLow = Math.min(result.fps, Math.max(1, Math.round(1000f / p99Ms)));
            }
        } catch (Exception ignored) {}
    }

    private void sampleFpsFromTimestats(String pkg, FpsResult result) {
        long nowMs = android.os.SystemClock.elapsedRealtime();
        if (!timestatsEnabled) {
            privilegeManager.executeShellCommand("dumpsys SurfaceFlinger --timestats -enable");
            timestatsEnabled = true;
            lastTimestatsClearMs = nowMs;
            return;
        }

        String dump = privilegeManager.executeShellCommand("dumpsys SurfaceFlinger --timestats -dump");
        long elapsedMs = lastTimestatsClearMs > 0L ? (nowMs - lastTimestatsClearMs) : 0L;
        privilegeManager.executeShellCommand("dumpsys SurfaceFlinger --timestats -clear");
        lastTimestatsClearMs = nowMs;

        if (dump == null || dump.trim().isEmpty()) return;

        boolean inTargetLayer = false;
        int bestFps = -1;
        int bestFrames = 0;
        java.util.regex.Pattern avgFpsPat = java.util.regex.Pattern.compile("(?i)averageFPS\\s*[=:]\\s*([0-9]+(?:\\.[0-9]+)?)");
        java.util.regex.Pattern totalFramesPat = java.util.regex.Pattern.compile("(?i)totalFrames\\s*[=:]\\s*([0-9]+)");

        for (String rawLine : dump.split("\n")) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;

            if (line.startsWith("layerName") || line.startsWith("LayerName")) {
                inTargetLayer = line.contains(pkg + "/") || line.contains(pkg + "#") || line.contains(pkg);
                continue;
            }
            if (!inTargetLayer) continue;

            java.util.regex.Matcher mFps = avgFpsPat.matcher(line);
            if (mFps.find()) {
                try {
                    int parsed = Math.round(Float.parseFloat(mFps.group(1)));
                    if (parsed > bestFps && parsed <= 240) {
                        bestFps = parsed;
                    }
                } catch (NumberFormatException ignored) {}
            }

            java.util.regex.Matcher mFrames = totalFramesPat.matcher(line);
            if (mFrames.find()) {
                try {
                    int frames = Integer.parseInt(mFrames.group(1));
                    if (frames > bestFrames) {
                        bestFrames = frames;
                    }
                } catch (NumberFormatException ignored) {}
            }
        }

        if (bestFps <= 0 && bestFrames > 1 && elapsedMs >= 250L && elapsedMs <= 10_000L) {
            int computed = Math.round((bestFrames * 1000f) / elapsedMs);
            if (computed > 0 && computed <= 240) {
                bestFps = computed;
            }
        }

        if (bestFps > 0) {
            result.fps = bestFps;
            result.avgFrameTimeMs = 1000f / bestFps;
            if (result.fps1PercentLow <= 0) {
                result.fps1PercentLow = Math.max(1, Math.round(bestFps * 0.85f));
            }
        }
    }

    public static boolean isTrackableForegroundApp(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        String lower = pkg.toLowerCase(Locale.US);
        int slash = lower.indexOf('/');
        String cleanPkg = slash > 0 ? lower.substring(0, slash) : lower;
        if (cleanPkg.equals("com.rk.lavadashboard")
                || cleanPkg.equals(BuildConfig.APPLICATION_ID)
                || cleanPkg.equals("com.android.systemui")
                || cleanPkg.equals("android")
                || cleanPkg.contains("launcher")) {
            return false;
        }
        return true;
    }

    public int sampleGpuLoad() {
        if (!privilegeManager.isElevated()) return -1;

        int gedLoad = parseGpuLoad(privilegeManager.readSysNode("/sys/module/ged/parameters/gpu_busy"));
        if (gedLoad >= 0) return gedLoad;
        return parseGpuLoad(privilegeManager.readSysNode("/sys/class/misc/mali0/device/utilization"));
    }

    static int parseGpuLoad(String raw) {
        if (raw == null || !raw.trim().matches("[0-9]{1,3}\\s*%?")) return -1;
        int value = Integer.parseInt(raw.trim().replace("%", "").trim());
        return value <= 100 ? value : -1;
    }

    private String findSurfaceFlingerLayerForPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;

        // If package is same and cached layer is still active, test it directly
        if (pkg.equals(lastPackage) && lastLayer != null) {
            String test = privilegeManager.executeShellCommand("dumpsys SurfaceFlinger --latency '" + lastLayer.replace("'", "'\\''") + "'");
            if (test != null && test.contains("\n") && test.split("\n").length >= 3) {
                return lastLayer;
            }
        }

        String list = privilegeManager.executeShellCommand("dumpsys SurfaceFlinger --list");
        if (list == null || list.isEmpty()) return null;

        List<String> candidates = new ArrayList<>();
        for (String item : list.split("\n")) {
            String line = item.trim();
            if (!line.contains(pkg + "/") && !line.contains(pkg + "#")) continue;
            if (line.contains("Background") || line.contains("Bounds") || line.contains("InputSink")
                    || line.contains("animation-leash") || line.contains("Splash Screen")
                    || line.contains("Snapshot") || line.contains("StartingWindow")) {
                continue;
            }

            String cleaned = line.replaceFirst("^RequestedLayerState\\{", "")
                    .replaceFirst("(#[0-9]+)( [^}]*)?\\}$", "$1")
                    .replaceFirst("\\}$", "");
            if (!cleaned.isEmpty()) {
                // Priority: SurfaceView BLAST layers first
                if (cleaned.contains("SurfaceView") && cleaned.contains("BLAST")) {
                    candidates.add(0, cleaned);
                } else if (cleaned.contains("SurfaceView") || cleaned.contains("BLAST")) {
                    candidates.add(Math.min(1, candidates.size()), cleaned);
                } else {
                    candidates.add(cleaned);
                }
            }
        }

        for (int i = 0; i < Math.min(4, candidates.size()); i++) {
            String cand = candidates.get(i);
            String test = privilegeManager.executeShellCommand("dumpsys SurfaceFlinger --latency '" + cand.replace("'", "'\\''") + "'");
            if (test != null && test.split("\n").length >= 3) {
                lastPackage = pkg;
                lastLayer = cand;
                return cand;
            }
        }

        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private String detectActivePackage() {
        String dump = privilegeManager.executeShellCommand("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'");
        if (dump != null && !dump.trim().isEmpty()) {
            for (String line : dump.split("\n")) {
                if (line.contains("mCurrentFocus") && line.contains("{") && line.contains("}")) {
                    int start = line.indexOf('{');
                    int end = line.indexOf('}', start);
                    if (start >= 0 && end > start) {
                        String[] parts = line.substring(start + 1, end).trim().split("\\s+");
                        if (parts.length >= 3) {
                            String pkg = extractPkgFromSlash(parts[2]);
                            if (isNonOverlayPkg(pkg)) return pkg;
                        }
                    }
                }
            }
            for (String line : dump.split("\n")) {
                if (line.contains("mFocusedApp") && line.contains("{") && line.contains("}")) {
                    String pkg = parsePackageBeforeSlash(line);
                    if (isNonOverlayPkg(pkg)) return pkg;
                }
            }
        }

        // Android 15/16 fallback: query topResumedActivity / ResumedActivity
        String actDump = privilegeManager.executeShellCommand("dumpsys activity activities | grep -E 'topResumedActivity|ResumedActivity' | head -n 5");
        if (actDump != null && !actDump.trim().isEmpty()) {
            for (String line : actDump.split("\n")) {
                String pkg = parsePackageBeforeSlash(line);
                if (isNonOverlayPkg(pkg)) return pkg;
            }
        }
        return null;
    }

    private static String extractPkgFromSlash(String win) {
        if (win == null) return null;
        int slash = win.indexOf('/');
        return slash > 0 ? win.substring(0, slash).trim() : win.trim();
    }

    private static String parsePackageBeforeSlash(String line) {
        if (line == null) return null;
        int slash = line.indexOf('/');
        if (slash > 0) {
            int space = line.lastIndexOf(' ', slash);
            if (space >= 0 && space + 1 < slash) {
                return line.substring(space + 1, slash).trim();
            }
        }
        return null;
    }

    private static boolean isNonOverlayPkg(String pkg) {
        return pkg != null && !pkg.isEmpty()
                && !pkg.contains("com.rk.lavadashboard")
                && !pkg.contains("com.android.systemui");
    }

    public static boolean isKnownGame(Context context, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        String lower = pkg.toLowerCase(Locale.US);
        int slash = lower.indexOf('/');
        String cleanPkg = slash > 0 ? lower.substring(0, slash) : lower;
        if (context != null) {
            try {
                Set<String> autoGames = context.getSharedPreferences("lava_hud_prefs", Context.MODE_PRIVATE)
                        .getStringSet("auto_launch_games", null);
                if (autoGames != null && autoGames.contains(cleanPkg)) {
                    return true;
                }
            } catch (Throwable ignored) {}
            try {
                if (com.rk.lavadashboard.gameprofile.GameProfileCatalog.loadCatalog(context).containsKey(cleanPkg)) {
                    return true;
                }
            } catch (Throwable ignored) {}
        }
        return cleanPkg.contains("callofduty") || cleanPkg.contains("dfm") || cleanPkg.contains("gst")
                || cleanPkg.contains("mobile.legends") || cleanPkg.contains("ffi") || cleanPkg.contains("limelight")
                || cleanPkg.contains("minecraft") || cleanPkg.contains("pubg") || cleanPkg.contains("freefire");
    }
}
