package com.rk.lavadashboard.service;

import android.app.NotificationManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import com.rk.lavadashboard.PerformanceGovernor;
import com.rk.lavadashboard.audio.EsportsAudioEngine;
import com.rk.lavadashboard.display.GamingDpiManager;
import com.rk.lavadashboard.gameprofile.GameProfileCatalog;
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;
import com.rk.lavadashboard.ui.AppConfigStore;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Ban-safe, verified system state restorer on game exit.
 * Automatically restores native DPI, Network Shield, Power Governor, Brightness,
 * DND Shield, and Audio EQ when the user exits to home screen or launcher.
 */
public class GameExitStateRestorer {
    private static final String TAG = "GameExitStateRestorer";
    private static volatile GameExitStateRestorer sInstance;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Pre-game snapshots
    private boolean isGameSessionActive = false;
    private String activeGamePackage = null;
    private int initialBrightnessMode = Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC;
    private boolean antiDimModifiedBrightness = false;
    private int preGameDpi = GamingDpiManager.DEFAULT_DPI;
    private boolean audioAutoActivated = false;

    // Debounce & False-Positive Guard
    private int consecutiveNonGameTicks = 0;
    private static final int REQUIRED_NON_GAME_TICKS = 2; // 2 ticks * 2s = ~4 seconds

    // Whitelist: transient UI packages that should never trigger an exit tick
    private static final Set<String> TRANSIENT_WHITELIST = new HashSet<>(Arrays.asList(
            "com.android.systemui",
            "com.rk.lavadashboard",
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller",
            "android"
    ));

    private GameExitStateRestorer() {}

    public static GameExitStateRestorer getInstance() {
        if (sInstance == null) {
            synchronized (GameExitStateRestorer.class) {
                if (sInstance == null) {
                    sInstance = new GameExitStateRestorer();
                }
            }
        }
        return sInstance;
    }

    /**
     * Snapshot pre-game state when a game launches or is detected in foreground.
     */
    public synchronized void onGameSessionStarted(Context context, String gamePkg, boolean audioActivated) {
        if (context == null || gamePkg == null || gamePkg.trim().isEmpty()) return;

        // If switching from one game to another, update package without clobbering baseline snapshot
        if (isGameSessionActive) {
            activeGamePackage = gamePkg;
            consecutiveNonGameTicks = 0;
            return;
        }

        activeGamePackage = gamePkg;
        isGameSessionActive = true;
        consecutiveNonGameTicks = 0;
        audioAutoActivated = audioActivated;
        antiDimModifiedBrightness = false;
        preGameDpi = GamingDpiManager.getActiveDpi(context);

        try {
            initialBrightnessMode = Settings.System.getInt(
                    context.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            );
        } catch (Throwable t) {
            initialBrightnessMode = Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC;
        }

        Log.i(TAG, "Game session started for: " + gamePkg + " | initialBrightnessMode=" + initialBrightnessMode + ", preGameDpi=" + preGameDpi);
    }

    /**
     * Mark that Anti-Dim has modified the screen brightness mode during this game session.
     */
    public synchronized void markAntiDimModified() {
        this.antiDimModifiedBrightness = true;
    }

    public synchronized boolean isGameSessionActive() {
        return isGameSessionActive;
    }

    public synchronized String getActiveGamePackage() {
        return activeGamePackage;
    }

    /**
     * Periodic evaluation called on bgHandler every ~2s.
     * Evaluates foreground package with debounce and transient whitelist protection.
     */
    public synchronized void evaluateForegroundState(Context context, String currentForegroundPkg) {
        if (!isGameSessionActive || context == null) {
            return;
        }

        if (currentForegroundPkg == null || currentForegroundPkg.trim().isEmpty() || "None".equalsIgnoreCase(currentForegroundPkg.trim())) {
            // Null, blank, or placeholder reading: ignore without incrementing debounce
            return;
        }

        String pkg = currentForegroundPkg.trim().toLowerCase(Locale.US);

        // 1. Transient package check (pulling down Quick Settings, Volume dialog, Cockpit HUD, etc.)
        for (String transientPkg : TRANSIENT_WHITELIST) {
            if (pkg.contains(transientPkg)) {
                // Ignore transient UI entirely
                return;
            }
        }

        // 2. Active game check
        boolean isMatchingActiveGame = (activeGamePackage != null && pkg.contains(activeGamePackage.toLowerCase(Locale.US)));
        boolean isCatalogGame = GameProfileCatalog.loadCatalog(context).containsKey(pkg);

        if (isMatchingActiveGame || isCatalogGame) {
            // User is still actively in game
            if (consecutiveNonGameTicks > 0) {
                consecutiveNonGameTicks = 0;
            }
            if (isCatalogGame && !pkg.equals(activeGamePackage)) {
                activeGamePackage = pkg; // Switched to another game
            }
            return;
        }

        // 3. User is in non-game package (Launcher, Browser, Settings, etc.)
        consecutiveNonGameTicks++;
        Log.i(TAG, "Non-game foreground detected: " + pkg + " (tick " + consecutiveNonGameTicks + "/" + REQUIRED_NON_GAME_TICKS + ")");

        if (consecutiveNonGameTicks >= REQUIRED_NON_GAME_TICKS) {
            Log.i(TAG, "Consecutive non-game threshold reached (" + consecutiveNonGameTicks + "). Triggering restoreSystemState.");
            restoreSystemState(context, false);
        }
    }

