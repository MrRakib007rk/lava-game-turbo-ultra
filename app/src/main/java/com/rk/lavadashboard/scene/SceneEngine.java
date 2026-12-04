package com.rk.lavadashboard.scene;

import android.content.Context;
import android.util.Log;

import com.rk.lavadashboard.telemetry.engine.CpuClusterTopology;
import com.rk.lavadashboard.telemetry.engine.DevicePlatformHelper;
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;
import com.rk.lavadashboard.telemetry.privilege.PrivilegeMode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Scene-parity MediaTek tuning engine.
 *
 * Re-implements, from behaviour observed in the Scene (com.omarea.vtools) shell
 * scripts, the practical on-device knobs that can be reproduced independently
 * in Game Turbo Ultra. No Scene code, assets or package identifiers are used or
 * copied; this is a clean-room functional port built on the existing
 * PrivilegeManager (ROOT / BUILT_IN_ADB / SHIZUKU / BASIC_API).
 *
 * Every method is safe to call from a background thread. All elevated writes
 * are no-ops when the privilege tier cannot reach them.
 */
public final class SceneEngine {
    private static final String TAG = "SceneEngine";

    public static final int MODE_POWERSAVE = 0;
    public static final int MODE_BALANCE = 1;
    public static final int MODE_PERFORMANCE = 2;
    public static final int MODE_FAST = 3;

    private static final String PPM_DIR = "/proc/ppm/";
    private static final String PPM_POLICY_STATUS = PPM_DIR + "policy_status";
    private static final String GED_DIR = "/sys/module/ged/parameters/";

    private static volatile SceneEngine instance;

    private final Context context;
    private final PrivilegeManager pm;

    private SceneEngine(Context context) {
        this.context = context.getApplicationContext();
        this.pm = PrivilegeManager.getInstance(this.context);
    }

    public static SceneEngine get(Context context) {
        if (instance == null) {
            synchronized (SceneEngine.class) {
                if (instance == null) {
                    instance = new SceneEngine(context);
                }
            }
        }
        return instance;
    }

    // ------------------------------------------------------------------
    // Privilege tier
    // ------------------------------------------------------------------

    public PrivilegeMode tier() {
        return pm.getCurrentMode();
    }

    public boolean isRoot() {
        return pm.getCurrentMode() == PrivilegeMode.ROOT;
    }

    public boolean isElevated() {
        return pm.isElevated();
    }

    public String tierLabel() {
        switch (pm.getCurrentMode()) {
            case ROOT: return "ROOT (UID 0)";
            case BUILT_IN_ADB: return "BUILT-IN ADB (UID 2000)";
            case SHIZUKU: return "SHIZUKU (UID 2000)";
            default: return "BASIC API (no elevation)";
        }
    }

    // ------------------------------------------------------------------
    // Shell helpers
    // ------------------------------------------------------------------

    /** Blocking shell execution via the privilege broker. */
    public String shell(String cmd) {
        try {
            String out = pm.executeShellCommand(cmd);
            return out == null ? "" : out;
        } catch (Throwable t) {
            return "";
        }
    }

    public String cat(String path) {
        return shell("cat " + path + " 2>/dev/null").trim();
    }

    public boolean fileExists(String path) {
        return shell("[ -f " + path + " ] && echo __YES__").contains("__YES__");
    }

    public boolean dirExists(String path) {
        return shell("[ -d " + path + " ] && echo __YES__").contains("__YES__");
    }

    public void writeNode(String path, Object value) {
        String v = String.valueOf(value).replace("'", "'\\''");
        shell("chmod 0664 " + path + " 2>/dev/null; echo '" + v + "' > " + path + " 2>/dev/null");
    }

    // ------------------------------------------------------------------
    // PPM (MediaTek Power Performance Manager)
    // ------------------------------------------------------------------

    public static final class PpmPolicy {
        public final int index;
        public final String name;
        public final boolean enabled;

        PpmPolicy(int index, String name, boolean enabled) {
            this.index = index;
            this.name = name;
            this.enabled = enabled;
        }
    }

    public boolean ppmSupported() {
        return dirExists(PPM_DIR);
    }

    public boolean ppmEnabled() {
        return cat(PPM_DIR + "enabled").contains("enabled");
    }

    public void setPpmEnabled(boolean enabled) {
        writeNode(PPM_DIR + "enabled", enabled ? "1" : "0");
    }

