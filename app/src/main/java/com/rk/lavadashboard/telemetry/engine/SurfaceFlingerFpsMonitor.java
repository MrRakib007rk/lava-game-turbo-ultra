package com.rk.lavadashboard.telemetry.engine;

import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Monitors true presented FPS via SurfaceFlinger BLAST/SurfaceView layer latency
 * and MediaTek Mali-G615 GPU busy loads on Android 15.
 */
public class SurfaceFlingerFpsMonitor {
    private final PrivilegeManager privilegeManager;
    private String lastLayer;
    private long lastPresentation;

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

        String layer = findSurfaceFlingerLayerForPackage(activePkg);
        if (layer == null) {
            lastLayer = null;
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
                    long presentedNs = Long.parseLong(parts[1]);
                    if (presentedNs > 0L && presentedNs != Long.MAX_VALUE) {
                        presentedTimestampsNs.add(presentedNs);
                    }
                }
            }

            if (presentedTimestampsNs.size() < 2) return result;

            // Keep only the most recent 1.2 seconds of frames
            long newestNs = presentedTimestampsNs.get(presentedTimestampsNs.size() - 1);
            boolean advanced = layer.equals(lastLayer) && newestNs > lastPresentation;
            lastLayer = layer;
            lastPresentation = newestNs;
            if (!advanced) return result;
            long cutoffNs = newestNs - 1_200_000_000L;

            List<Float> durationsMs = new ArrayList<>();
            float totalMs = 0f;
            for (int i = 1; i < presentedTimestampsNs.size(); i++) {
                long t1 = presentedTimestampsNs.get(i - 1);
                long t2 = presentedTimestampsNs.get(i);
                if (t2 < cutoffNs) continue;
                float dtMs = (t2 - t1) / 1_000_000f;
                if (dtMs > 0f) {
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
                int p99Count = Math.max(1, (int) Math.ceil(durationsMs.size() * 0.01));
                float slowSum = 0f;
                for (int i = 0; i < p99Count; i++) slowSum += durationsMs.get(i);
                float p99Ms = slowSum / p99Count;
                result.fps1PercentLow = Math.min(result.fps, Math.max(1, Math.round(1000f / p99Ms)));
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
        String list = privilegeManager.executeShellCommand("dumpsys SurfaceFlinger --list");
        if (list == null || list.isEmpty()) return null;

        if (pkg == null || pkg.isEmpty()) return null;
        String candidate = null;
        for (String item : list.split("\n")) {
            String line = item.trim();
            if (!line.contains(pkg + "/") || !line.contains("SurfaceView") || !line.contains("BLAST")
                    || line.contains("Background") || line.contains("Bounds") || line.contains("InputSink")) continue;
            if (candidate != null) return null;
            candidate = line.replaceFirst("^RequestedLayerState\\{", "")
                    .replaceFirst("(#[0-9]+)( [^}]*)?\\}$", "$1");
        }
        return candidate;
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
                            return slash > 0 ? win.substring(0, slash) : win;
                        }
                    }
                }
            }
        }
        return null;
    }
}
