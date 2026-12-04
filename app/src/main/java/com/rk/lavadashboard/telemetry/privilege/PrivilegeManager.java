package com.rk.lavadashboard.telemetry.privilege;

import android.content.Context;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.util.Log;

import com.rk.lavadashboard.BuildConfig;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import rikka.shizuku.Shizuku;

/**
 * Singleton Privilege Broker:
 * 1. ROOT (su -> UID 0)
 * 2. BUILT_IN_ADB (PC USB ADB or Wireless ADB daemon -> UID 2000)
 * 3. SHIZUKU (Shizuku Binder -> UID 2000)
 * 4. BASIC_API (Standard Android APIs)
 */
public class PrivilegeManager {
    private static final String TAG = "PrivilegeManager";
    public static final String DAEMON_SOCKET_NAME = "rk_lava_telemetry_v2";
    private static final String END_MARKER = "__LAVA_EOF__";

    public static final Set<String> PROTECTED_PACKAGES = Collections.unmodifiableSet(
        new HashSet<>(Arrays.asList(
            "moe.shizuku.privileged.api",
            "moe.shizuku.manager",
            "com.rk.lavadashboard",
            BuildConfig.APPLICATION_ID,
            "com.android.systemui",
            "com.android.shell",
            "com.android.permissioncontroller"
        ))
    );

