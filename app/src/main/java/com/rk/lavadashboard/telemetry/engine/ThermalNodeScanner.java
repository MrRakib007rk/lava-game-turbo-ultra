package com.rk.lavadashboard.telemetry.engine;

import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Scans /sys/class/thermal/thermal_zone* to identify MediaTek Dimensity (MT6878/7300)
 * thermal zones (CPU, GPU, battery, SOC), caching paths and parsing temperatures in °C.
 */
public class ThermalNodeScanner {
    private static final String THERMAL_BASE = "/sys/class/thermal/thermal_zone";

    private final PrivilegeManager privilegeManager;
    private final Map<String, String> mappedZonePaths = new HashMap<>();
    private boolean isScanned = false;

    public ThermalNodeScanner(PrivilegeManager privilegeManager) {
        this.privilegeManager = privilegeManager;
    }

    public synchronized void scanZones() {
        if (isScanned) return;
        mappedZonePaths.clear();

        // Scan up to 55 zones
        for (int i = 0; i < 55; i++) {
            String typePath = THERMAL_BASE + i + "/type";
            String rawType = privilegeManager.readSysNode(typePath);
            if (rawType != null && !rawType.trim().isEmpty()) {
                String type = rawType.trim().toLowerCase(Locale.US);
                String tempPath = THERMAL_BASE + i + "/temp";

                if (type.contains("cpu") || type.contains("mtktscpu") || type.contains("cluster")) {
                    if (!mappedZonePaths.containsKey("cpu")) {
                        mappedZonePaths.put("cpu", tempPath);
                    }
                } else if (type.contains("gpu") || type.contains("mali") || type.contains("ged")) {
                    if (!mappedZonePaths.containsKey("gpu")) {
                        mappedZonePaths.put("gpu", tempPath);
                    }
                } else if (type.contains("soc") || type.contains("ap") || type.contains("board")) {
                    if (!mappedZonePaths.containsKey("soc")) {
                        mappedZonePaths.put("soc", tempPath);
                    }
                } else if (type.contains("batt") || type.contains("bms")) {
                    if (!mappedZonePaths.containsKey("battery")) {
                        mappedZonePaths.put("battery", tempPath);
                    }
                }
            }
        }

        isScanned = !mappedZonePaths.isEmpty();
    }

    public float getCpuTemp() {
        return readTempFromKey("cpu");
    }

    public float getGpuTemp() {
        return readTempFromKey("gpu");
    }

    public float getSocTemp() {
        return readTempFromKey("soc");
    }

    public float getBatteryTemp() {
        return readTempFromKey("battery");
    }

    private float readTempFromKey(String key) {
        if (!isScanned) {
            scanZones();
        }
        String path = mappedZonePaths.get(key);
        if (path == null) return -1f;

        String raw = privilegeManager.readSysNode(path);
        if (raw == null || raw.trim().isEmpty()) return -1f;

        try {
            float val = Float.parseFloat(raw.trim());
            // MediaTek thermal zones report in millidegrees (e.g. 42000 = 42.0°C)
            if (val > 1000f) {
                val /= 1000f;
            }
            if (val > 0f && val < 130f) {
                return val;
            }
        } catch (Exception ignored) {}

        return -1f;
    }

    public void invalidate() {
        isScanned = false;
        mappedZonePaths.clear();
    }
}
