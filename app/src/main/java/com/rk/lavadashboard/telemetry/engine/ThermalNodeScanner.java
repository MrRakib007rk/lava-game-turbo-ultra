package com.rk.lavadashboard.telemetry.engine;

import android.os.SystemClock;

import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Scans /sys/class/thermal/thermal_zone* and queries Android ThermalHAL via
 * dumpsys thermalservice to identify MediaTek Dimensity (MT6878/7300)
 * thermal zones (CPU, GPU, battery, SOC), caching paths and parsing temperatures in °C.
 */
public class ThermalNodeScanner {
    private static final String THERMAL_BASE = "/sys/class/thermal/thermal_zone";

    private final PrivilegeManager privilegeManager;
    private final Map<String, String> mappedZonePaths = new HashMap<>();
    private boolean isScanned = false;

    // ThermalHAL Cache (dumpsys thermalservice)
    private long lastHalQueryTime = 0L;
    private float cachedHalCpu = -1f;
    private float cachedHalGpu = -1f;
    private float cachedHalSoc = -1f;
    private float cachedHalBatt = -1f;
    private float cachedHalSkin = -1f;

    public ThermalNodeScanner(PrivilegeManager privilegeManager) {
        this.privilegeManager = privilegeManager;
    }

    public synchronized void scanZones() {
        if (isScanned) return;
        isScanned = true; // Mark scanned immediately so we never loop failed shell calls
        mappedZonePaths.clear();

        // Scan first 20 zones once for sysfs access
        for (int i = 0; i < 20; i++) {
            String typePath = THERMAL_BASE + i + "/type";
            String rawType = privilegeManager.readSysNode(typePath);
            if (rawType != null && !rawType.trim().isEmpty() && !rawType.contains("denied")) {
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
    }

    private synchronized void refreshHalTemperatures() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastHalQueryTime < 2000L && cachedHalCpu > 0) return;
        lastHalQueryTime = now;

        if (!privilegeManager.isElevated()) return;
        String raw = privilegeManager.executeShellCommand("dumpsys thermalservice");
        if (raw == null || raw.isEmpty()) return;

        int halIdx = raw.indexOf("Current temperatures from HAL:");
        String target = halIdx >= 0 ? raw.substring(halIdx) : raw;
        for (String line : target.split("\n")) {
            if (line.contains("Temperature{") && line.contains("mValue=") && line.contains("mName=")) {
                try {
                    int valStart = line.indexOf("mValue=") + 7;
                    int valEnd = line.indexOf(",", valStart);
                    int nameStart = line.indexOf("mName=") + 6;
                    int nameEnd = line.indexOf(",", nameStart);
                    if (nameEnd < 0) nameEnd = line.indexOf("}", nameStart);
                    if (valStart > 6 && valEnd > valStart && nameStart > 5 && nameEnd > nameStart) {
                        float val = Float.parseFloat(line.substring(valStart, valEnd).trim());
                        String name = line.substring(nameStart, nameEnd).trim().toUpperCase(Locale.US);
                        if ("CPU".equals(name) && val > 0 && val < 130) cachedHalCpu = val;
                        else if ("GPU".equals(name) && val > 0 && val < 130) cachedHalGpu = val;
                        else if ("SOC".equals(name) && val > 0 && val < 130) cachedHalSoc = val;
                        else if ("BATTERY".equals(name) && val > 0 && val < 130) cachedHalBatt = val;
                        else if ("SKIN".equals(name) && val > 0 && val < 130) cachedHalSkin = val;
                    }
                } catch (Exception ignored) {}
            }
        }
    }

    public float getCpuTemp() {
        float t = readTempFromKey("cpu");
        if (t > 0) return t;
        refreshHalTemperatures();
        return cachedHalCpu;
    }

    public float getGpuTemp() {
        float t = readTempFromKey("gpu");
        if (t > 0) return t;
        refreshHalTemperatures();
        return cachedHalGpu;
    }

    public float getSocTemp() {
        float t = readTempFromKey("soc");
        if (t > 0) return t;
        refreshHalTemperatures();
        return cachedHalSoc;
    }

    public float getBatteryTemp() {
        float t = readTempFromKey("battery");
        if (t > 0) return t;
        refreshHalTemperatures();
        return cachedHalBatt;
    }

    public float getSkinTemp() {
        refreshHalTemperatures();
        return cachedHalSkin;
    }

    private float readTempFromKey(String key) {
        if (!isScanned) {
            scanZones();
        }
        String path = mappedZonePaths.get(key);
        if (path == null) return -1f;

        String raw = privilegeManager.readSysNode(path);
        if (raw == null || raw.trim().isEmpty() || raw.contains("denied")) return -1f;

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
        cachedHalCpu = -1f;
        cachedHalGpu = -1f;
        cachedHalSoc = -1f;
        cachedHalBatt = -1f;
        cachedHalSkin = -1f;
    }
}