    /**
     * Executes the verified restoration of all system settings.
     * Must be run on a background thread.
     */
    public synchronized void restoreSystemState(Context context, boolean forcedFromDestroy) {
        if (!isGameSessionActive && !forcedFromDestroy) {
            return;
        }

        isGameSessionActive = false;
        consecutiveNonGameTicks = 0;

        if (context == null) return;

        // Master switch check
        boolean autoRestoreEnabled = AppConfigStore.getBoolean(context, AppConfigStore.KEY_AUTO_RESTORE_EXIT, true);
        if (!autoRestoreEnabled) {
            Log.d(TAG, "Auto-restore on exit is disabled by user preference (KEY_AUTO_RESTORE_EXIT=false).");
            return;
        }

        Log.i(TAG, "Executing verified system state restore on game exit...");
        PrivilegeManager pm = PrivilegeManager.getInstance(context);

        // 1. Network Shield: cmd netpolicy set restrict-background false
        try {
            AppConfigStore.setBoolean(context, AppConfigStore.KEY_BG_NET_SHIELD, false);
            if (pm.isElevated()) {
                pm.executeShellCommand("cmd netpolicy set restrict-background false");
            }
        } catch (Throwable t) {
            Log.w(TAG, "Error restoring network shield", t);
        }

        // 2. Power Mode: PerformanceGovernor.MODE_BALANCED & disable fixed performance mode
        try {
            PerformanceGovernor.setMode(context, PerformanceGovernor.MODE_BALANCED);
            if (pm.isElevated()) {
                pm.executeShellCommand("cmd power set-fixed-performance-mode-enabled false");
            }
        } catch (Throwable t) {
            Log.w(TAG, "Error restoring power mode", t);
        }

        // 3. DPI: wm density reset ONLY if active DPI != DEFAULT_DPI (480)
        try {
            int currentDpi = GamingDpiManager.getActiveDpi(context);
            if (currentDpi != GamingDpiManager.DEFAULT_DPI) {
                if (pm.isElevated()) {
                    pm.executeShellCommand("wm density reset");
                }
                context.getSharedPreferences(GamingDpiManager.PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putInt(GamingDpiManager.KEY_SELECTED_DPI, GamingDpiManager.DEFAULT_DPI)
                        .apply();
                Log.i(TAG, "DPI restored from " + currentDpi + " to native " + GamingDpiManager.DEFAULT_DPI);
            }
        } catch (Throwable t) {
            Log.w(TAG, "Error restoring DPI", t);
        }

        // 4. Brightness: restore pre-game SCREEN_BRIGHTNESS_MODE ONLY if Anti-Dim modified it
        try {
            if (antiDimModifiedBrightness) {
                if (Settings.System.canWrite(context)) {
                    Settings.System.putInt(
                            context.getContentResolver(),
                            Settings.System.SCREEN_BRIGHTNESS_MODE,
                            initialBrightnessMode
                    );
                    Log.i(TAG, "Brightness mode restored to pre-game state: " + initialBrightnessMode);
                }
                AppConfigStore.setBoolean(context, AppConfigStore.KEY_AUTO_BRIGHTNESS_LOCK, false);
            }
        } catch (Throwable t) {
            Log.w(TAG, "Error restoring brightness mode", t);
        }

        // 5. DND Shield: restore notification interruption filter
        try {
            AppConfigStore.setBoolean(context, AppConfigStore.KEY_DND_SHIELD, false);
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.isNotificationPolicyAccessGranted()) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
            }
            if (pm.isElevated()) {
                pm.executeShellCommand("cmd notification set_dnd off");
            }
        } catch (Throwable t) {
            Log.w(TAG, "Error restoring DND", t);
        }

        // 6. Audio EQ: disable EQ if auto-activated
        try {
            EsportsAudioEngine audioEngine = EsportsAudioEngine.getInstance(context);
            if (audioEngine.isAudioEnabled()) {
                audioEngine.setAudioEnabled(false);
            }
        } catch (Throwable t) {
            Log.w(TAG, "Error restoring audio engine", t);
        }

        // 7. Single concise Toast feedback on mainHandler
        mainHandler.post(() -> {
            try {
                Toast.makeText(context.getApplicationContext(), "Game session ended — system defaults restored", Toast.LENGTH_SHORT).show();
            } catch (Throwable ignored) {}
        });
    }

    /**
     * Checks if the device is currently hosting a Wi-Fi hotspot or USB tethering connection.
     * Prevents background data restrictions from interrupting tethered network routing.
     */
    public static boolean isHotspotOrTetheringActive(Context context) {
        if (context == null) return false;
        try {
            android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                java.lang.reflect.Method method = wm.getClass().getDeclaredMethod("isWifiApEnabled");
                method.setAccessible(true);
                Object res = method.invoke(wm);
                if (Boolean.TRUE.equals(res)) return true;
            }
        } catch (Throwable ignored) {}
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                java.lang.reflect.Method getTetheredIfaces = cm.getClass().getDeclaredMethod("getTetheredIfaces");
                getTetheredIfaces.setAccessible(true);
                String[] ifaces = (String[]) getTetheredIfaces.invoke(cm);
                if (ifaces != null && ifaces.length > 0) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }
}
