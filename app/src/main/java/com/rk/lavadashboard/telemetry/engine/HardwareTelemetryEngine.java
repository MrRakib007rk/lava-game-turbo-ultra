package com.rk.lavadashboard.telemetry.engine;

import android.content.Context;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;

import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;
import com.rk.lavadashboard.telemetry.privilege.PrivilegeMode;

/**
 * Singleton Hardware Telemetry Engine combining thermal zones, SurfaceFlinger FPS,
 * GPU load, battery electrical power, and system status into unified LiveMetrics.
 */
public class HardwareTelemetryEngine {
    private static volatile HardwareTelemetryEngine instance;

    private final Context context;
    private final PrivilegeManager privilegeManager;
    private final ThermalNodeScanner thermalScanner;
    private final SurfaceFlingerFpsMonitor fpsMonitor;

    private final BatteryManager batteryManager;
    private final PowerManager powerManager;
    private String lastPssPackage;
    private long lastPssReadMs;
    private Long lastPssKb;
    private volatile LiveMetrics latestMetrics = new LiveMetrics();

    public static class LiveMetrics {
        public int fps = -1;
        public int fps1PercentLow = -1;
        public float frameTimeMs = -1f;
        public float cpuTempC = -1f;
        public float gpuTempC = -1f;
        public float socTempC = -1f;
        public int cpuLoadPct = -1;
        public int gpuLoadPct = -1;
        public String activeGamePkg = null;
        public Long gamePssKb;
        public float powerWatts = 0f;
        public int batteryCurrentMa = 0;
        public int thermalStatus = 0;
        public PrivilegeMode mode = PrivilegeMode.BASIC_API;

        public boolean isValid() {
            return fps > 0 || cpuTempC > 0 || gpuTempC > 0 || gpuLoadPct >= 0;
        }
    }

    private HardwareTelemetryEngine(Context context) {
        this.context = context.getApplicationContext();
        this.privilegeManager = PrivilegeManager.getInstance(this.context);
        this.thermalScanner = new ThermalNodeScanner(this.privilegeManager);
        this.fpsMonitor = new SurfaceFlingerFpsMonitor(this.context, this.privilegeManager);

        this.batteryManager = (BatteryManager) this.context.getSystemService(Context.BATTERY_SERVICE);
        this.powerManager = (PowerManager) this.context.getSystemService(Context.POWER_SERVICE);
    }

    public static HardwareTelemetryEngine getInstance(Context context) {
        if (instance == null) {
            synchronized (HardwareTelemetryEngine.class) {
                if (instance == null) {
                    instance = new HardwareTelemetryEngine(context);
                }
            }
        }
        return instance;
    }

    public synchronized LiveMetrics sampleMetrics() {
        LiveMetrics m = new LiveMetrics();
        m.mode = privilegeManager.getCurrentMode();

        String sample = com.rk.lavadashboard.CollectorSamples.latest();
        if (sample != null) {
            for (String field : sample.split("\\|")) {
                int split = field.indexOf(':');
                if (split <= 0) continue;
                String value = field.substring(split + 1);
                try {
                    switch (field.substring(0, split)) {
                        case "GAME": m.activeGamePkg = value; break;
                        case "FPS": m.fps = Integer.parseInt(value); break;
                        case "CPU": m.cpuTempC = Float.parseFloat(value); break;
                        case "GPUTEMP": m.gpuTempC = Float.parseFloat(value); break;
                        case "BUSY": m.cpuLoadPct = Integer.parseInt(value); break;
                        case "GPU": m.gpuLoadPct = Integer.parseInt(value); break;
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        if (m.fps <= 0 || m.activeGamePkg == null || m.activeGamePkg.trim().isEmpty()) {
            m.fps = -1;
            SurfaceFlingerFpsMonitor.FpsResult direct = fpsMonitor.sampleFps();
            if (direct.activePackage != null && !direct.activePackage.trim().isEmpty()) {
                m.activeGamePkg = direct.activePackage;
                m.fps = direct.fps;
                m.fps1PercentLow = direct.fps1PercentLow;
                m.frameTimeMs = direct.avgFrameTimeMs;
            }
        }

        if (!Float.isFinite(m.cpuTempC) || m.cpuTempC <= 0f) m.cpuTempC = thermalScanner.getCpuTemp();
        if (!Float.isFinite(m.gpuTempC) || m.gpuTempC <= 0f) m.gpuTempC = thermalScanner.getGpuTemp();
        if (m.gpuLoadPct < 0 || m.gpuLoadPct > 100) m.gpuLoadPct = fpsMonitor.sampleGpuLoad();
        m.socTempC = thermalScanner.getSocTemp();

        // 4. Sample Battery Current & Power
        if (batteryManager != null) {
            try {
                int ua = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                if (ua != Integer.MIN_VALUE && ua != 0) {
                    m.batteryCurrentMa = ua / 1000;
                    android.content.Intent battery = context.registerReceiver(null,
                            new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
                    int mv = battery == null ? 0 : battery.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
                    if (mv > 0) m.powerWatts = (float) (Math.abs((double) ua) * mv / 1_000_000_000d);
                }
            } catch (Exception ignored) {}
        }

        // 5. Sample Thermal Status
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
            try {
                m.thermalStatus = powerManager.getCurrentThermalStatus();
            } catch (Exception ignored) {}
        }

        m.gamePssKb = sampleGamePss(m.activeGamePkg);
        latestMetrics = m;
        return m;
    }

    private Long sampleGamePss(String activity) {
        if (!privilegeManager.isElevated() || activity == null) return null;
        String pkg = activity.split("/", 2)[0].trim();
        if (!pkg.matches("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+")) return null;
        long now = android.os.SystemClock.elapsedRealtime();
        if (pkg.equals(lastPssPackage) && now - lastPssReadMs < 10_000L) return lastPssKb;
        lastPssPackage = pkg;
        lastPssReadMs = now;
        lastPssKb = null;
        String output = privilegeManager.executeShellCommand("dumpsys meminfo " + pkg);
        if (output != null) {
            // TOTAL PSS is per process in a multi-process dump. Use only the
            // first process's total and label the series as process memory.
            java.util.regex.Matcher pss = java.util.regex.Pattern
                    .compile("(?m)^\\s*TOTAL PSS:\\s*(\\d+)").matcher(output);
            if (pss.find()) lastPssKb = Long.parseLong(pss.group(1));
        }
        return lastPssKb;
    }

    public LiveMetrics getLatestMetrics() {
        return latestMetrics;
    }

    public PrivilegeManager getPrivilegeManager() {
        return privilegeManager;
    }

    public void release() {
        thermalScanner.invalidate();
    }
}
