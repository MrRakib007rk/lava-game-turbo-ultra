package com.rk.lavadashboard.ui;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Centralized SharedPreferences store for feature toggles, Game Space customization,
 * privilege/root gating, and update endpoint settings. Shared across Java and Kotlin/Compose.
 */
public final class AppConfigStore {

    public static final String PREFS = "lava_app_config";

    // Core Feature Toggles (Tier 1 - Standard Android APIs)
    public static final String KEY_FLOATING_HUD = "feat_floating_hud";
    public static final String KEY_DND_SHIELD = "feat_dnd_shield";
    public static final String KEY_MUTE_CALLS = "feat_mute_calls";
    public static final String KEY_FOOTSTEPS_EQ = "feat_footsteps_eq";
    public static final String KEY_CROSSHAIR = "feat_crosshair";
    public static final String KEY_LAUNCH_ANIM = "feat_launch_anim";
    public static final String KEY_AUTO_BRIGHTNESS_LOCK = "feat_auto_brightness_lock";
    public static final String KEY_AUTO_RESTORE_EXIT = "feat_auto_restore_exit";
    public static final String KEY_MINI_STATS_STRIP = "feat_mini_stats_strip";
    public static final String KEY_MINI_STATS_GHOST_TOUCH = "feat_mini_stats_ghost_touch";
    public static final String KEY_MINI_STATS_X = "mini_stats_x";
    public static final String KEY_MINI_STATS_Y = "mini_stats_y";

    // Tier 2 Shizuku / ADB Features (Verified on Lava Play Ultra 5G Android 16)
    public static final String KEY_BG_NET_SHIELD = "feat_bg_net_shield";
    public static final String KEY_RENDER_SCALE = "feat_render_scale";
    public static final String KEY_RENDER_SCALE_PCT = "feat_render_scale_pct";
    public static final String KEY_FPS_CAP = "feat_fps_cap";
    public static final String KEY_FPS_CAP_VALUE = "feat_fps_cap_value";

    // Game Space Customization
    public static final String KEY_DEFAULT_SPACE_MODE = "space_default_mode"; // 0 = Reactor, 1 = 3D Carousel
    public static final String KEY_OVERLAY_STYLE = "space_overlay_style"; // 0 = Tactical Blade, 1 = Dual-Wing Cockpit
    public static final String KEY_REACTOR_CARD_COUNT = "space_reactor_cards"; // 2 or 3
    public static final String KEY_HAPTICS_ENABLED = "space_haptics_enabled";
    public static final String KEY_BG_GRID_ENABLED = "space_bg_grid_enabled";

    // Tier 3 Root Master Gate
    public static final String KEY_ROOT_FEATURES_ENABLED = "priv_root_features_enabled";

    // Configurable Update Endpoint (GitHub Releases JSON or custom endpoint)
    public static final String KEY_UPDATE_URL = "app_update_endpoint_url";
    public static final String KEY_LAST_UPDATE_CHECK_MS = "app_last_update_check_ms";
    public static final String KEY_SKIPPED_UPDATE_VERSION = "app_skipped_update_version";

    // First-Launch Setup Checklist
    public static final String KEY_SETUP_COMPLETED = "onboarding_setup_completed";

    // 30-Day Soft-Lock Trial & Pro ECDSA License
    public static final String KEY_TRIAL_FIRST_SEEN_MS = "ent_trial_first_seen_ms";
    public static final String KEY_TRIAL_MAX_SEEN_MS = "ent_trial_max_seen_ms";
    public static final String KEY_TRIAL_LAST_SYNC_MS = "ent_trial_last_sync_ms";
    public static final String KEY_PRO_LICENSE_KEY = "ent_pro_license_key";
    public static final String KEY_PRO_LICENSE_ID = "ent_pro_license_id";

    // Debug-only Entitlement Switcher (0 = Real, 1 = Force Pro, 2 = Day 28, 3 = Expired)
    public static final String KEY_DEV_ENTITLEMENT_OVERRIDE = "dev_entitlement_override";

    // Opt-In Anonymous Hardware & Compatibility Diagnostics (Strictly Opt-In, Default OFF)
    public static final String KEY_DIAGNOSTICS_CONSENT_ASKED = "diag_consent_asked";
    public static final String KEY_DIAGNOSTICS_OPT_IN = "diag_opt_in";
    public static final String KEY_DIAGNOSTICS_LAST_SENT_MS = "diag_last_sent_ms";
    public static final String KEY_DIAGNOSTICS_LAST_VERSION = "diag_last_version";

    private AppConfigStore() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean getBoolean(Context context, String key, boolean defaultValue) {
        if (context == null) return defaultValue;
        try {
            return prefs(context).getBoolean(key, defaultValue);
        } catch (ClassCastException e) {
            prefs(context).edit().remove(key).apply();
            return defaultValue;
        }
    }

    public static void setBoolean(Context context, String key, boolean value) {
        if (context == null) return;
        prefs(context).edit().putBoolean(key, value).apply();
    }

    public static int getInt(Context context, String key, int defaultValue) {
        if (context == null) return defaultValue;
        try {
            return prefs(context).getInt(key, defaultValue);
        } catch (ClassCastException e) {
            prefs(context).edit().remove(key).apply();
            return defaultValue;
        }
    }

    public static void setInt(Context context, String key, int value) {
        if (context == null) return;
        prefs(context).edit().putInt(key, value).apply();
    }

    public static long getLong(Context context, String key, long defaultValue) {
        if (context == null) return defaultValue;
        try {
            return prefs(context).getLong(key, defaultValue);
        } catch (ClassCastException e) {
            prefs(context).edit().remove(key).apply();
            return defaultValue;
        }
    }

    public static void setLong(Context context, String key, long value) {
        if (context == null) return;
        prefs(context).edit().putLong(key, value).apply();
    }

    public static String getString(Context context, String key, String defaultValue) {
        if (context == null) return defaultValue;
        String val = prefs(context).getString(key, defaultValue);
        return val != null ? val : defaultValue;
    }

    public static void setString(Context context, String key, String value) {
        if (context == null) return;
        prefs(context).edit().putString(key, value != null ? value : "").apply();
    }

    public static boolean isRootFeaturesEnabled(Context context) {
        return getBoolean(context, KEY_ROOT_FEATURES_ENABLED, false);
    }

    public static boolean isHapticsEnabled(Context context) {
        return getBoolean(context, KEY_HAPTICS_ENABLED, true);
    }

    public static int getReactorVisibleCardCount(Context context) {
        int val = getInt(context, KEY_REACTOR_CARD_COUNT, 2);
        return (val == 3) ? 3 : 2;
    }

    public static int getDefaultSpaceMode(Context context) {
        int val = getInt(context, KEY_DEFAULT_SPACE_MODE, 0);
        return (val == 1) ? 1 : 0;
    }
}