    public static boolean isProtectedPackage(String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) return true;
        return PROTECTED_PACKAGES.contains(pkg) || pkg.startsWith("moe.shizuku.");
    }

    private static volatile PrivilegeManager instance;

    private final Context context;
    private volatile PrivilegeMode currentMode = PrivilegeMode.BASIC_API;
    private volatile boolean shizukuDozeWhitelisted = false;
    private final ExecutorService shizukuExecutor = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "LavaShizukuWorker");
        t.setDaemon(true);
        return t;
    });

    private final Shizuku.OnBinderReceivedListener binderReceivedListener = this::detectHighestTier;
    private final Shizuku.OnBinderDeadListener binderDeadListener = () -> currentMode = PrivilegeMode.BASIC_API;

    private PrivilegeManager(Context context) {
        this.context = context.getApplicationContext();
        if (BuildConfig.ENABLE_SHIZUKU_TOOLS) {
            try {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener);
                Shizuku.addBinderDeadListener(binderDeadListener);
            } catch (Throwable ignored) {}
            writePcHelperScript();
        }
        detectHighestTier();
    }

    public static PrivilegeManager getInstance(Context context) {
        if (instance == null) {
            synchronized (PrivilegeManager.class) {
                if (instance == null) {
                    instance = new PrivilegeManager(context);
                }
            }
        }
        return instance;
    }

    /**
     * Exact single-line PC USB ADB command users run in PowerShell / Terminal / CMD.
     */
    public String getPcUsbActivationCommand() {
        writePcHelperScript();
        return "adb shell sh /sdcard/Android/data/" + context.getPackageName() + "/files/start_lava_daemon.sh";
    }

    /**
     * Writes the detached UID 2000 daemon launcher script to external app files.
     */
    public synchronized void writePcHelperScript() {
        try {
            File dir = context.getExternalFilesDir(null);
            if (dir == null) return;
            if (!dir.exists()) dir.mkdirs();
            File script = new File(dir, "start_lava_daemon.sh");
            try (java.io.InputStream in = context.getAssets().open("start_lava_daemon.sh");
                 java.io.FileOutputStream out = new java.io.FileOutputStream(new File(dir, "start_lava_daemon.tmp"))) {
                byte[] bytes = new byte[4096];
                int count;
                while ((count = in.read(bytes)) != -1) out.write(bytes, 0, count);
            }
            if (!new File(dir, "start_lava_daemon.tmp").renameTo(script)) Log.w(TAG, "Could not update USB launcher");
        } catch (Throwable ignored) {}
    }

    public synchronized PrivilegeMode detectHighestTier() {
        if (!BuildConfig.ENABLE_SHIZUKU_TOOLS) {
            currentMode = PrivilegeMode.BASIC_API;
            return currentMode;
        }
        // 1. Check if daemon is already running (started via PC USB ADB, Wireless ADB, or Root)
        String pingResp = executeDaemonCommand("PING");
        if (pingResp != null && pingResp.startsWith("PONG:")) {
            int uid = parseUid(pingResp);
            currentMode = (uid == 0) ? PrivilegeMode.ROOT : PrivilegeMode.BUILT_IN_ADB;
            Log.d(TAG, "Connected to active TelemetryDaemonServer UID=" + uid);
            return currentMode;
        }

        // 2. Check Root (su) and auto-spawn daemon
        if (checkRootAccess()) {

            currentMode = PrivilegeMode.ROOT;
            Log.d(TAG, "Privilege tier active: ROOT");
            return currentMode;
        }

        // 3. Check Shizuku
        if (checkShizukuAccess()) {
            currentMode = PrivilegeMode.SHIZUKU;
            Log.d(TAG, "Privilege tier active: SHIZUKU");
            return currentMode;
        }

        // 4. Fallback: Basic API
        currentMode = PrivilegeMode.BASIC_API;
        Log.d(TAG, "Privilege tier active: BASIC_API");
        return currentMode;
    }

    public PrivilegeMode getCurrentMode() {
        return currentMode;
    }

    public boolean isElevated() {
        if (!BuildConfig.ENABLE_SHIZUKU_TOOLS) {
            return false;
        }
        if (currentMode == PrivilegeMode.BASIC_API && checkShizukuAccess()) {
            currentMode = PrivilegeMode.SHIZUKU;
            Log.d(TAG, "Promoted to active SHIZUKU tier in isElevated()");
        }
        return currentMode != PrivilegeMode.BASIC_API;
    }

    public String executeShellCommand(String cmd) {
        if (!BuildConfig.ENABLE_SHIZUKU_TOOLS) {
            return "";
        }
        if (cmd == null || cmd.trim().isEmpty()) return "";

        if (currentMode == PrivilegeMode.BASIC_API) {
            if (checkShizukuAccess()) {
                currentMode = PrivilegeMode.SHIZUKU;
                Log.d(TAG, "Promoted to active SHIZUKU tier dynamically");
            }
        }

        switch (currentMode) {
            case ROOT:
                String rootDaemonRes = executeDaemonCommand(cmd);
                if (rootDaemonRes != null) return rootDaemonRes;
                return executeRootCommand(cmd);

            case BUILT_IN_ADB:
                String adbResult = executeDaemonCommand(cmd);
                if (adbResult != null) return adbResult;
                // Daemon died or phone rebooted -> downgrade cleanly
                currentMode = PrivilegeMode.BASIC_API;
                break;

            case SHIZUKU:
                String shizukuResult = executeShizukuCommand(cmd);
                if (shizukuResult != null) return shizukuResult;
                if (!checkShizukuAccess()) {
                    currentMode = PrivilegeMode.BASIC_API;
                }
                break;

            case BASIC_API:
            default:
                break;
        }

        return executeBasicCommand(cmd);
    }

    public String readSysNode(String path) {
        if (path == null || path.isEmpty()) return "";
        return executeShellCommand("cat " + path);
    }

    private int parseUid(String pong) {
        try {
            return Integer.parseInt(pong.substring(5).trim());
        } catch (Exception e) {
            return 2000;
        }
    }

    private boolean checkRootAccess() {
        try {
            File su = new File("/system/bin/su");
            File suXbin = new File("/system/xbin/su");
            if (!su.exists() && !suXbin.exists()) {
                String whichSu = executeBasicCommand("which su");
                if (whichSu == null || whichSu.isEmpty()) return false;
            }
            java.lang.Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line = reader.readLine();
            p.waitFor();
            return line != null && line.contains("uid=0");
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void trySpawnDaemonWithRoot() {
        try {
            String apkPath = context.getPackageCodePath();
            String cmd = "CLASSPATH=" + apkPath + " setsid app_process /system/bin "
                    + "com.rk.lavadashboard.telemetry.daemon.TelemetryDaemonServer >/dev/null 2>&1 &";
            Runtime.getRuntime().exec(new String[]{"su", "-c", cmd}).waitFor();
        } catch (Throwable ignored) {}
    }

    private boolean checkShizukuAccess() {
        try {
            if (Shizuku.pingBinder()) {
                boolean granted = Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED;
                if (granted && !shizukuDozeWhitelisted) {
                    shizukuDozeWhitelisted = true;
                    new Thread(() -> {
                        try {
                            executeShizukuCommand("dumpsys deviceidle whitelist +moe.shizuku.privileged.api");
                        } catch (Throwable ignored) {}
                    }).start();
                }
                return granted;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private String executeRootCommand(String cmd) {
        StringBuilder sb = new StringBuilder();
        try {
            java.lang.Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(line);
                }
            }
            p.waitFor();
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private String executeDaemonCommand(String cmd) {
        try (LocalSocket s = new LocalSocket()) {
            s.connect(new LocalSocketAddress(DAEMON_SOCKET_NAME, LocalSocketAddress.Namespace.ABSTRACT));
            int peer = s.getPeerCredentials().getUid();
            if (peer != 0 && peer != 2000) return null;
            s.setSoTimeout(800);
            OutputStream os = s.getOutputStream();
            os.write((cmd + "\n").getBytes(StandardCharsets.UTF_8));
            os.flush();

            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (END_MARKER.equals(line)) break;
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(line);
                }
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private String executeShizukuCommand(String cmd) {
        final java.lang.Process[] procRef = new java.lang.Process[1];
        Future<String> future = null;
        try {
            Method newProcessMethod = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
            newProcessMethod.setAccessible(true);
            final java.lang.Process p = (java.lang.Process) newProcessMethod.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            if (p == null) return null;
            procRef[0] = p;
            try {
                p.getOutputStream().close();
            } catch (Throwable ignored) {}

            future = shizukuExecutor.submit(() -> {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
                     java.io.InputStream err = p.getErrorStream()) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (sb.length() > 0) sb.append("\n");
                        sb.append(line);
                    }
                    byte[] drain = new byte[512];
                    while (err.available() > 0 && err.read(drain) > 0) {
                        // Drain residual stderr without blocking
                    }
                } finally {
                    try {
                        p.destroy();
                    } catch (Throwable ignored) {}
                }
                return sb.toString();
            });

            return future.get(2000, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            if (future != null) {
                future.cancel(true);
            }
            if (procRef[0] != null) {
                try {
                    procRef[0].destroyForcibly();
                } catch (Throwable ignored) {}
            }
            return null;
        }
    }

    public boolean isShizukuAvailable() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public boolean isShizukuGranted() {
        try {
            return Shizuku.pingBinder() && Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public void requestShizukuPermission(int requestCode) {
        try {
            if (Shizuku.pingBinder()) {
                if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    Shizuku.requestPermission(requestCode);
                }
            }
        } catch (Throwable ignored) {}
    }

    private String executeBasicCommand(String cmd) {
        StringBuilder sb = new StringBuilder();
        try {
            java.lang.Process p = Runtime.getRuntime().exec(new String[]{"sh", "-c", cmd});
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(line);
                }
            }
            p.waitFor();
        } catch (Exception ignored) {}
        return sb.toString();
    }
}
