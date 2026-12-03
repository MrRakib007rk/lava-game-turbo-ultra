package com.rk.lavadashboard;

import android.app.Notification;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

public class GameNotificationBlockerService extends NotificationListenerService {
    private static final String TAG = "GameNotifBlocker";

    public static volatile boolean isConnected = false;
    public static volatile int sessionBlockedCount = 0;
    public static volatile GameNotificationBlockerService instance = null;

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        isConnected = true;
        instance = this;
        Log.i(TAG, "Game Turbo Notification Shield connected & active.");
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        isConnected = false;
        instance = null;
        Log.i(TAG, "Game Turbo Notification Shield disconnected.");
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getPackageName() == null) return;

        String pkg = sbn.getPackageName();

        // 1. Never block protected packages (our app, Shizuku, System UI, Shell)
        if (com.rk.lavadashboard.telemetry.privilege.PrivilegeManager.isProtectedPackage(pkg)) return;

        // 2. Check if blocking is active and if this package is targeted
        if (!NotificationBlockerHelper.isAppBlocked(this, pkg)) {
            return;
        }

        // 3. Instant dismiss to shield gamer from heads-up popup and chime
        try {
            cancelNotification(sbn.getKey());
        } catch (Exception e) {
            try {
                cancelAllNotifications();
            } catch (Exception ignored) {}
        }

        // 4. Extract title and text to save in the blocked history log
        String appName = pkg;
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            appName = pm.getApplicationLabel(ai).toString();
        } catch (Exception ignored) {}

        String title = "";
        String text = "";
        Notification notif = sbn.getNotification();
        if (notif != null && notif.extras != null) {
            Bundle extras = notif.extras;
            CharSequence titleCs = extras.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence textCs = extras.getCharSequence(Notification.EXTRA_TEXT);
            if (textCs == null) {
                textCs = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
            }
            if (titleCs != null) title = titleCs.toString();
            if (textCs != null) text = textCs.toString();
        }

        BlockedNotificationItem item = new BlockedNotificationItem(
                pkg,
                appName,
                title,
                text,
                sbn.getPostTime() > 0 ? sbn.getPostTime() : System.currentTimeMillis()
        );

        NotificationBlockerHelper.recordBlockedNotification(this, item);
        sessionBlockedCount++;

        // 5. Notify floating HUD overlay if active
        if (OverlayService.isRunning) {
            OverlayService.notifyNotificationBlocked(appName, title);
        }
    }
}