    public List<PpmPolicy> ppmPolicies() {
        List<PpmPolicy> out = new ArrayList<>();
        String raw = cat(PPM_POLICY_STATUS);
        if (raw.isEmpty()) return out;
        Pattern p = Pattern.compile("\\[(\\d+)]\\s*(\\S+?):\\s*(\\w+)");
        for (String line : raw.split("\n")) {
            Matcher m = p.matcher(line);
            if (m.find()) {
                try {
                    out.add(new PpmPolicy(
                            Integer.parseInt(m.group(1)),
                            m.group(2),
                            "enabled".equalsIgnoreCase(m.group(3))));
                } catch (Throwable ignored) {}
            }
        }
        return out;
    }

    public void setPpmPolicy(int index, boolean enabled) {
        writeNode(PPM_POLICY_STATUS, index + " " + (enabled ? "1" : "0"));
    }

    // ------------------------------------------------------------------
    // GED (MediaTek Graphics Engine Driver)
    // ------------------------------------------------------------------

    public static final class GedToggle {
        public final String node;
        public final String label;
        public final String value; // raw current value, may be ""

        GedToggle(String node, String label, String value) {
            this.node = node;
            this.label = label;
            this.value = value;
        }

        public boolean isOn() {
            return "1".equals(value.trim());
        }
    }

    private static final String[][] GED_NODES = {
            {"gpu_dvfs_enable", "GPU DVFS (dynamic freq/volt)"},
            {"gx_game_mode", "GX Game Mode"},
            {"ged_force_mdp_enable", "Force MDP composition"},
            {"boost_gpu_enable", "Boost GPU"},
            {"enable_cpu_boost", "Enable CPU Boost"},
            {"enable_gpu_boost", "Enable GPU Boost"},
            {"ged_boost_enable", "GED Boost"},
            {"ged_smart_boost", "GED Smart Boost"},
            {"gx_force_cpu_boost", "Force CPU Boost"},
            {"gx_dfps", "Dynamic FPS (GX DFPS)"}
    };

    public List<GedToggle> gedToggles() {
        List<GedToggle> out = new ArrayList<>();
        if (!dirExists(GED_DIR)) return out;
        for (String[] def : GED_NODES) {
            if (fileExists(GED_DIR + def[0])) {
                out.add(new GedToggle(def[0], def[1], cat(GED_DIR + def[0])));
            }
        }
        return out;
    }

    public void setGedNode(String node, int value) {
        writeNode(GED_DIR + node, String.valueOf(value));
    }

    // ------------------------------------------------------------------
    // CPU scheduler knobs
    // ------------------------------------------------------------------

    /** 0 = no boost, 1 = all, 2 = foreground */
    public int schedBoost() {
        String raw = cat("/sys/devices/system/cpu/sched/sched_boost");
        Matcher m = Pattern.compile("(\\d+)").matcher(raw);
        if (m.find()) {
            try { return Integer.parseInt(m.group(1)); } catch (Throwable ignored) {}
        }
        return -1;
    }

    public void setSchedBoost(int value) {
        writeNode("/sys/devices/system/cpu/sched/sched_boost", value);
    }

    /** 0 = HMP, 1 = EAS, 2 = hybrid */
    public int eas() {
        String raw = cat("/sys/devices/system/cpu/eas/enable");
        Matcher m = Pattern.compile("(\\d+)").matcher(raw);
        if (m.find()) {
            try { return Integer.parseInt(m.group(1)); } catch (Throwable ignored) {}
        }
        return -1;
    }

    public void setEas(int value) {
        writeNode("/sys/devices/system/cpu/eas/enable", value);
    }

    // ------------------------------------------------------------------
    // GPU frequency control
    // ------------------------------------------------------------------

    public List<Integer> gpuFreqs() {
        Set<Integer> set = new LinkedHashSet<>();
        String dump = cat("/proc/gpufreq/gpufreq_opp_dump");
        Matcher m = Pattern.compile("\\b(\\d{5,7})\\b").matcher(dump);
        while (m.find()) {
            try {
                int v = Integer.parseInt(m.group(1));
                if (v >= 100000 && v <= 2000000) set.add(v);
            } catch (Throwable ignored) {}
        }
        List<Integer> list = new ArrayList<>(set);
        Collections.sort(list, Collections.reverseOrder());
        return list;
    }

