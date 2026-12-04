package com.rk.lavadashboard.service;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import com.rk.lavadashboard.BuildConfig;
import com.rk.lavadashboard.PerformanceGovernor;
import com.rk.lavadashboard.display.GamingDpiManager;
import com.rk.lavadashboard.display.GamingDpiManager.DensityState;
import com.rk.lavadashboard.gameprofile.GameProfileCatalog;
import com.rk.lavadashboard.privilege.StateSnapshotEngine;
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;
import com.rk.lavadashboard.ui.AppConfigStore;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Ends game sessions and restores session-owned display settings.
 */
public class GameExitStateRestorer {
    private static final String TAG = "GameExitStateRestorer";
    private static volatile GameExitStateRestorer sInstance;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Pre-game snapshots
    private boolean isGameSessionActive = false;
    private String activeGamePackage = null;
    private Integer originalBrightnessMode;
    private Integer appliedBrightnessMode;
    private boolean originalAntiDimPreference;
    private int originalGovernorMode;
    private Integer appliedGovernorMode;
    private final java.util.Map<String, RefreshRateChange> refreshRateChanges = new java.util.LinkedHashMap<>();
    private record RefreshRateChange(String original, String applied) {}
    private DensityState originalDensity;
    private DensityState appliedDensity;
    private boolean audioAutoActivated = false;
    private boolean netPolicyModified = false;
    private boolean dndModified = false;
    private boolean gameModeModified = false;
    private Context sessionContext;

    // Debounce & False-Positive Guard
    private int consecutiveNonGameTicks = 0;
    private static final int REQUIRED_NON_GAME_TICKS = 2; // 2 ticks * 2s = ~4 seconds

