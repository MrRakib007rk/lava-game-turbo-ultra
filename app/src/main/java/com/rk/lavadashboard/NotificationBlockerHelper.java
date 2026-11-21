package com.rk.lavadashboard;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class NotificationBlockerHelper {
    public static final String PREFS = "lava_notif_prefs";
    public static final String KEY_ENABLED = "notif_shield_enabled";
    public static final String KEY_ONLY_GAMING = "notif_shield_only_gaming";
    public static final String KEY_BLOCK_ALL = "notif_shield_block_all";
    public static final String KEY_BLOCKED_PACKAGES = "notif_shield_blocked_packages";
    public static final String KEY_TOTAL_BLOCKED = "notif_shield_total_blocked";
    public static final String KEY_HISTORY = "notif_shield_history_json";
    public static final String KEY_SHOW_HUD_TOAST = "notif_shield_hud_toast";

    public static final String ACTION_NOTIFICATION_BLOCKED = "com.rk.lavadashboard.ACTION_NOTIFICATION_BLOCKED";
    public static final String ACTION_BLOCKER_SETTINGS_CHANGED = "com.rk.lavadashboard.ACTION_BLOCKER_SETTINGS_CHANGED";

    // Known popular messaging, social and distracting apps
    public static final List<String> POPULAR_DISTRACTING_APPS = Arrays.asList(
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "com.discord",
            "com.instagram.android",
            "com.facebook.katana",
            "com.facebook.orca",
            "com.snapchat.android",
            "com.twitter.android",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.reddit.frontpage",
            "com.google.android.talk",
            "com.google.android.apps.messaging",
            "com.google.android.youtube",
            "com.netflix.mediaclient",
            "com.amazon.mShop.android.shopping"
    );

    public static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isNotificationAccessGranted(Context context) {
        if (context == null) return false;
        String pkgName = context.getPackageName();
        String flat = Settings.Secure.getString(context.getContentResolver(), "enabled_notification_listeners");
        if (!TextUtils.isEmpty(flat)) {
            String[] names = flat.split(":");
            for (String name : names) {
                ComponentName cn = ComponentName.unflattenFromString(name);
                if (cn != null && TextUtils.equals(pkgName, cn.getPackageName())) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void openNotificationAccessSettings(Context context) {
        if (context == null) return;
        try {
            Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception e) {
            try {
                Intent fallback = new Intent(Settings.ACTION_SETTINGS);
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(fallback);
            } catch (Exception ignored) {}
        }
    }

    public static void initDefaultsIfNeeded(Context context) {
        SharedPreferences prefs = getPrefs(context);
        if (!prefs.contains(KEY_BLOCKED_PACKAGES)) {
            Set<String> defaults = new HashSet<>();
            PackageManager pm = context.getPackageManager();
            for (String pkg : POPULAR_DISTRACTING_APPS) {
                try {
                    pm.getPackageInfo(pkg, 0);
                    defaults.add(pkg);
                } catch (Exception ignored) {}
            }
            prefs.edit()
                    .putBoolean(KEY_ENABLED, true)
                    .putBoolean(KEY_ONLY_GAMING, true)
                    .putBoolean(KEY_BLOCK_ALL, false)
                    .putBoolean(KEY_SHOW_HUD_TOAST, true)
                    .putStringSet(KEY_BLOCKED_PACKAGES, defaults)
                    .apply();
        }
    }

    public static boolean isBlockerEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_ENABLED, true);
    }

    public static void setBlockerEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
        broadcastSettingsChange(context);
    }

    public static boolean toggleBlocker(Context context) {
        boolean newState = !isBlockerEnabled(context);
        setBlockerEnabled(context, newState);
        return newState;
    }

    public static boolean isOnlyWhenGaming(Context context) {
        return getPrefs(context).getBoolean(KEY_ONLY_GAMING, true);
    }

    public static void setOnlyWhenGaming(Context context, boolean onlyGaming) {
        getPrefs(context).edit().putBoolean(KEY_ONLY_GAMING, onlyGaming).apply();
        broadcastSettingsChange(context);
    }

    public static boolean isBlockAllApps(Context context) {
        return getPrefs(context).getBoolean(KEY_BLOCK_ALL, false);
    }

    public static void setBlockAllApps(Context context, boolean blockAll) {
        getPrefs(context).edit().putBoolean(KEY_BLOCK_ALL, blockAll).apply();
        broadcastSettingsChange(context);
    }

    public static boolean isShowHudToast(Context context) {
        return getPrefs(context).getBoolean(KEY_SHOW_HUD_TOAST, true);
    }

    public static void setShowHudToast(Context context, boolean showToast) {
        getPrefs(context).edit().putBoolean(KEY_SHOW_HUD_TOAST, showToast).apply();
    }

    public static Set<String> getBlockedPackages(Context context) {
        return new HashSet<>(getPrefs(context).getStringSet(KEY_BLOCKED_PACKAGES, new HashSet<>()));
    }

    public static void setBlockedPackages(Context context, Set<String> packages) {
        getPrefs(context).edit().putStringSet(KEY_BLOCKED_PACKAGES, packages).apply();
        broadcastSettingsChange(context);
    }

    public static boolean isAppBlocked(Context context, String packageName) {
        if (packageName == null || context == null) return false;
        // Never block our own app package
        if (packageName.equals(context.getPackageName())) return false;

        if (!isBlockerEnabled(context)) return false;

        // If only when gaming is enabled, verify if gaming session / overlay is active
        if (isOnlyWhenGaming(context)) {
            if (!OverlayService.isRunning) {
                return false;
            }
        }

        // If Block All mode is enabled, block all non-system critical apps
        if (isBlockAllApps(context)) {
            // Keep phone calls/telecom unblocked for emergency unless explicitly selected
            if (packageName.contains("telecom") || packageName.contains("incallui") || packageName.equals("android")) {
                Set<String> explicit = getBlockedPackages(context);
                return explicit.contains(packageName);
            }
            return true;
        }

        Set<String> blocked = getBlockedPackages(context);
        return blocked.contains(packageName);
    }

    public static synchronized void recordBlockedNotification(Context context, BlockedNotificationItem item) {
        if (context == null || item == null) return;
        SharedPreferences prefs = getPrefs(context);

        // Increment total count
        int total = prefs.getInt(KEY_TOTAL_BLOCKED, 0) + 1;

        // Save to recent history JSON (max 100 items)
        List<BlockedNotificationItem> history = getBlockedHistory(context);
        history.add(0, item);
        while (history.size() > 100) {
            history.remove(history.size() - 1);
        }

        JSONArray array = new JSONArray();
        for (BlockedNotificationItem it : history) {
            array.put(it.toJson());
        }

        prefs.edit()
                .putInt(KEY_TOTAL_BLOCKED, total)
                .putString(KEY_HISTORY, array.toString())
                .apply();

        // Broadcast event
        Intent intent = new Intent(ACTION_NOTIFICATION_BLOCKED);
        intent.setPackage(context.getPackageName());
        intent.putExtra("appName", item.appName);
        intent.putExtra("pkg", item.packageName);
        intent.putExtra("title", item.title);
        intent.putExtra("text", item.text);
        intent.putExtra("total", total);
        context.sendBroadcast(intent);
    }

    public static List<BlockedNotificationItem> getBlockedHistory(Context context) {
        List<BlockedNotificationItem> list = new ArrayList<>();
        if (context == null) return list;
        String raw = getPrefs(context).getString(KEY_HISTORY, "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                BlockedNotificationItem item = BlockedNotificationItem.fromJson(obj);
                if (item != null) {
                    list.add(item);
                }
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static void clearBlockedHistory(Context context) {
        if (context == null) return;
        getPrefs(context).edit().putString(KEY_HISTORY, "[]").apply();
    }

    public static int getTotalBlockedCount(Context context) {
        if (context == null) return 0;
        return getPrefs(context).getInt(KEY_TOTAL_BLOCKED, 0);
    }

    private static void broadcastSettingsChange(Context context) {
        if (context == null) return;
        Intent intent = new Intent(ACTION_BLOCKER_SETTINGS_CHANGED);
        intent.setPackage(context.getPackageName());
        context.sendBroadcast(intent);
    }
}