    public int gpuMaxFreq() {
        List<Integer> f = gpuFreqs();
        return f.isEmpty() ? 0 : f.get(0);
    }

    /** Currently locked GPU frequency in KHz, or 0 when DVFS is free-running. */
    public int gpuFreqLock() {
        String raw = cat("/proc/gpufreq/gpufreq_opp_freq");
        Matcher m = Pattern.compile("(\\d{5,7})").matcher(raw);
        int best = 0;
        while (m.find()) {
            try {
                int v = Integer.parseInt(m.group(1));
                if (v > best) best = v;
            } catch (Throwable ignored) {}
        }
        return best;
    }

    public boolean gpuDvfs() {
        Matcher m = Pattern.compile("(\\d+)").matcher(cat("/proc/mali/dvfs_enable"));
        if (m.find()) {
            try { return Integer.parseInt(m.group(1)) == 1; } catch (Throwable ignored) {}
        }
        return false;
    }

    public void setGpuDvfs(boolean enable) {
        writeNode("/proc/mali/dvfs_enable", enable ? "1" : "0");
        if (enable) {
            writeNode("/proc/gpufreq/gpufreq_opp_freq", "0");
        }
    }

    /** 0 releases the lock (DVFS on); a KHz value locks the GPU frequency. */
    public void setGpuFreqLock(int khz) {
        if (khz <= 0) {
            writeNode("/proc/mali/dvfs_enable", "1");
            writeNode("/proc/gpufreq/gpufreq_opp_freq", "0");
        } else {
            writeNode("/proc/mali/dvfs_enable", "0");
            writeNode("/proc/gpufreq/gpufreq_opp_freq", khz);
        }
    }

    // ------------------------------------------------------------------
    // Performance modes (port of Scene's MediaTek powercfg presets)
    // ------------------------------------------------------------------

    public String modeName(int mode) {
        switch (mode) {
            case MODE_POWERSAVE: return "POWER SAVE";
            case MODE_PERFORMANCE: return "PERFORMANCE";
            case MODE_FAST: return "FAST / EXTREME";
            default: return "BALANCE";
        }
    }

    private int clusterMax(int cluster) {
        String raw = cat("/proc/ppm/dump_cluster_" + cluster + "_dvfs_table");
        Matcher m = Pattern.compile("\\b(\\d{5,7})\\b").matcher(raw);
        int best = 0;
        while (m.find()) {
            try {
                int v = Integer.parseInt(m.group(1));
                if (v > best) best = v;
            } catch (Throwable ignored) {}
        }
        if (best > 0) return best;

        CpuClusterTopology topo = DevicePlatformHelper.discoverCpuClusterTopology(context);
        if (cluster != 0 && topo.getPolicyCount() == 1) {
            return 0;
        }
        long discoveredMax = (cluster == 0) ? topo.getLittleMaxFreqKhz() : topo.getBigMaxFreqKhz();
        if (discoveredMax > 0L && discoveredMax <= Integer.MAX_VALUE) {
            return (int) discoveredMax;
        }
        int policy = (cluster == 0)
                ? Math.max(0, topo.getLittlePolicyIndex())
                : (topo.getBigPolicyIndex() >= 0 ? topo.getBigPolicyIndex() : 4);
        raw = cat("/sys/devices/system/cpu/cpufreq/policy" + policy + "/cpuinfo_max_freq");
        m = Pattern.compile("\\b(\\d{5,8})\\b").matcher(raw);
        if (m.find()) {
            try { return Integer.parseInt(m.group(1)); } catch (Throwable ignored) {}
        }
        return 0;
    }

    private int snap(int target, int cluster) {
        List<Integer> table = dvfsTable(cluster);
        if (table.isEmpty()) return target;
        int best = table.get(table.size() - 1);
        for (int f : table) {
            if (f <= target) { best = f; break; }
        }
        return best;
    }

    private List<Integer> dvfsTable(int cluster) {
        String raw = cat("/proc/ppm/dump_cluster_" + cluster + "_dvfs_table");
        Set<Integer> set = new LinkedHashSet<>();
        Matcher m = Pattern.compile("\\b(\\d{5,7})\\b").matcher(raw);
        while (m.find()) {
            try { set.add(Integer.parseInt(m.group(1))); } catch (Throwable ignored) {}
        }
        List<Integer> list = new ArrayList<>(set);
        Collections.sort(list, Collections.reverseOrder());
        return list;
    }

