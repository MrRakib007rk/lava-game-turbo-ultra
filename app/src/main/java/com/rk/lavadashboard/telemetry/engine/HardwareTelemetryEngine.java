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
        this.fpsMonitor = new SurfaceFlingerFpsMonitor(this.privilegeManager);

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
        } else {
            SurfaceFlingerFpsMonitor.FpsResult fpsResult = fpsMonitor.sampleFps();
            m.fps = fpsResult.fps;
            m.fps1PercentLow = fpsResult.fps1PercentLow;
            m.frameTimeMs = fpsResult.avgFrameTimeMs;
            m.activeGamePkg = fpsResult.activePackage;
    
            m.cpuTempC = thermalScanner.getCpuTemp();
            m.gpuTempC = thermalScanner.getGpuTemp();
            m.socTempC = thermalScanner.getSocTemp();
    
            m.gpuLoadPct = fpsMonitor.sampleGpuLoad();
    
        }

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

        latestMetrics = m;
        return m;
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
