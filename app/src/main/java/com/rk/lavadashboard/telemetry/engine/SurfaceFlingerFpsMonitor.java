package com.rk.lavadashboard.telemetry.engine;

import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Monitors true presented FPS via SurfaceFlinger BLAST/SurfaceView layer latency
 * and MediaTek Mali-G615 GPU busy loads on Android 15/16.
 */
public class SurfaceFlingerFpsMonitor {
    private final PrivilegeManager privilegeManager;
    private String lastPackage = null;
    private String lastLayer = null;
    private long lastPresentation = 0L;
    private int lastComputedFps = -1;
    private int lastComputed1PercentLow = -1;

    public SurfaceFlingerFpsMonitor(PrivilegeManager privilegeManager) {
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
        FpsResult result = new FpsResult();
        if (!privilegeManager.isElevated()) {
            return result;
        }

        String activePkg = detectActivePackage();
        result.activePackage = activePkg;
        if (activePkg == null || activePkg.isEmpty()) {
            return result;
        }

        String layer = findSurfaceFlingerLayerForPackage(activePkg);
        if (layer == null) {
            lastLayer = null;
            lastPackage = null;
            return result;
        }
        result.activeLayer = layer;
        String quotedLayer = "'" + layer.replace("'", "'\\''") + "'";
        String raw = privilegeManager.executeShellCommand("dumpsys SurfaceFlinger --latency " + quotedLayer);
        if (raw == null || raw.trim().isEmpty()) {
            return result;
        }

        String[] lines = raw.split("\n");
        if (lines.length < 3) return result;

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

            if (presentedTimestampsNs.size() < 2) return result;

            long newestNs = presentedTimestampsNs.get(presentedTimestampsNs.size() - 1);
            if (lastPresentation > 0 && newestNs == lastPresentation) {
                // No new frame was presented in the last sample period
                result.fps = lastComputedFps > 0 ? lastComputedFps : -1;
                result.fps1PercentLow = lastComputed1PercentLow > 0 ? lastComputed1PercentLow : -1;
                return result;
            }
            lastPresentation = newestNs;

            // Sample within the most recent 1.0 second
            long cutoffNs = newestNs - 1_000_000_000L;
            List<Float> durationsMs = new ArrayList<>();
            float totalMs = 0f;
            for (int i = 1; i < presentedTimestampsNs.size(); i++) {
                long t1 = presentedTimestampsNs.get(i - 1);
                long t2 = presentedTimestampsNs.get(i);
                if (t2 < cutoffNs) continue;
                float dtMs = (t2 - t1) / 1_000_000f;
                // Discard unrealistic anomalies (> 150ms or <= 0ms)
                if (dtMs > 0.5f && dtMs < 150.0f) {
                    durationsMs.add(dtMs);
                    totalMs += dtMs;
                }
            }

            if (!durationsMs.isEmpty()) {
                float avgMs = totalMs / durationsMs.size();
                result.avgFrameTimeMs = avgMs;
                result.fps = Math.round(1000f / avgMs);

                // True 1% Low FPS from 99th percentile slowest frame interval
                Collections.sort(durationsMs, Collections.reverseOrder());
                int p99Count = Math.max(1, (int) Math.ceil(durationsMs.size() * 0.05));
                float slowSum = 0f;
                for (int i = 0; i < p99Count; i++) slowSum += durationsMs.get(i);
                float p99Ms = slowSum / p99Count;
                result.fps1PercentLow = Math.min(result.fps, Math.max(1, Math.round(1000f / p99Ms)));

                lastComputedFps = result.fps;
                lastComputed1PercentLow = result.fps1PercentLow;
            }
        } catch (Exception ignored) {}

        return result;
    }

    public int sampleGpuLoad() {
        if (!privilegeManager.isElevated()) return -1;

        String gedRaw = privilegeManager.readSysNode("/sys/module/ged/parameters/gpu_busy");
        if (gedRaw != null && !gedRaw.trim().isEmpty()) {
            try {
                int val = Integer.parseInt(gedRaw.trim().replaceAll("[^0-9]", ""));
                if (val >= 0 && val <= 100) return val;
            } catch (Exception ignored) {}
        }

        String maliRaw = privilegeManager.readSysNode("/sys/class/misc/mali0/device/utilization");
        if (maliRaw != null && !maliRaw.trim().isEmpty()) {
            try {
                int val = Integer.parseInt(maliRaw.trim().replaceAll("[^0-9]", ""));
                if (val >= 0 && val <= 100) return val;
            } catch (Exception ignored) {}
        }

        return -1;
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
            if (!line.contains(pkg)) continue;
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
        if (dump != null) {
            for (String line : dump.split("\n")) {
                if (line.contains("mCurrentFocus") && line.contains("{") && line.contains("}")) {
                    int start = line.indexOf('{');
                    int end = line.indexOf('}', start);
                    if (start >= 0 && end > start) {
                        String[] parts = line.substring(start + 1, end).trim().split("\\s+");
                        if (parts.length >= 3) {
                            String win = parts[2];
                            int slash = win.indexOf('/');
                            String pkg = slash > 0 ? win.substring(0, slash) : win;
                            if (!pkg.contains("com.rk.lavadashboard") && !pkg.contains("com.android.systemui")) {
                                return pkg;
                            }
                        }
                    }
                }
            }
            for (String line : dump.split("\n")) {
                if (line.contains("mFocusedApp") && line.contains("{") && line.contains("}")) {
                    int slash = line.indexOf('/');
                    if (slash > 0) {
                        int space = line.lastIndexOf(' ', slash);
                        if (space >= 0) {
                            return line.substring(space + 1, slash).trim();
                        }
                    }
                }
            }
        }
        return null;
    }
}