    /**
     * Applies a MediaTek power profile. Mirrors the cluster min/max, PPM policy
     * bits, GPU lock, cpuset, EAS and UFS hints used by Scene's mt6873 preset.
     */
    public void applyMode(int mode) {
        if (!isRoot()) {
            Log.w(TAG, "applyMode requires ROOT; current tier " + tierLabel());
            return;
        }
        int max0 = clusterMax(0);
        int max1 = clusterMax(1);
        if (max0 <= 0) max0 = 2000000;
        if (max1 <= 0) max1 = 2600000;

        int min0, min1, mx0, mx1;
        switch (mode) {
            case MODE_POWERSAVE:
                min0 = (int) (max0 * 0.25f); min1 = (int) (max1 * 0.30f);
                mx0 = (int) (max0 * 0.70f); mx1 = (int) (max1 * 0.75f);
                break;
            case MODE_PERFORMANCE:
                min0 = (int) (max0 * 0.55f); min1 = (int) (max1 * 0.50f);
                mx0 = max0; mx1 = max1;
                break;
            case MODE_FAST:
                min0 = (int) (max0 * 0.90f); min1 = (int) (max1 * 0.75f);
                mx0 = max0; mx1 = max1;
                break;
            case MODE_BALANCE:
            default:
                min0 = (int) (max0 * 0.25f); min1 = (int) (max1 * 0.30f);
                mx0 = max0; mx1 = max1;
                break;
        }

        min0 = snap(min0, 0); min1 = snap(min1, 1);
        mx0 = snap(mx0, 0); mx1 = snap(mx1, 1);

        writeNode(PPM_DIR + "enabled", "1");

        boolean forceLimit = mode != MODE_POWERSAVE;
        boolean thermal = mode != MODE_FAST;
        boolean sysBoost = mode != MODE_POWERSAVE;

        setPpmPolicy(1, false);                 // UT
        setPpmPolicy(2, forceLimit);            // FORCE_LIMIT
        setPpmPolicy(3, false);                 // PWR_THRO
        setPpmPolicy(4, thermal);               // THERMAL
        setPpmPolicy(7, false);                 // USER_LIMIT
        setPpmPolicy(9, sysBoost);              // SYS_BOOST

        writeNode(PPM_DIR + "policy/hard_userlimit_min_cpu_freq", "0 " + min0);
        writeNode(PPM_DIR + "policy/hard_userlimit_min_cpu_freq", "1 " + min1);
        writeNode(PPM_DIR + "policy/hard_userlimit_max_cpu_freq", "0 " + mx0);
        writeNode(PPM_DIR + "policy/hard_userlimit_max_cpu_freq", "1 " + mx1);

        int gpuMax = gpuMaxFreq();
        int gpuTarget;
        switch (mode) {
            case MODE_POWERSAVE: gpuTarget = (int) (gpuMax * 0.40f); break;
            case MODE_PERFORMANCE: gpuTarget = (int) (gpuMax * 0.85f); break;
            case MODE_FAST: gpuTarget = gpuMax; break;
            default: gpuTarget = 0; break; // free-run DVFS
        }
        setGpuFreqLock(gpuTarget);

        if (mode == MODE_POWERSAVE) {
            writeNode("/dev/cpuset/background/cpus", "0-1");
            writeNode("/dev/cpuset/system-background/cpus", "0-3");
            writeNode("/dev/cpuset/foreground/cpus", "0-7");
            writeNode("/dev/cpuset/top-app/cpus", "0-7");
            writeNode("/dev/cpuset/restricted/cpus", "0-3");
            writeNode("/proc/cpuidle/enable", "1");
            writeNode("/sys/devices/system/cpu/cpufreq/schedutil/down_rate_limit_us", "0");
            writeNode("/sys/devices/system/cpu/cpufreq/schedutil/up_rate_limit_us", "2000");
            writeNode("/sys/devices/system/cpu/eas/enable", "1");
            writeNode("/proc/cpufreq/cpufreq_power_mode", "1");
            writeNode("/proc/cpufreq/cpufreq_cci_mode", "0");
            writeNode("/proc/ufs_perf", "0");
        } else if (mode == MODE_FAST) {
            writeNode("/dev/cpuset/background/cpus", "0");
            writeNode("/dev/cpuset/system-background/cpus", "0-3");
            writeNode("/dev/cpuset/foreground/cpus", "0-7");
            writeNode("/dev/cpuset/top-app/cpus", "0-7");
            writeNode("/dev/cpuset/restricted/cpus", "0-3");
            writeNode("/proc/cpuidle/enable", "0");
            writeNode("/sys/devices/system/cpu/cpufreq/schedutil/down_rate_limit_us", "50000");
            writeNode("/sys/devices/system/cpu/cpufreq/schedutil/up_rate_limit_us", "0");
            writeNode("/sys/devices/system/cpu/eas/enable", "1");
            writeNode("/proc/cpufreq/cpufreq_power_mode", "3");
            writeNode("/proc/cpufreq/cpufreq_cci_mode", "1");
            writeNode("/proc/ufs_perf", "2");
        } else if (mode == MODE_PERFORMANCE) {
            writeNode("/dev/cpuset/background/cpus", "0-1");
            writeNode("/dev/cpuset/system-background/cpus", "0-3");
            writeNode("/dev/cpuset/foreground/cpus", "0-7");
            writeNode("/dev/cpuset/top-app/cpus", "0-7");
            writeNode("/dev/cpuset/restricted/cpus", "0-3");
            writeNode("/proc/cpuidle/enable", "1");
            writeNode("/sys/devices/system/cpu/cpufreq/schedutil/down_rate_limit_us", "20000");
            writeNode("/sys/devices/system/cpu/cpufreq/schedutil/up_rate_limit_us", "0");
            writeNode("/sys/devices/system/cpu/eas/enable", "1");
            writeNode("/proc/cpufreq/cpufreq_power_mode", "3");
            writeNode("/proc/cpufreq/cpufreq_cci_mode", "1");
            writeNode("/proc/ufs_perf", "2");
        } else {
            writeNode("/proc/cpuidle/enable", "1");
            writeNode("/sys/devices/system/cpu/cpufreq/schedutil/down_rate_limit_us", "0");
            writeNode("/sys/devices/system/cpu/cpufreq/schedutil/up_rate_limit_us", "0");
            writeNode("/sys/devices/system/cpu/eas/enable", "1");
            writeNode("/proc/cpufreq/cpufreq_power_mode", "0");
            writeNode("/proc/cpufreq/cpufreq_cci_mode", "0");
            writeNode("/proc/ufs_perf", "0");
        }
    }