    // Whitelist: transient UI packages that should never trigger an exit tick
    private static final Set<String> TRANSIENT_WHITELIST = new HashSet<>(Arrays.asList(
            "com.android.systemui",
            "com.rk.lavadashboard",
            BuildConfig.APPLICATION_ID,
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
        sessionContext = context.getApplicationContext();
        isGameSessionActive = true;
        consecutiveNonGameTicks = 0;
        originalGovernorMode = PerformanceGovernor.currentMode;
        appliedGovernorMode = null;
        refreshRateChanges.clear();
        originalBrightnessMode = null;
        appliedBrightnessMode = null;
        originalDensity = null;
        appliedDensity = null;
        netPolicyModified = false;
        dndModified = false;
        gameModeModified = false;
    }

    public synchronized void recordDensityChange(DensityState before, DensityState after) {
        recordDensityChange(sessionContext, before, after);
    }

    public synchronized void recordDensityChange(Context context, DensityState before, DensityState after) {
        if (!isGameSessionActive || before.equals(after)) return;
        if (originalDensity == null || !before.equals(appliedDensity)) originalDensity = before;
        appliedDensity = after;
        Context ctx = context != null ? context : sessionContext;
        if (ctx != null) {
            StateSnapshotEngine.captureBeforeBoost(
                    ctx,
                    activeGamePackage != null ? activeGamePackage : "",
                    true,
                    false,
                    false,
                    false,
                    false
            );
        }
    }

    public synchronized void recordNetPolicyChange(Context context, String pkg, boolean restricted) {
        Context ctx = context != null ? context.getApplicationContext() : sessionContext;
        if (ctx != null) sessionContext = ctx;
        if (restricted) {
            netPolicyModified = true;
            if (ctx != null) {
                String resolvedPkg = (pkg != null && !pkg.isEmpty()) ? pkg
                        : (activeGamePackage != null ? activeGamePackage : "");
                StateSnapshotEngine.captureBeforeBoost(ctx, resolvedPkg, false, false, false, true, false);
            }
        } else {
            netPolicyModified = false;
        }
    }

    public synchronized void recordDndChange(Context context, String pkg, boolean enabled) {
        Context ctx = context != null ? context.getApplicationContext() : sessionContext;
        if (ctx != null) sessionContext = ctx;
        if (enabled) {
            dndModified = true;
            if (ctx != null) {
                String resolvedPkg = (pkg != null && !pkg.isEmpty()) ? pkg
                        : (activeGamePackage != null ? activeGamePackage : "");
                StateSnapshotEngine.captureBeforeBoost(ctx, resolvedPkg, false, false, true, false, false);
            }
        } else {
            dndModified = false;
        }
    }

    public synchronized void recordGameModeChange(Context context, String pkg) {
        Context ctx = context != null ? context.getApplicationContext() : sessionContext;
        if (ctx != null) sessionContext = ctx;
        gameModeModified = true;
        if (ctx != null) {
            String resolvedPkg = (pkg != null && !pkg.isEmpty()) ? pkg
                    : (activeGamePackage != null ? activeGamePackage : "");
            StateSnapshotEngine.captureBeforeBoost(ctx, resolvedPkg, false, false, false, false, true);
        }
    }

    public synchronized boolean applyAntiDim(Context context, boolean enabled) {
        if (!Settings.System.canWrite(context)) return false;
        try {
            int before = Settings.System.getInt(context.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE);
            int target = enabled ? Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                    : originalBrightnessMode != null ? originalBrightnessMode
                    : Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC;
            if (enabled && before != target) {
                StateSnapshotEngine.captureBeforeBoost(
                        context,
                        activeGamePackage != null ? activeGamePackage : "",
                        false,
                        true,
                        false,
                        false,
                        false
                );
            }
            if (before != target && !Settings.System.putInt(context.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS_MODE, target)) return false;
            if (isGameSessionActive && before != target) {
                if (originalBrightnessMode == null || !Integer.valueOf(before).equals(appliedBrightnessMode)) {
                    originalBrightnessMode = before;
                    originalAntiDimPreference = AppConfigStore.getBoolean(context,
                            AppConfigStore.KEY_AUTO_BRIGHTNESS_LOCK, true);
                }
                appliedBrightnessMode = target;
            }
            AppConfigStore.setBoolean(context, AppConfigStore.KEY_AUTO_BRIGHTNESS_LOCK, enabled);
            return true;
        } catch (Settings.SettingNotFoundException | SecurityException e) {
            Log.w(TAG, "Could not change brightness mode", e);
            return false;
        }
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
            consecutiveNonGameTicks = 0;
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
        if (!isGameSessionActive) {
            return;
        }

        isGameSessionActive = false;
        consecutiveNonGameTicks = 0;

        if (context == null) return;

        // Hotspot / Tethering Safeguard: never leave restrict-background active on exit
        if (netPolicyModified) {
            PrivilegeManager pm = PrivilegeManager.getInstance(context);
            if (pm.isElevated()) {
                pm.executeShellCommand("cmd netpolicy set restrict-background false");
            }
            AppConfigStore.setBoolean(context, AppConfigStore.KEY_BG_NET_SHIELD, false);
            netPolicyModified = false;
        }

        // Master switch check
        boolean autoRestoreEnabled = AppConfigStore.getBoolean(context, AppConfigStore.KEY_AUTO_RESTORE_EXIT, true);
        if (!autoRestoreEnabled) {
            Log.d(TAG, "Auto-restore on exit is disabled by user preference (KEY_AUTO_RESTORE_EXIT=false).");
            StateSnapshotEngine.markCleanExit(context);
            return;
        }

        if (appliedGovernorMode != null && PerformanceGovernor.currentMode == appliedGovernorMode) {
            PerformanceGovernor.saveModePreference(context, originalGovernorMode);
        }
        if (gameModeModified && activeGamePackage != null && !activeGamePackage.isEmpty()) {
            PrivilegeManager pm = PrivilegeManager.getInstance(context);
            if (pm.isElevated()) {
                pm.executeShellCommand("cmd game mode standard " + activeGamePackage);
            }
            gameModeModified = false;
        }
        dndModified = false;
        boolean powerRestored = restoreRefreshRates(context);
        boolean displayRestored = restoreDisplaySettings(context);
        StateSnapshotEngine.markCleanExit(context);

        // Single concise Toast feedback on mainHandler
        mainHandler.post(() -> {
            try {
                Toast.makeText(context.getApplicationContext(), "Game session ended -- system defaults restored", Toast.LENGTH_SHORT).show();
            } catch (Throwable ignored) {}
        });
    }

    public synchronized boolean applySessionGovernorMode(Context context, int mode) {
        if (!isGameSessionActive) return false;
        if (appliedGovernorMode != null && PerformanceGovernor.currentMode != appliedGovernorMode) {
            originalGovernorMode = PerformanceGovernor.currentMode;
        }
        PerformanceGovernor.saveModePreference(context, mode);
        appliedGovernorMode = mode;
        recordGameModeChange(context, activeGamePackage);
        if (Settings.System.canWrite(context)) {
            applyRefreshRate(context, "min_refresh_rate", mode == PerformanceGovernor.MODE_TURBO ? "120.0" : "60.0");
            applyRefreshRate(context, "peak_refresh_rate", mode == PerformanceGovernor.MODE_ECO ? "60.0" : "120.0");
        }
        return true;
    }

    private void applyRefreshRate(Context context, String key, String target) {
        var resolver = context.getContentResolver();
        try {
            String before = Settings.System.getString(resolver, key);
            if (before == null || before.equals(target)) return;
            RefreshRateChange prior = refreshRateChanges.get(key);
            if (Settings.System.putString(resolver, key, target)
                    && target.equals(Settings.System.getString(resolver, key))) {
                String original = prior != null && before.equals(prior.applied()) ? prior.original() : before;
                refreshRateChanges.put(key, new RefreshRateChange(original, target));
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not apply " + key, e);
        }
    }

    private boolean restoreRefreshRates(Context context) {
        var resolver = context.getContentResolver();
        boolean restored = true;
        for (var entry : refreshRateChanges.entrySet()) {
            String key = entry.getKey();
            RefreshRateChange change = entry.getValue();
            try {
                if (change.applied().equals(Settings.System.getString(resolver, key))
                        && (!Settings.System.putString(resolver, key, change.original())
                        || !change.original().equals(Settings.System.getString(resolver, key)))) {
                    restored = false;
                }
            } catch (RuntimeException e) {
                Log.w(TAG, "Could not restore " + key, e);
                restored = false;
            }
        }
        return restored;
    }

    private boolean restoreDisplaySettings(Context context) {
        boolean restored = true;
        if (originalDensity != null) {
            DensityState current = GamingDpiManager.readDensityState(context);
            if (current == null || (current.equals(appliedDensity)
                    && !GamingDpiManager.restoreDensity(context, originalDensity))) {
                Log.w(TAG, "Could not restore the pre-game display density");
                restored = false;
            }
        }
        if (originalBrightnessMode != null) {
            try {
                int current = Settings.System.getInt(context.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE);
                if (Integer.valueOf(current).equals(appliedBrightnessMode)) {
                    if (current == originalBrightnessMode || (Settings.System.canWrite(context)
                            && Settings.System.putInt(context.getContentResolver(),
                            Settings.System.SCREEN_BRIGHTNESS_MODE, originalBrightnessMode))) {
                        AppConfigStore.setBoolean(context, AppConfigStore.KEY_AUTO_BRIGHTNESS_LOCK,
                                originalAntiDimPreference);
                    } else {
                        restored = false;
                    }
                }
            } catch (Settings.SettingNotFoundException | SecurityException e) {
                Log.w(TAG, "Could not restore the pre-game brightness mode", e);
                restored = false;
            }
        }
        return restored;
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
