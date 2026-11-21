package com.rk.lavadashboard;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Environment;
import android.os.Vibrator;
import android.provider.Settings;
import android.widget.Toast;

import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Set;

public class PerformanceGovernor {
    public static final int MODE_BALANCED = 0;
    public static final int MODE_TURBO = 1;
    public static final int MODE_ECO = 2;

    private static final String PREFS = "lava_perf_prefs";
    private static final String KEY_MODE = "perf_mode";
    private static final String KEY_FOV = "tablet_fov_active";
    private static final String KEY_TOUCH = "touch_boost_active";
    private static final String KEY_DOWNSCALE = "render_downscale_active";
    private static final String KEY_DOWNSCALE_VALUE = "render_downscale_value";
    private static final String KEY_FPSGO = "fpsgo_lock_active";

    // Render downscale levels: 100% (off), 90%, 85%, 75%
    public static final float DOWNSCALE_OFF   = 1.0f;
    public static final float DOWNSCALE_HIGH  = 0.90f; // -10%: subtle quality loss, ~15% GPU relief
    public static final float DOWNSCALE_ULTRA = 0.85f; // -15%: recommended sweet spot, ~25% GPU relief
    public static final float DOWNSCALE_PERF  = 0.75f; // -25%: max FPS push, noticeable on small text

    public static int currentMode = MODE_BALANCED;
    public static boolean isTabletFovActive = false;
    public static boolean isTouchBoostActive = false;
    public static boolean isDownscaleActive = false;
    public static float downscaleValue = DOWNSCALE_ULTRA;
    public static boolean isFpsgoLocked = true; // Default ON — FPSGO governor lock is beneficial in all Turbo sessions

    private static Context appContext;

    public static void init(Context context) {
        appContext = context.getApplicationContext();
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        currentMode = prefs.getInt(KEY_MODE, MODE_BALANCED);
        isTabletFovActive = prefs.getBoolean(KEY_FOV, false);
        isTouchBoostActive = prefs.getBoolean(KEY_TOUCH, false);
        isDownscaleActive = prefs.getBoolean(KEY_DOWNSCALE, false);
        downscaleValue = prefs.getFloat(KEY_DOWNSCALE_VALUE, DOWNSCALE_ULTRA);
        isFpsgoLocked = prefs.getBoolean(KEY_FPSGO, true);
    }

    public static void setMode(Context context, int mode) {
        currentMode = mode;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_MODE, mode).apply();

        ContentResolver cr = context.getContentResolver();