    // ------------------------------------------------------------------
    // Memory: ZRAM / swap / compaction
    // ------------------------------------------------------------------

    public String memSummary() {
        String raw = cat("/proc/meminfo");
        long total = 0, avail = 0, free = 0;
        for (String line : raw.split("\n")) {
            try {
                if (line.startsWith("MemTotal:")) total = Long.parseLong(field(line, 1));
                else if (line.startsWith("MemAvailable:")) avail = Long.parseLong(field(line, 1));
                else if (line.startsWith("MemFree:")) free = Long.parseLong(field(line, 1));
            } catch (Throwable ignored) {}
        }
        if (total <= 0) return "unavailable";
        long used = total - avail;
        return used / 1024 + " / " + total / 1024 + " MB used  •  "
                + avail / 1024 + " MB available  •  " + free / 1024 + " MB free";
    }

    public String swapSummary() {
        String raw = cat("/proc/swaps");
        String[] lines = raw.split("\n");
        if (lines.length <= 1) return "no active swap";
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < lines.length; i++) {
            String[] f = lines[i].trim().split("\\s+");
            if (f.length >= 4) {
                if (sb.length() > 0) sb.append("  •  ");
                sb.append(f[0]).append(" ").append(Long.parseLong(f[2]) / 1024).append(" MB");
            }
        }
        return sb.length() == 0 ? "no active swap" : sb.toString();
    }

    private String field(String line, int index) {
        String[] parts = line.trim().split("\\s+");
        return index < parts.length ? parts[index] : "0";
    }

    public void zramEnable(int sizeMb) {
        if (!isRoot()) return;
        int mb = sizeMb > 0 ? sizeMb : 768;
        StringBuilder sb = new StringBuilder();
        // Reset every existing zram swap device first.
        sb.append("for z in $(blkid | grep -o 'zram[0-9]*' | sort -u); do "
                + "swapoff /dev/block/$z 2>/dev/null; "
                + "echo \"${z#zram}\" > /sys/class/zram-control/hot_remove 2>/dev/null; "
                + "done; ");
        // Allocate a fresh device.
        sb.append("dev=$(cat /sys/class/zram-control/hot_add 2>/dev/null); "
                + "z=\"zram${dev:-0}\"; "
                + "echo lzo > /sys/block/$z/comp_algorithm 2>/dev/null; "
                + "echo 1 > /sys/block/$z/reset 2>/dev/null; "
                + "echo " + mb + "M > /sys/block/$z/disksize; "
                + "mkswap /dev/block/$z 2>/dev/null; "
                + "swapon /dev/block/$z 2>/dev/null; ");
        sb.append("echo 100 > /proc/sys/vm/swappiness 2>/dev/null");
        shell(sb.toString());
    }

    public void zramDisable() {
        if (!isRoot()) return;
        shell("swapoff /dev/block/zram0 2>/dev/null; "
                + "echo 0 > /sys/block/zram0/disksize 2>/dev/null; "
                + "echo 1 > /sys/block/zram0/reset 2>/dev/null; "
                + "echo 0 > /proc/sys/vm/swappiness 2>/dev/null");
    }

    public void forceCompact() {
        if (!isRoot()) return;
        shell("echo 3 > /proc/sys/vm/drop_caches 2>/dev/null; "
                + "echo 1 > /proc/sys/vm/compact_memory 2>/dev/null");
    }

    // ------------------------------------------------------------------
    // App freezer (works from shell tier too)
    // ------------------------------------------------------------------

    public void freezeApps(List<String> packages) {
        if (packages == null || packages.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        for (String pkg : packages) {
            String p = pkg.trim();
            if (p.isEmpty() || p.equals(context.getPackageName())) continue;
            sb.append("am force-stop ").append(p).append(" 2>/dev/null; ");
            sb.append("pm suspend ").append(p).append(" 2>/dev/null; ");
        }
        if (sb.length() > 0) shell(sb.toString());
    }

    public void unfreezeApps(List<String> packages) {
        if (packages == null || packages.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        for (String pkg : packages) {
            String p = pkg.trim();
            if (p.isEmpty() || p.equals(context.getPackageName())) continue;
            sb.append("pm unsuspend ").append(p).append(" 2>/dev/null; ");
        }
        if (sb.length() > 0) shell(sb.toString());
    }

    // ------------------------------------------------------------------
    // Maintenance
    // ------------------------------------------------------------------

    public String fstrim() {
        if (!isRoot()) return "ROOT required";
        return shell("fstrim /data 2>&1; fstrim /cache 2>&1; sm fstrim 2>&1");
    }

    public void dropCaches() {
        if (!isRoot()) return;
        shell("echo 3 > /proc/sys/vm/drop_caches 2>/dev/null");
    }

    // ------------------------------------------------------------------
    // Charging
    // ------------------------------------------------------------------

    private static final String CHARGE_MAX = "/sys/class/power_supply/battery/constant_charge_current_max";
    private static final String CHARGE_ENABLED = "/sys/class/power_supply/battery/battery_charging_enabled";
    private static final String CHARGE_SUSPEND = "/sys/class/power_supply/battery/input_suspend";

    public boolean fastChargeSupported() {
        return fileExists(CHARGE_MAX);
    }

    public String chargeCurrent() {
        if (!fileExists(CHARGE_MAX)) return "";
        return cat(CHARGE_MAX);
    }

    public void setChargeLimit(int milliamps) {
        if (!isRoot() || milliamps <= 0) return;
        // The node is expressed in micro-amps on MediaTek power supplies.
        writeNode(CHARGE_MAX, milliamps * 1000L);
    }

    public void disableCharging() {
        if (!isRoot()) return;
        if (fileExists(CHARGE_ENABLED) || fileExists(CHARGE_SUSPEND)) {
            writeNode(CHARGE_ENABLED, "0");
            writeNode(CHARGE_SUSPEND, "1");
        } else if (fileExists(CHARGE_MAX)) {
            writeNode(CHARGE_MAX, "0");
        }
    }

    public void restoreCharging() {
        if (!isRoot()) return;
        writeNode(CHARGE_ENABLED, "1");
        writeNode(CHARGE_SUSPEND, "0");
    }
}