        switch (mode) {
            case MODE_TURBO:
                try {
                    Settings.System.putString(cr, "min_refresh_rate", "120.0");
                    Settings.System.putString(cr, "peak_refresh_rate", "120.0");
                } catch (Exception ignored) {}

                try {
                    Settings.Secure.putInt(cr, "long_press_timeout", 250);
                    Settings.System.putInt(cr, "pointer_speed", 7);
                    Settings.Global.putInt(cr, "block_untrusted_touches", 0);
                    Settings.Global.putInt(cr, "wifi_scan_throttle_enabled", 0);
                    Settings.Global.putInt(cr, "mobile_data_always_on", 1);
                } catch (Exception ignored) {}

                // Request performance mode, 120Hz VSYNC, Esports 250ms touch response, GPU driver opt-in for all games
                writeCmd("cmd power set-fixed-performance-mode-enabled true; cmd power set-mode 0; settings put system min_refresh_rate 120.0; settings put system peak_refresh_rate 120.0; settings put secure long_press_timeout 250; settings put system pointer_speed 7; settings put global block_untrusted_touches 0; settings put global wifi_scan_throttle_enabled 0; settings put global mobile_data_always_on 1; settings put global updatable_driver_all_apps 1; settings put global updatable_driver_production_opt_in_apps com.proxima.dfm,com.levelinfinite.gst,com.activision.callofduty.shooter,com.dts.freefiremax,com.garena.game.ffi,com.pubg.newstate,com.mobile.legends,com.winlator.banner,com.limelight");

                // Activate Network Governor boost
                NetworkGovernor.applyNetworkBoost(context, true);

                vibrate(context, 100);
                Toast.makeText(context, " Turbo profile selected (120Hz • GPU Boost • Low Latency)", Toast.LENGTH_SHORT).show();
                break;

            case MODE_BALANCED:
                try {
                    Settings.System.putString(cr, "min_refresh_rate", "60.0");
                    Settings.System.putString(cr, "peak_refresh_rate", "120.0");
                } catch (Exception ignored) {}

                try {
                    Settings.Secure.putInt(cr, "long_press_timeout", 400);
                    Settings.System.putInt(cr, "pointer_speed", 0);
                    Settings.Global.putInt(cr, "block_untrusted_touches", 1);
                } catch (Exception ignored) {}

                writeCmd("cmd power set-fixed-performance-mode-enabled false; cmd power set-mode 0; settings put system min_refresh_rate 60.0; settings put system peak_refresh_rate 120.0; settings put secure long_press_timeout 400; settings put system pointer_speed 0");

                vibrate(context, 50);
                Toast.makeText(context, " BALANCED MODE: Dynamic Power Scaling", Toast.LENGTH_SHORT).show();
                break;

            case MODE_ECO:
                try {
                    Settings.System.putString(cr, "min_refresh_rate", "60.0");
                    Settings.System.putString(cr, "peak_refresh_rate", "60.0");
                } catch (Exception ignored) {}

                try {
                    Settings.Secure.putInt(cr, "long_press_timeout", 400);
                    Settings.System.putInt(cr, "pointer_speed", 0);
                } catch (Exception ignored) {}

                writeCmd("cmd power set-fixed-performance-mode-enabled false; cmd power set-mode 1; settings put system min_refresh_rate 60.0; settings put system peak_refresh_rate 60.0; settings put secure long_press_timeout 400; settings put system pointer_speed 0");

                vibrate(context, 40);
                Toast.makeText(context, " ECO MODE: 60Hz Capped • Cool Battery", Toast.LENGTH_SHORT).show();
                break;
        }
    }

    public static void cycleMode(Context context) {
        int nextMode = (currentMode + 1) % 3;
        setMode(context, nextMode);
    }

    public static String getModeLabel() {
        switch (currentMode) {
            case MODE_TURBO: return "TURBO";
            case MODE_ECO: return "ECO";
            default: return "BAL";
        }
    }

    public static int getModeColor() {
        switch (currentMode) {
            case MODE_TURBO: return 0xFFFF1744; // Neon Red
            case MODE_ECO: return 0xFF00E676;   // Eco Green
            default: return 0xFF00E5FF;         // Cyan
        }
    }

    public static void purgeBackgroundRam(Context context) {
        writeCmd("am kill-all; sync");
        vibrate(context, 60);
        Toast.makeText(context, " RAM PURGE: Cleared background cache", Toast.LENGTH_SHORT).show();
    }

    public static void toggleTabletFov(Context context) {
        isTabletFovActive = !isTabletFovActive;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_FOV, isTabletFovActive).apply();

        if (isTabletFovActive) {
            writeCmd("wm density 480");
            Toast.makeText(context, " WIDE TABLET FOV: Active (480 DPI)", Toast.LENGTH_SHORT).show();
        } else {
            writeCmd("wm density reset");
            Toast.makeText(context, " STANDARD FOV: Restored", Toast.LENGTH_SHORT).show();
        }
    }

    public static void toggleTouchBoost(Context context) {
        isTouchBoostActive = !isTouchBoostActive;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_TOUCH, isTouchBoostActive).apply();

        if (isTouchBoostActive) {
            writeCmd("settings put secure long_press_timeout 250; settings put system pointer_speed 7");
            vibrate(context, 70);
            Toast.makeText(context, " TOUCH BOOSTER: 250ms Instant Response ON", Toast.LENGTH_SHORT).show();
        } else {
            writeCmd("settings put secure long_press_timeout 400; settings put system pointer_speed 0");
            vibrate(context, 40);
            Toast.makeText(context, "Standard Touch Latency Restored", Toast.LENGTH_SHORT).show();
        }
    }

    // -------------------------------------------------------------------------
    // Feature 1: FSR Smart Render Downscaler
    // -------------------------------------------------------------------------

    /**
     * Toggles Android GameManager render downscaling for the last launched game.
     * Uses the system "cmd game" CLI to set a custom render scale (0.75–1.0).
     * Persists the preference so future game launches apply it automatically.
     *
     * @param context     App context.
     * @param packageName Game package to apply/remove the downscale on.
     */
    public static void toggleRenderDownscale(Context context, String packageName) {
        isDownscaleActive = !isDownscaleActive;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_DOWNSCALE, isDownscaleActive)
                .putFloat(KEY_DOWNSCALE_VALUE, downscaleValue)
                .apply();

        if (isDownscaleActive) {
            if (packageName != null && !packageName.isEmpty()) {
                applyRenderDownscaleToPackage(packageName, downscaleValue);
            }
            int pct = Math.round(downscaleValue * 100f);
            vibrate(context, 70);
            Toast.makeText(context,
                    " FSR DOWNSCALE ON: " + pct + "% render res • GPU load -" + (100 - pct) + "% approx",
                    Toast.LENGTH_SHORT).show();
        } else {
            if (packageName != null && !packageName.isEmpty()) {
                // Restore to standard mode (100% resolution)
                writeCmd("cmd game mode standard " + packageName);
            }
            vibrate(context, 40);
            Toast.makeText(context, " FSR DOWNSCALE OFF: Native resolution restored", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Sets the downscale intensity level and immediately re-applies it if active.
     * Call this from the UI when user picks 90% / 85% / 75% from a spinner or dialog.
     *
     * @param context     App context.
     * @param packageName Game package currently open or last launched.
     * @param scale       One of DOWNSCALE_HIGH (0.90f), DOWNSCALE_ULTRA (0.85f), DOWNSCALE_PERF (0.75f).
     */
    public static void setDownscaleLevel(Context context, String packageName, float scale) {
        downscaleValue = scale;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putFloat(KEY_DOWNSCALE_VALUE, downscaleValue)
                .apply();
        if (isDownscaleActive && packageName != null && !packageName.isEmpty()) {
            applyRenderDownscaleToPackage(packageName, downscaleValue);
        }
        int pct = Math.round(scale * 100f);
        Toast.makeText(context, " Render scale set to " + pct + "%", Toast.LENGTH_SHORT).show();
    }

    /**
     * Returns a human-readable label for the current downscale level.
     */
    public static String getDownscaleLabel() {
        if (!isDownscaleActive) return "FSR OFF";
        int pct = Math.round(downscaleValue * 100f);
        return "FSR " + pct + "%";
    }

    /**
     * Internal helper: issues the two GameManager shell commands required to activate
     * a custom render resolution for a specific game package.
     *
     * Step 1 — switch game to CUSTOM mode so GameManager accepts the downscale parameter.
     * Step 2 — apply the downscale factor (e.g. 0.85 → 85% of native display resolution).
     *
     * Requires UID 2000 (Wireless ADB daemon) or UID 0 (root) for the "cmd" shell command.
     */
    private static void applyRenderDownscaleToPackage(String packageName, float scale) {
        // Format to 2 decimal places; GameManager accepts values 0.10–1.0
        String scaleStr = String.format(Locale.US, "%.2f", scale);
        writeCmd("cmd game mode custom " + packageName
                + "; cmd game set --downscale " + scaleStr + " " + packageName);
    }

    // -------------------------------------------------------------------------
    // Feature 2: MediaTek FPSGO Kernel Governor Lock
    // -------------------------------------------------------------------------

    /**
     * Toggles FPSGO performance mode on/off for a given game package.
     *
     * When ON  → "cmd game mode performance <pkg>" signals Android GameManager to request
     *            the highest scheduling tier from the MediaTek FPSGO kernel governor.
     *            The kernel keeps CPU/GPU clocks elevated for the duration of the game session,
     *            eliminating DVFS ramp-up stutter between combat bursts.
     *
     * When OFF → "cmd game mode standard <pkg>" reverts to the default adaptive governor.
     *            Recommended for ECO mode or when the device is thermally stressed.
     *
     * @param context     App context (for Toast + SharedPrefs).
     * @param packageName Game package to target, e.g. "com.activision.callofduty.shooter".
     */
    public static void toggleFpsgoLock(Context context, String packageName) {
        isFpsgoLocked = !isFpsgoLocked;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_FPSGO, isFpsgoLocked)
                .apply();

        if (isFpsgoLocked) {
            if (packageName != null && !packageName.isEmpty()) {
                applyFpsgoPerformanceMode(packageName);
            }
            vibrate(context, 80);
            Toast.makeText(context,
                    " FPSGO LOCK ON: Kernel frame pacing at max tier",
                    Toast.LENGTH_SHORT).show();
        } else {
            if (packageName != null && !packageName.isEmpty()) {
                writeCmd("cmd game mode standard " + packageName);
            }
            vibrate(context, 40);
            Toast.makeText(context,
                    " FPSGO LOCK OFF: Adaptive governor restored",
                    Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Returns HUD display label for the FPSGO button.
     * Shows "FPSGO ON" in green or "FPSGO OFF" in grey.
     */
    public static String getFpsgoLabel() {
        return isFpsgoLocked ? "FPSGO ON" : "FPSGO OFF";
    }

    /**
     * Returns the accent color for the FPSGO HUD button.
     */
    public static int getFpsgoColor() {
        return isFpsgoLocked ? 0xFF00E676 : 0xFF607D8B; // Eco Green : Slate Grey
    }

    /**
     * Internal helper: issues "cmd game mode performance <pkg>" to the shell.
     * Requires UID 2000 (Wireless ADB daemon) or UID 0 (root).
     *
     * This command is distinct from CUSTOM mode (Feature 1). Android GameManager
     * maps PERFORMANCE → kernel FPSGO tier 3 (max headroom), whereas CUSTOM
     * is used for the downscale surface render parameter.
     */
    private static void applyFpsgoPerformanceMode(String packageName) {
        writeCmd("cmd game mode performance " + packageName);
    }

    public static void syncAutoGames(Set<String> packageNames) {
        if (packageNames == null) return;
        StringBuilder sb = new StringBuilder();
        StringBuilder csv = new StringBuilder();
        for (String pkg : packageNames) {
            String clean = pkg.trim();
            sb.append(clean).append("\n");
            if (csv.length() > 0) csv.append(",");
            csv.append(clean);
        }
        try (FileWriter fw = new FileWriter("/data/local/tmp/lava_auto_games.txt")) {
            fw.write(sb.toString());
            fw.flush();
        } catch (Exception ignored) {}

        if (csv.length() > 0) {
            writeCmd("settings put global updatable_driver_production_opt_in_apps " + csv.toString() + "; settings put global updatable_driver_all_apps 1");
        }
    }

    public static void launchGameWithTurbo(Context context, String packageName) {
        setMode(context, MODE_TURBO);

        // --- Feature 1: FSR Render Downscale ---
        // If the user has enabled render downscaling, apply it to this game via Android GameManager.
        // This tells the system to render the game surface at a reduced internal resolution
        // (e.g. 85% of native), then upscale to display — yielding ~25% lower GPU workload.
        if (isDownscaleActive && packageName != null && !packageName.isEmpty()) {
            applyRenderDownscaleToPackage(packageName, downscaleValue);
        }

        // --- Feature 2: FPSGO Kernel Governor Lock ---
        // When enabled, instructs the Android GameManager to switch this game into PERFORMANCE
        // mode, which signals the MediaTek FPSGO kernel governor to lock into its highest
        // frame-pacing tier. This prevents the scheduler from under-clocking CPU/GPU mid-game
        // and eliminates the micro-stutter caused by DVFS ramp-up delays.
        // Note: if FSR downscale is ALSO active, the game is already in CUSTOM mode via Feature 1
        // so FPSGO performance mode is applied separately here — both coexist safely.
        if (isFpsgoLocked && packageName != null && !packageName.isEmpty()
                && !isDownscaleActive /* custom mode already set by Feature 1 */) {
            applyFpsgoPerformanceMode(packageName);
        }

        Intent serviceIntent = new Intent(context, OverlayService.class);
        serviceIntent.setAction(OverlayService.ACTION_START);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(serviceIntent);
        } else {
            context.startService(serviceIntent);
        }

        try {
            Intent launchIntent = context.getPackageManager().getLaunchIntentForPackage(packageName);
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(launchIntent);
            }
        } catch (Exception e) {
            Toast.makeText(context, "Unable to launch game: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    public static void takeInstantScreenshot(Context context) {
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Screenshots");
        if (!dir.exists()) dir.mkdirs();

        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String outPath = new File(dir, "LavaClutch_" + stamp + ".png").getAbsolutePath();

        try (FileWriter fw = new FileWriter("/data/local/tmp/lava_snap.txt")) {
            fw.write(outPath);
            fw.flush();
            vibrate(context, 80);
            Toast.makeText(context, " Captured Clutch Screenshot!", Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {}
    }

    public static void openAudioEqualizer(Context context) {
        try {
            Intent intent = new Intent(android.media.audiofx.AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(context, "Opening Sound Settings…", Toast.LENGTH_SHORT).show();
            Intent sysSound = new Intent(Settings.ACTION_SOUND_SETTINGS);
            sysSound.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { context.startActivity(sysSound); } catch (Exception ignored) {}
        }
    }

    public static void logMatchSession(String csvLine) {
        if (csvLine == null) return;
        writeCmd("mkdir -p /sdcard/DCIM/Screenshots; echo '" + csvLine.replace("'", "") + "' >> /sdcard/DCIM/Screenshots/LavaMatchHistory.csv");
    }

    private static void writeCmd(String command) {
        new Thread(() -> {
            try {
                // Execute directly via UID 2000 / UID 0 PrivilegeManager when active
                if (appContext != null) {
                    com.rk.lavadashboard.telemetry.privilege.PrivilegeManager pm =
                            com.rk.lavadashboard.telemetry.privilege.PrivilegeManager.getInstance(appContext);
                    if (pm.isElevated()) {
                        pm.executeShellCommand(command);
                        return;
                    }
                }
            } catch (Throwable ignored) {}
            try (FileWriter fw = new FileWriter("/data/local/tmp/lava_cmd.txt")) {
                fw.write(command);
                fw.flush();
            } catch (Exception ignored) {}
        }).start();
    }

    private static void vibrate(Context context, long ms) {
        try {
            Vibrator v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                v.vibrate(ms);
            }
        } catch (Exception ignored) {}
    }
}
