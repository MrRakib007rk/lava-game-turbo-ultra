package com.rk.lavadashboard;

import android.animation.ValueAnimator;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Vibrator;
import android.util.DisplayMetrics;
import android.view.Choreographer;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import android.net.TrafficStats;
import android.provider.Settings;
import com.rk.lavadashboard.audio.EsportsAudioEngine;
import com.rk.lavadashboard.display.GamingDpiManager;
import com.rk.lavadashboard.service.GameExitStateRestorer;
import com.rk.lavadashboard.ui.ThemeManager;
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;
import com.rk.lavadashboard.ui.AppConfigStore;
import com.rk.lavadashboard.ui.DualWingCockpitView;
import com.rk.lavadashboard.ui.PluginLibraryActivity;
import com.rk.lavadashboard.ui.SettingsActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Locale;

public class OverlayService extends Service {
    public static final String ACTION_START = "com.rk.lavadashboard.START";
    public static final String ACTION_STOP = "com.rk.lavadashboard.STOP";
    public static final String ACTION_TOGGLE_LOCK = "com.rk.lavadashboard.TOGGLE_LOCK";
    public static final String ACTION_TOGGLE_CROSSHAIR = "com.rk.lavadashboard.TOGGLE_CROSSHAIR";
    public static final String ACTION_TOGGLE_NOTES = "com.rk.lavadashboard.TOGGLE_NOTES";
    public static final String ACTION_TOGGLE_BROWSER = "com.rk.lavadashboard.TOGGLE_BROWSER";
    public static final String ACTION_CYCLE_PERF_MODE = "com.rk.lavadashboard.CYCLE_PERF_MODE";
    public static final String ACTION_START_BENCHMARK = "com.rk.lavadashboard.START_BENCHMARK";

    private static final String CHANNEL = "game_turbo_channel";
    public static final String PREFS = "lava_hud_prefs";

    public static volatile boolean isRunning = false;
    public static volatile boolean isTouchLocked = false;
    public static volatile boolean isCrosshairActive = false;
    public static volatile boolean isNotesActive = false;
    public static volatile boolean isBrowserActive = false;
    public static volatile OverlayService activeInstance;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private HandlerThread bgThread;
    private Handler bgHandler;

    private WindowManager windowManager;
    private ViewGroup overlay;
    private LinearLayout panel;
    private LinearLayout edgeHandleView;
    private TextView edgeHandleFpsText;
    private TextView edgeHandleChevron;
    private View edgeHandleStatusDot;
    private boolean isMinimizedToEdge = false;
    private boolean isDockedOnRightEdge = false;
    private int lastExpandedX = -1, lastExpandedY = -1;
    private WindowManager.LayoutParams overlayParams;
    private TextView headerText;
    private TextView statusDot;
    private TextView metricsView;
    private LinearLayout footerControls;

    // Action buttons in Footer
    private TextView btnMode;
    private TextView btnFsr;
    private TextView btnFpsgo;
    private TextView btnAim;
    private TextView btnNotes;
    private TextView btnWeb;
    private TextView btnDnd;
    private TextView btnSteps;
    private TextView btnDpi;
    private TextView btnBench;
    private TextView btnSnap;
    private TextView btnBoost;
    private TextView btnLock;
    private TextView btnClose;

    // Crosshair Window
    private CrosshairView crosshairView;
    private WindowManager.LayoutParams crosshairParams;

    // Floating Notes Window
    private FloatingNotesView notesView;
    private WindowManager.LayoutParams notesParams;

    // Floating Web Helper Window
    private FloatingBrowserView browserView;
    private WindowManager.LayoutParams browserParams;

    // RedMagic Dual-Wing In-Game Cockpit Window
    private DualWingCockpitView dualWingCockpitView;
    private WindowManager.LayoutParams cockpitParams;
    private volatile String cachedCpuGhz = "-- GHz";
    private long lastRxBytes = 0L;
    private long lastNetSampleMs = 0L;
    private String cachedNetSpeed = "0 KB/s";

    private boolean expanded = false;
    private long previousTotal = -1, previousIdle = -1;
    private float downX, downY;
    private int initialX, initialY;

    // Live UI Frame Rate Counter (Choreographer)
    private int frameCount = 0;
    private long lastFpsTimestampNs = 0;
    private volatile int currentUiFps = 0;
    private boolean choreographerActive = false;

    // Cached Telemetry
    private volatile int batteryLevel = -1;
    private volatile int batteryTempTenths = -1;
    private volatile int batteryVoltageMv = -1;
    private volatile int batteryHealth = BatteryManager.BATTERY_HEALTH_UNKNOWN;
    private volatile int batteryCurrentMa = 0;

    private volatile int pingMs = -1;
    private volatile int prevPingMs = -1;
    private volatile int pingJitterMs = 0;
    private int pingTick = 0;
    private boolean receiverRegistered = false;
    private boolean thermalWarningTriggered = false;
    private volatile String lastActiveGame = "In-Game";
    private volatile String lastActivePkg = null;
    private int outOfGameSeconds = 0;

    private final Choreographer.FrameCallback frameCallback = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            if (!choreographerActive) return;
            frameCount++;
            if (lastFpsTimestampNs == 0) {
                lastFpsTimestampNs = frameTimeNanos;
            } else {
                long elapsedNs = frameTimeNanos - lastFpsTimestampNs;
                if (elapsedNs >= 1_000_000_000L) {
                    currentUiFps = Math.round((frameCount * 1_000_000_000f) / elapsedNs);
                    frameCount = 0;
                    lastFpsTimestampNs = frameTimeNanos;
                }
            }
            Choreographer.getInstance().postFrameCallback(this);
        }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0 && scale > 0) {
                batteryLevel = (level * 100) / scale;
            }
            batteryTempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
            batteryVoltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
            batteryHealth = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN);
        }
    };

    private final BroadcastReceiver blockerReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            mainHandler.post(() -> updateFooterControlsState());
        }
    };
    private boolean blockerReceiverRegistered = false;

    public static void notifyNotificationBlocked(String appName, String title) {
        if (activeInstance != null) {
            activeInstance.mainHandler.post(() -> {
                activeInstance.updateFooterControlsState();
                if (NotificationBlockerHelper.isShowHudToast(activeInstance)) {
                    Toast.makeText(activeInstance, " Shield Silenced: " + appName, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private final Runnable refreshTask = new Runnable() {
        @Override
        public void run() {
            if (!isRunning) return;
            final TelemetrySnapshot snap = sampleTelemetry();
            mainHandler.post(() -> updateOverlayUi(snap));

            // Phase 6B: Evaluate foreground package for automatic state restoration on game exit
            if (lastActivePkg != null && !lastActivePkg.isEmpty()) {
                GameExitStateRestorer.getInstance().evaluateForegroundState(OverlayService.this, lastActivePkg);
            }

            if (bgHandler != null) {
                bgHandler.postDelayed(this, 1000);
            }
        }
    };

    private static class TelemetrySnapshot {
        String fullText;
        String miniText;
        int statusColor;
        boolean isThermalOverheat;
        boolean isEarlyThrottleRisk;
        String throttleWarningMsg;
        int activeFps = 0;
        boolean hasTrueFps = false;
        int displayHz = 120;
        float currentTempC = 0f;
        float cpuTempC = 0f;
        float gpuTempC = 0f;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        activeInstance = this;
        isRunning = true;
        isTouchLocked = false;
        isCrosshairActive = false;
        isNotesActive = false;
        isBrowserActive = false;

        PerformanceGovernor.init(this);
        NetworkGovernor.init(this);
        com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine.getInstance(this);
        NotificationBlockerHelper.initDefaultsIfNeeded(this);
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createChannel();

        bgThread = new HandlerThread("GameTurboMetricsEngine");
        bgThread.start();
        bgHandler = new Handler(bgThread.getLooper());

        try {
            Intent sticky = registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            receiverRegistered = true;
            if (sticky != null) {
                batteryReceiver.onReceive(this, sticky);
            }
        } catch (Exception ignored) {}

        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction(NotificationBlockerHelper.ACTION_NOTIFICATION_BLOCKED);
            filter.addAction(NotificationBlockerHelper.ACTION_BLOCKER_SETTINGS_CHANGED);
            if (Build.VERSION.SDK_INT >= 34) {
                registerReceiver(blockerReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(blockerReceiver, filter);
            }
            blockerReceiverRegistered = true;
        } catch (Exception ignored) {}

        startChoreographer();



        // Restore Crosshair state if enabled previously
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (prefs.getBoolean("crosshair_enabled", false)) {
            showCrosshair();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopOverlay();
            stopForegroundCompat();
            stopSelf();
            return START_NOT_STICKY;
        } else if (ACTION_TOGGLE_LOCK.equals(action)) {
            toggleTouchLock();
            return START_STICKY;
        } else if (ACTION_TOGGLE_CROSSHAIR.equals(action)) {
            toggleCrosshair();
            return START_STICKY;
        } else if (ACTION_TOGGLE_NOTES.equals(action)) {
            toggleNotes();
            return START_STICKY;
        } else if (ACTION_TOGGLE_BROWSER.equals(action)) {
            toggleBrowser();
            return START_STICKY;
        } else if (ACTION_CYCLE_PERF_MODE.equals(action)) {
            PerformanceGovernor.cycleMode(this);
            updateFooterControlsState();
            return START_STICKY;
        } else if (ACTION_START_BENCHMARK.equals(action)) {
            float temp = batteryTempTenths > 0 ? batteryTempTenths / 10.0f : 36.0f;
            toggleBenchmark(currentUiFps, temp, lastActiveGame);
            return START_STICKY;
        }

        startForegroundWithNotification();

        if (overlay == null) {
            showOverlay();
        }
        if (bgHandler != null) {
            bgHandler.removeCallbacks(refreshTask);
            bgHandler.post(refreshTask);
        }
        return START_STICKY;
    }

    private void startForegroundWithNotification() {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(7, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(7, notification);
        }
    }

    private void toggleTouchLock() {
        if (overlay == null || overlayParams == null) return;
        isTouchLocked = !isTouchLocked;
        if (isTouchLocked) {
            overlayParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                overlayParams.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            }
            overlay.setAlpha(0.78f);
            if (footerControls != null) footerControls.setVisibility(View.GONE);
            Toast.makeText(this, "Ghost Mode ON: Touch passes through to game. Unlock from notification bar.", Toast.LENGTH_LONG).show();
        } else {
            overlayParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                overlayParams.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            }
            overlay.setAlpha(1.0f);
            if (footerControls != null && expanded) footerControls.setVisibility(View.VISIBLE);
            Toast.makeText(this, "Overlay Touch Unlocked", Toast.LENGTH_SHORT).show();
        }
        try {
            windowManager.updateViewLayout(overlay, overlayParams);
        } catch (Exception ignored) {}
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(7, buildNotification());
    }

    public void toggleCrosshair() {
        isCrosshairActive = !isCrosshairActive;
        if (isCrosshairActive) {
            showCrosshair();
            Toast.makeText(this, "Custom Crosshair: ACTIVE", Toast.LENGTH_SHORT).show();
        } else {
            hideCrosshair();
            Toast.makeText(this, "Custom Crosshair: OFF", Toast.LENGTH_SHORT).show();
        }
        updateFooterControlsState();
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean("crosshair_enabled", isCrosshairActive).apply();
    }

    private void showCrosshair() {
        if (crosshairView != null) return;
        crosshairView = new CrosshairView(this);
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        crosshairView.setStyle(prefs.getInt("crosshair_style", CrosshairView.STYLE_CROSS));
        crosshairView.setColor(prefs.getInt("crosshair_color", 0xFF00E676));
        crosshairView.setSizeDp(prefs.getFloat("crosshair_size", 24f));

        crosshairParams = new WindowManager.LayoutParams(
                dp(52), dp(52),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        crosshairParams.gravity = Gravity.CENTER;
        try {
            windowManager.addView(crosshairView, crosshairParams);
            isCrosshairActive = true;
        } catch (Exception ignored) {}
    }

    private void hideCrosshair() {
        if (crosshairView != null) {
            try {
                windowManager.removeView(crosshairView);
            } catch (Exception ignored) {}
            crosshairView = null;
            isCrosshairActive = false;
        }
    }

    public void toggleNotes() {
        isNotesActive = !isNotesActive;
        if (isNotesActive) {
            showNotes();
        } else {
            hideNotes();
        }
        updateFooterControlsState();
    }

    private void showNotes() {
        if (notesView != null) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int width = Math.min(dp(290), (int) (dm.widthPixels * 0.88f));

        notesParams = new WindowManager.LayoutParams(
                width,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        notesParams.gravity = Gravity.TOP | Gravity.START;
        notesParams.x = dp(20);
        notesParams.y = dp(130);

        notesView = new FloatingNotesView(this, windowManager, notesParams, () -> toggleNotes());
        try {
            windowManager.addView(notesView, notesParams);
            isNotesActive = true;
        } catch (Exception ignored) {}
    }

    private void hideNotes() {
        if (notesView != null) {
            try {
                windowManager.removeView(notesView);
            } catch (Exception ignored) {}
            notesView = null;
            isNotesActive = false;
        }
    }

    public void toggleBrowser() {
        isBrowserActive = !isBrowserActive;
        if (isBrowserActive) {
            showBrowser();
        } else {
            hideBrowser();
        }
        updateFooterControlsState();
    }

    private void showBrowser() {
        if (browserView != null) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int width = Math.min(dp(330), (int) (dm.widthPixels * 0.92f));

        browserParams = new WindowManager.LayoutParams(
                width,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        browserParams.gravity = Gravity.TOP | Gravity.START;
        browserParams.x = dp(16);
        browserParams.y = dp(100);

        browserView = new FloatingBrowserView(this, windowManager, browserParams, this::toggleBrowser);
        try {
            windowManager.addView(browserView, browserParams);
            isBrowserActive = true;
        } catch (Exception ignored) {}
    }

    private void hideBrowser() {
        if (browserView != null) {
            try {
                windowManager.removeView(browserView);
                browserView.cleanup();
            } catch (Exception ignored) {}
            browserView = null;
            isBrowserActive = false;
        }
    }

    private void toggleBenchmark(int currentFps, float tempC, String game) {
        if (BenchmarkEngine.isRecording()) {
            BenchmarkEngine.stopAndGenerateReport(this, tempC, batteryLevel);
            try {
                com.rk.lavadashboard.telemetry.data.GameSessionRecorder.getInstance(this).stopSession(this, tempC, batteryLevel);
            } catch (Throwable ignored) {}
            Toast.makeText(this, " Game Session Finished! Report Saved.", Toast.LENGTH_SHORT).show();
        } else {
            try {
                com.rk.lavadashboard.telemetry.data.GameSessionRecorder.getInstance(this).startSession(this, game, tempC, batteryLevel);
            } catch (Throwable ignored) {}
            BenchmarkEngine.startSession(game, tempC, batteryLevel, reportCard -> {
                mainHandler.post(() -> showBenchmarkReportDialog(reportCard));
            });
            Toast.makeText(this, " Game Session Started! Play your match…", Toast.LENGTH_SHORT).show();
        }
        updateFooterControlsState();
    }

    private void showBenchmarkReportDialog(String reportCard) {
        try {
            AlertDialog.Builder builder = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle(" Match Benchmark Results")
                    .setMessage(reportCard)
                    .setPositiveButton("Awesome!", null)
                    .setNeutralButton("Copy Report", (d, which) -> {
                        android.content.ClipboardManager cb = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        if (cb != null) {
                            cb.setPrimaryClip(android.content.ClipData.newPlainText("GameTurboBench", reportCard));
                            Toast.makeText(this, "Copied benchmark card to clipboard!", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("View Graphs", (d, which) -> {
                        long lastId = com.rk.lavadashboard.telemetry.data.GameSessionRecorder.getInstance(this).getLastSavedSessionId();
                        try {
                            Intent intent = new Intent(this, com.rk.lavadashboard.telemetry.ui.SessionAnalyticsActivity.class);
                            intent.putExtra("session_id", lastId);
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(intent);
                        } catch (Exception e) {
                            Toast.makeText(this, "Session #" + lastId + " saved to database. Analytics viewer available in dashboard.", Toast.LENGTH_LONG).show();
                        }
                    });

            AlertDialog dialog = builder.create();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            }
            dialog.show();
        } catch (Exception e) {
            Toast.makeText(this, "Benchmark Complete! Check Dashboard app to view report.", Toast.LENGTH_LONG).show();
        }
    }

    private void updateFooterControlsState() {
        if (btnAim != null) {
            btnAim.setText(isCrosshairActive ? "[ AIM: ON ]" : "[ AIM ]");
            btnAim.setTextColor(isCrosshairActive ? 0xFF00E676 : 0xFF80CBC4);
        }
        if (btnNotes != null) {
            btnNotes.setText(isNotesActive ? "[ NOTE: ON ]" : "[ NOTE ]");
            btnNotes.setTextColor(isNotesActive ? 0xFF00E5FF : 0xFF90CAF9);
        }
        if (btnWeb != null) {
            btnWeb.setText(isBrowserActive ? "[ WEB: ON ]" : "[ WEB ]");
            btnWeb.setTextColor(isBrowserActive ? 0xFFE040FB : 0xFFCE93D8);
        }
        if (btnMode != null) {
            btnMode.setText("[ " + PerformanceGovernor.getModeLabel() + " ]");
            btnMode.setTextColor(PerformanceGovernor.getModeColor());
        }
        if (btnFsr != null) {
            btnFsr.setText("[ " + PerformanceGovernor.getDownscaleLabel() + " ]");
            btnFsr.setTextColor(PerformanceGovernor.isDownscaleActive ? 0xFF00E5FF : 0xFF78909C);
        }
        if (btnFpsgo != null) {
            btnFpsgo.setText("[ " + PerformanceGovernor.getFpsgoLabel() + " ]");
            btnFpsgo.setTextColor(PerformanceGovernor.getFpsgoColor());
        }
        if (btnBench != null) {
            if (BenchmarkEngine.isRecording()) {
                btnBench.setText("[ REC: " + BenchmarkEngine.getElapsedFormatted() + " ]");
                btnBench.setTextColor(0xFFFF1744);
            } else {
                btnBench.setText("[ SESSION ]");
                btnBench.setTextColor(0xFFFFD54F);
            }
        }
        if (btnDnd != null) {
            btnDnd.setText(getDndButtonLabel());
            btnDnd.setTextColor(getDndButtonColor());
        }
        if (btnSteps != null) {
            boolean audioOn = com.rk.lavadashboard.audio.EsportsAudioEngine.getInstance(this).isAudioEnabled();
            int preset = com.rk.lavadashboard.audio.EsportsAudioEngine.getInstance(this).getCurrentPreset();
            String name = (preset == com.rk.lavadashboard.audio.EsportsAudioEngine.PRESET_FOOTSTEPS) ? "STEPS" : "EQ";
            btnSteps.setText(audioOn ? "[ " + name + ": ON ]" : "[ " + name + ": OFF ]");
            btnSteps.setTextColor(audioOn ? 0xFFFF7043 : 0xFF78909C);
        }
        if (btnDpi != null) {
            int dpi = com.rk.lavadashboard.display.GamingDpiManager.getActiveDpi(this);
            btnDpi.setText("[ DPI: " + dpi + " ]");
            btnDpi.setTextColor(dpi != com.rk.lavadashboard.display.GamingDpiManager.DEFAULT_DPI ? 0xFF00E5FF : 0xFF90A4AE);
        }
    }

    private String getDndButtonLabel() {
        boolean enabled = NotificationBlockerHelper.isBlockerEnabled(this);
        if (!enabled) return "[ DND: OFF ]";
        int blocked = GameNotificationBlockerService.sessionBlockedCount;
        return blocked > 0 ? "[ DND: " + blocked + " ]" : "[ DND: ON ]";
    }

    private int getDndButtonColor() {
        boolean enabled = NotificationBlockerHelper.isBlockerEnabled(this);
        return enabled ? 0xFF00E676 : 0xFF78909C;
    }

    private void startChoreographer() {
        mainHandler.post(() -> {
            if (!choreographerActive) {
                choreographerActive = true;
                lastFpsTimestampNs = 0;
                frameCount = 0;
                Choreographer.getInstance().postFrameCallback(frameCallback);
            }
        });
    }

    private void stopChoreographer() {
        choreographerActive = false;
        mainHandler.post(() -> Choreographer.getInstance().removeFrameCallback(frameCallback));
    }

    private void stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(Service.STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
    }

    private void createChannel() {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL, "Game Turbo Ultra HUD", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Controls for Game Turbo Ultra performance HUD.");
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent piOpen = PendingIntent.getActivity(this, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent lockIntent = new Intent(this, OverlayService.class);
        lockIntent.setAction(ACTION_TOGGLE_LOCK);
        PendingIntent piLock = PendingIntent.getService(this, 1, lockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent aimIntent = new Intent(this, OverlayService.class);
        aimIntent.setAction(ACTION_TOGGLE_CROSSHAIR);
        PendingIntent piAim = PendingIntent.getService(this, 2, aimIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stopIntent = new Intent(this, OverlayService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent piStop = PendingIntent.getService(this, 3, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String lockLabel = isTouchLocked ? "Unlock Touch" : "Ghost Lock";
        String aimLabel = isCrosshairActive ? "Aim: OFF" : "Aim: ON";
        String subText = isTouchLocked
                ? "Ghost Mode ON (Touch-through active)"
                : "HUD active • Mode: " + PerformanceGovernor.getModeLabel() + " • Tap actions below";

        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.app_logo)
                .setContentTitle("Game Turbo Ultra HUD")
                .setContentText(subText)
                .setContentIntent(piOpen)
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_lock_lock, lockLabel, piLock).build())
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_menu_crop, aimLabel, piAim).build())
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_menu_close_clear_cancel, "Stop", piStop).build())
                .setOngoing(true)
                .build();
    }

    private void showOverlay() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        int savedX = prefs.getInt("hud_x", dp(14));
        int savedY = prefs.getInt("hud_y", dp(85));
        isMinimizedToEdge = prefs.getBoolean("is_minimized_to_edge", true);
        isDockedOnRightEdge = prefs.getBoolean("is_docked_on_right_edge", false);

        int themeColor = prefs.getInt("hud_theme_color", 0xFFFF3D00);

        final FrameLayout root = new FrameLayout(this);

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(11), dp(8), dp(11), dp(8));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF10181E);
        bg.setCornerRadius(dp(13));
        bg.setStroke(dp(1.3f), themeColor);
        panel.setBackground(bg);

        // Header Row with Status Dot + Title + Dock to Edge Button
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(dp(2), dp(1), dp(2), dp(4));

        statusDot = new TextView(this);
        statusDot.setText("● ");
        statusDot.setTextColor(0xFF00E676);
        statusDot.setTextSize(11);
        headerRow.addView(statusDot);

        headerText = new TextView(this);
        headerText.setText("LAVA TURBO HUD  •  −");
        headerText.setTextColor(Color.WHITE);
        headerText.setTextSize(11.5f);
        headerText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        LinearLayout.LayoutParams htParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        headerText.setLayoutParams(htParams);
        headerRow.addView(headerText);

        // Dock to Edge Tab Button in Header
        TextView btnDockEdge = new TextView(this);
        btnDockEdge.setText(" [⇥] ");
        btnDockEdge.setTextColor(0xFFFF3D00);
        btnDockEdge.setTextSize(11.5f);
        btnDockEdge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        btnDockEdge.setPadding(dp(6), dp(1), dp(4), dp(1));
        btnDockEdge.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_UP) {
                minimizeHudToEdge();
                return true;
            }
            return ev.getAction() == MotionEvent.ACTION_DOWN;
        });
        btnDockEdge.setOnClickListener(v -> minimizeHudToEdge());
        headerRow.addView(btnDockEdge);

        panel.addView(headerRow);

        // Telemetry Body
        metricsView = new TextView(this);
        metricsView.setTextColor(0xFFE2F1F8);
        metricsView.setTextSize(10.5f);
        metricsView.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL);
        metricsView.setLineSpacing(dp(2), 1.0f);
        metricsView.setText("Initializing telemetry…");
        android.widget.ScrollView details = new android.widget.ScrollView(this) {
            @Override protected void onMeasure(int w, int h) {
                int limit = Math.max(dp(64), getResources().getDisplayMetrics().heightPixels / 2);
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST));
            }
        };
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        details.addView(body);
        body.addView(metricsView);
        panel.addView(details);
        details.setVisibility(expanded ? View.VISIBLE : View.GONE);

        // Footer Action Panel (2 Neatly Arranged Rows)
        footerControls = new LinearLayout(this);
        footerControls.setOrientation(LinearLayout.VERTICAL);
        footerControls.setPadding(0, dp(6), 0, dp(1));

        // Row 1: Mode Governor | FSR Downscale | FPSGO Lock | Aim | Notes | Web | DND
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        row1.setPadding(0, 0, 0, dp(4));

        btnMode = createFooterBtn("[ " + PerformanceGovernor.getModeLabel() + " ]", PerformanceGovernor.getModeColor());
        btnFsr = createFooterBtn("[ " + PerformanceGovernor.getDownscaleLabel() + " ]", PerformanceGovernor.isDownscaleActive ? 0xFF00E5FF : 0xFF78909C);
        btnFpsgo = createFooterBtn("[ " + PerformanceGovernor.getFpsgoLabel() + " ]", PerformanceGovernor.getFpsgoColor());
        btnAim = createFooterBtn(isCrosshairActive ? "[ AIM: ON ]" : "[ AIM ]", isCrosshairActive ? 0xFF00E676 : 0xFF80CBC4);
        btnNotes = createFooterBtn(isNotesActive ? "[ NOTE: ON ]" : "[ NOTE ]", isNotesActive ? 0xFF00E5FF : 0xFF90CAF9);
        btnWeb = createFooterBtn(isBrowserActive ? "[ WEB: ON ]" : "[ WEB ]", isBrowserActive ? 0xFFE040FB : 0xFFCE93D8);
        btnDnd = createFooterBtn(getDndButtonLabel(), getDndButtonColor());
        btnSteps = createFooterBtn("[ STEPS: OFF ]", 0xFFFF7043);

        row1.addView(btnMode);
        row1.addView(btnFsr);
        row1.addView(btnFpsgo);
        row1.addView(btnAim);
        row1.addView(btnNotes);
        row1.addView(btnWeb);
        row1.addView(btnDnd);
        row1.addView(btnSteps);
        android.widget.HorizontalScrollView row1Scroll = new android.widget.HorizontalScrollView(this);
        row1Scroll.addView(row1);
        footerControls.addView(row1Scroll);

        // Row 2: Benchmark | Screenshot | Boost RAM | Ghost Lock | Dock Edge | Close
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);

        btnBench = createFooterBtn("[ BENCH ]", 0xFFFFD54F);
        btnDpi = createFooterBtn("[ DPI: 480 ]", 0xFF00E5FF);
        btnSnap = createFooterBtn("Capture", 0xFF80D8FF);
        btnBoost = createFooterBtn("[ BOOST ]", 0xFF69F0AE);
        btnLock = createFooterBtn("[ GHOST ]", 0xFFE040FB);
        TextView btnDockMini = createFooterBtn("[ EDGE ]", 0xFFFF1744);
        btnClose = createFooterBtn("Close", 0xFFFF5252);

        row2.addView(btnBench);
        row2.addView(btnDpi);
        row2.addView(btnSnap);
        row2.addView(btnBoost);
        row2.addView(btnLock);
        row2.addView(btnDockMini);
        row2.addView(btnClose);
        android.widget.HorizontalScrollView row2Scroll = new android.widget.HorizontalScrollView(this);
        row2Scroll.addView(row2);
        footerControls.addView(row2Scroll);

        body.addView(footerControls);

        // Action Click Handlers
        headerRow.setOnClickListener(v -> {
            expanded = !expanded;
            details.setVisibility(expanded ? View.VISIBLE : View.GONE);
            if (expanded && ValueAnimator.areAnimatorsEnabled()) {
                details.setAlpha(0f);
                details.animate().alpha(1f).setDuration(150).start();
            }
            if (expanded) {
                metricsView.setVisibility(View.VISIBLE);
                footerControls.setVisibility(isTouchLocked ? View.GONE : View.VISIBLE);
                headerText.setText("LAVA TURBO HUD  •  −");
            } else {
                metricsView.setVisibility(View.GONE);
                footerControls.setVisibility(View.GONE);
                headerText.setText("LAVA TURBO HUD  •  +");
            }
            if (bgHandler != null) { bgHandler.removeCallbacks(refreshTask); bgHandler.post(refreshTask); }
        });

        btnMode.setOnClickListener(v -> {
            PerformanceGovernor.cycleMode(this);
            updateFooterControlsState();
        });
        btnFsr.setOnClickListener(v -> {
            PerformanceGovernor.toggleRenderDownscale(this, lastActivePkg);
            updateFooterControlsState();
        });
        btnFpsgo.setOnClickListener(v -> {
            PerformanceGovernor.toggleFpsgoLock(this, lastActivePkg);
            updateFooterControlsState();
        });
        btnAim.setOnClickListener(v -> toggleCrosshair());
        btnNotes.setOnClickListener(v -> toggleNotes());
        btnWeb.setOnClickListener(v -> toggleBrowser());
        btnDnd.setOnClickListener(v -> {
            boolean enabled = NotificationBlockerHelper.toggleBlocker(this);
            updateFooterControlsState();
            Toast.makeText(this, enabled ? " Game DND Shield: ACTIVE" : "Game DND Shield: PAUSED", Toast.LENGTH_SHORT).show();
        });

        btnSteps.setOnClickListener(v -> {
            PerformanceGovernor.toggleFootstepBoost(this);
            updateFooterControlsState();
        });
        btnSteps.setOnLongClickListener(v -> {
            PerformanceGovernor.openAudioEqualizer(this);
            return true;
        });

        btnDpi.setOnClickListener(v -> {
            com.rk.lavadashboard.display.GamingDpiManager.showDpiSelectionDialog(this);
        });

        btnBench.setOnClickListener(v -> {
            float temp = batteryTempTenths > 0 ? batteryTempTenths / 10.0f : 36.0f;
            toggleBenchmark(currentUiFps, temp, lastActiveGame);
        });
        btnSnap.setOnClickListener(v -> PerformanceGovernor.takeInstantScreenshot(this));
        btnBoost.setOnClickListener(v -> PerformanceGovernor.purgeBackgroundRam(this));
        btnLock.setOnClickListener(v -> toggleTouchLock());
        btnDockMini.setOnClickListener(v -> minimizeHudToEdge());

        btnClose.setOnClickListener(v -> {
            stopOverlay();
            stopForegroundCompat();
            stopSelf();
        });

        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        View.OnTouchListener dragOrClick = new View.OnTouchListener() {
            private boolean isDragging;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (overlayParams == null || isTouchLocked) return false;
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        initialX = overlayParams.x;
                        initialY = overlayParams.y;
                        isDragging = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (event.getRawX() - downX);
                        int dy = (int) (event.getRawY() - downY);
                        if (!isDragging && Math.hypot(dx, dy) > touchSlop) {
                            isDragging = true;
                        }
                        if (isDragging) {
                            DisplayMetrics dm = getResources().getDisplayMetrics();
                            int maxX = Math.max(0, dm.widthPixels - panel.getWidth());
                            int maxY = Math.max(0, dm.heightPixels - panel.getHeight());
                            overlayParams.x = Math.max(0, Math.min(maxX, initialX + dx));
                            overlayParams.y = Math.max(0, Math.min(maxY, initialY + dy));
                            try {
                                windowManager.updateViewLayout(root, overlayParams);
                            } catch (Exception ignored) {}
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (!isDragging) {
                            v.performClick();
                        } else {
                            DisplayMetrics dm = getResources().getDisplayMetrics();
                            int viewW = panel.getWidth() > 0 ? panel.getWidth() : dp(280);
                            if (overlayParams.x <= dp(10) || overlayParams.x >= (dm.widthPixels - viewW - dp(10))) {
                                minimizeHudToEdge();
                            } else {
                                snapToNearestEdge(panel);
                            }
                        }
                        return true;
                }
                return false;
            }
        };

        headerText.setOnTouchListener(dragOrClick);
        headerText.setMaxWidth(Math.min(dp(340), getResources().getDisplayMetrics().widthPixels - dp(60)));
        headerText.setText(expanded ? "Game telemetry" : "Reading metrics");

        // --- Build RedMagic In-Game Edge Pull-In Mini Sidebar Handle (Feature 3) ---
        edgeHandleView = new LinearLayout(this);
        edgeHandleView.setOrientation(LinearLayout.VERTICAL);
        edgeHandleView.setGravity(Gravity.CENTER);
        edgeHandleView.setMinimumWidth(dp(30));
        edgeHandleView.setPadding(dp(4), dp(8), dp(4), dp(8));

        edgeHandleStatusDot = new View(this);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(6), dp(6));
        dotLp.setMargins(0, 0, 0, dp(4));
        edgeHandleStatusDot.setLayoutParams(dotLp);
        edgeHandleStatusDot.setBackground(createCircleDrawable(0xFF00E676));
        edgeHandleView.addView(edgeHandleStatusDot);

        edgeHandleFpsText = new TextView(this);
        edgeHandleFpsText.setText("120");
        edgeHandleFpsText.setTextColor(0xFFE2F1F8);
        edgeHandleFpsText.setTextSize(9.5f);
        edgeHandleFpsText.setMaxLines(1);
        edgeHandleFpsText.setSingleLine(true);
        edgeHandleFpsText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        edgeHandleFpsText.setGravity(Gravity.CENTER);
        edgeHandleView.addView(edgeHandleFpsText);

        edgeHandleChevron = new TextView(this);
        edgeHandleChevron.setText("›");
        edgeHandleChevron.setTextColor(0xFFFF1744);
        edgeHandleChevron.setTextSize(14f);
        edgeHandleChevron.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        edgeHandleChevron.setGravity(Gravity.CENTER);
        edgeHandleView.addView(edgeHandleChevron);

        updateEdgeHandleAppearance(0xFFFF1744);

        View.OnTouchListener edgeTouchListener = new View.OnTouchListener() {
            private float startX, startY;
            private int initY;
            private boolean isDraggingY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (overlayParams == null || isTouchLocked) return false;
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = event.getRawX();
                        startY = event.getRawY();
                        initY = overlayParams.y;
                        isDraggingY = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - startX;
                        float dy = event.getRawY() - startY;

                        if (!isDraggingY && Math.abs(dy) > touchSlop) {
                            isDraggingY = true;
                        }

                        if (isDraggingY) {
                            DisplayMetrics dm = getResources().getDisplayMetrics();
                            int maxY = Math.max(dp(20), dm.heightPixels - dp(90));
                            overlayParams.y = Math.max(dp(20), Math.min(maxY, initY + (int) dy));
                            try {
                                windowManager.updateViewLayout(root, overlayParams);
                            } catch (Exception ignored) {}
                        }

                        boolean pulledInward = isDockedOnRightEdge ? (dx < -dp(22)) : (dx > dp(22));
                        if (pulledInward) {
                            expandHudFromEdge();
                            return true;
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        float totalDx = event.getRawX() - startX;
                        boolean pulledIn = isDockedOnRightEdge ? (totalDx < -dp(18)) : (totalDx > dp(18));
                        if (!isDraggingY || pulledIn) {
                            expandHudFromEdge();
                        } else {
                            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                                    .putInt("edge_handle_y", overlayParams.y)
                                    .apply();
                        }
                        return true;
                }
                return false;
            }
        };
        edgeHandleView.setOnTouchListener(edgeTouchListener);

        root.addView(panel);
        root.addView(edgeHandleView);

        overlayParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            overlayParams.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        }
        overlayParams.gravity = Gravity.TOP | Gravity.START;

        DisplayMetrics dm = getResources().getDisplayMetrics();
        if (isMinimizedToEdge) {
            panel.setVisibility(View.GONE);
            edgeHandleView.setVisibility(View.VISIBLE);
            int handleW = dp(26);
            overlayParams.x = isDockedOnRightEdge ? (dm.widthPixels - handleW) : 0;
            int savedHandleY = prefs.getInt("edge_handle_y", savedY);
            overlayParams.y = Math.max(dp(20), Math.min(dm.heightPixels - dp(90), savedHandleY));
        } else {
            panel.setVisibility(View.VISIBLE);
            edgeHandleView.setVisibility(View.GONE);
            overlayParams.x = savedX;
            overlayParams.y = savedY;
        }

        root.addOnLayoutChangeListener((v, left, top, right, bottom, oldL, oldT, oldR, oldB) -> {
            if (overlay != root || overlayParams == null) return;
            DisplayMetrics dMetrics = getResources().getDisplayMetrics();
            if (isMinimizedToEdge) {
                int handleW = right - left > 0 ? (right - left) : dp(26);
                int targetX = isDockedOnRightEdge ? (dMetrics.widthPixels - handleW) : 0;
                int targetY = Math.max(dp(20), Math.min(dMetrics.heightPixels - dp(90), overlayParams.y));
                if (overlayParams.x != targetX || overlayParams.y != targetY) {
                    overlayParams.x = targetX;
                    overlayParams.y = targetY;
                    windowManager.updateViewLayout(root, overlayParams);
                }
            } else {
                int x = HudBounds.clamp(overlayParams.x, dMetrics.widthPixels, right - left);
                int y = HudBounds.clamp(overlayParams.y, dMetrics.heightPixels, bottom - top);
                if (x != overlayParams.x || y != overlayParams.y) {
                    overlayParams.x = x;
                    overlayParams.y = y;
                    windowManager.updateViewLayout(root, overlayParams);
                }
            }
        });

        overlay = root;
        updateOverlayVisibility();
        windowManager.addView(overlay, overlayParams);
    }

    private TextView createFooterBtn(String label, int color) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(color);
        tv.setTextSize(10.5f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(7), dp(4), dp(7), dp(4));

        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(5));
        gd.setColor(0x33101826);
        gd.setStroke(dp(1), (color & 0x00FFFFFF) | 0x55000000);
        tv.setBackground(gd);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(2), dp(2), dp(2), dp(2));
        tv.setLayoutParams(lp);
        return tv;
    }

    private void snapToNearestEdge(final View panel) {
        if (overlayParams == null) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int screenWidth = dm.widthPixels;
        int viewWidth = panel.getWidth();
        int centerX = overlayParams.x + (viewWidth / 2);
        final int targetX = (centerX < screenWidth / 2)
                ? dp(8)
                : Math.max(dp(8), screenWidth - viewWidth - dp(8));

        ValueAnimator animator = ValueAnimator.ofInt(overlayParams.x, targetX);
        animator.setDuration(180);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(animation -> {
            if (overlay == null || overlayParams == null) return;
            overlayParams.x = (int) animation.getAnimatedValue();
            try {
                windowManager.updateViewLayout(overlay, overlayParams);
            } catch (Exception ignored) {}
        });
        animator.start();

        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putInt("hud_x", targetX)
                .putInt("hud_y", overlayParams.y)
                .apply();
    }

    public void minimizeHudToEdge() {
        if (overlay == null || overlayParams == null) return;
        isMinimizedToEdge = true;
        lastExpandedX = overlayParams.x;
        lastExpandedY = overlayParams.y;

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int screenWidth = dm.widthPixels;
        int panelW = panel != null && panel.getWidth() > 0 ? panel.getWidth() : dp(280);
        int center = lastExpandedX + (panelW / 2);
        isDockedOnRightEdge = (center > screenWidth / 2);

        updateEdgeHandleAppearance(0xFFFF3D00);

        if (panel != null) panel.setVisibility(View.GONE);
        if (edgeHandleView != null) edgeHandleView.setVisibility(View.VISIBLE);

        int handleWidth = dp(26);
        overlayParams.x = isDockedOnRightEdge ? (screenWidth - handleWidth) : 0;
        int savedY = getSharedPreferences(PREFS, MODE_PRIVATE).getInt("edge_handle_y", lastExpandedY);
        int maxY = Math.max(dp(20), dm.heightPixels - dp(90));
        overlayParams.y = Math.max(dp(20), Math.min(maxY, savedY));

        try {
            windowManager.updateViewLayout(overlay, overlayParams);
        } catch (Exception ignored) {}

        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean("is_minimized_to_edge", true)
                .putBoolean("is_docked_on_right_edge", isDockedOnRightEdge)
                .apply();
        Toast.makeText(this, "Lava HUD docked to edge tab. Pull inward to open.", Toast.LENGTH_SHORT).show();
    }

    private void expandHudFromEdge() {
        if (overlay == null || overlayParams == null) return;
        showDualWingCockpit();
    }

    private void showDualWingCockpit() {
        if (windowManager == null) return;
        if (dualWingCockpitView != null) {
            dismissDualWingCockpit();
            return;
        }
        isMinimizedToEdge = false;
        if (overlay != null) overlay.setVisibility(View.GONE);

        int overlayType = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        cockpitParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );
        cockpitParams.gravity = Gravity.TOP | Gravity.START;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            cockpitParams.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        dualWingCockpitView = new DualWingCockpitView(this, new DualWingCockpitView.CockpitActionListener() {
            @Override
            public void onDismissRequested() {
                dismissDualWingCockpit();
            }

            @Override
            public void onOpenHome() {
                dismissDualWingCockpit();
                Intent i = new Intent(OverlayService.this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(i);
            }

            @Override
            public void onOpenPlugins() {
                dismissDualWingCockpit();
                Intent i = new Intent(OverlayService.this, PluginLibraryActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            }

            @Override
            public void onOpenSettings() {
                dismissDualWingCockpit();
                Intent i = new Intent(OverlayService.this, SettingsActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            }

            @Override
            public void onCyclePerformanceMode() {
                try {
                    PerformanceGovernor.cycleMode(OverlayService.this);
                    syncCockpitStates();
                } catch (Throwable ignored) {}
            }

            @Override
            public void onToggleCrosshair() {
                try {
                    toggleCrosshair();
                    syncCockpitStates();
                } catch (Throwable ignored) {}
            }

            @Override
            public void onOpenAudioEq() {
                dismissDualWingCockpit();
                mainHandler.postDelayed(() -> {
                    try {
                        EsportsAudioEngine.showAudioEngineDialog(OverlayService.this);
                    } catch (Throwable ignored) {}
                }, 190L);
            }

            @Override
            public void onOpenGamingDpi() {
                dismissDualWingCockpit();
                mainHandler.postDelayed(() -> {
                    try {
                        GamingDpiManager.showDpiSelectionDialog(OverlayService.this);
                    } catch (Throwable ignored) {}
                }, 190L);
            }

            @Override
            public void onToggleNotes() {
                try {
                    dismissDualWingCockpit();
                    toggleNotes();
                } catch (Throwable ignored) {}
            }

            @Override
            public void onToggleBrowser() {
                try {
                    dismissDualWingCockpit();
                    toggleBrowser();
                } catch (Throwable ignored) {}
            }

            @Override
            public void onToggleDnd() {
                boolean next = !AppConfigStore.getBoolean(OverlayService.this, AppConfigStore.KEY_DND_SHIELD, true);
                AppConfigStore.setBoolean(OverlayService.this, AppConfigStore.KEY_DND_SHIELD, next);
                Toast.makeText(OverlayService.this, next ? "Gaming DND Shield: ON" : "Gaming DND Shield: OFF", Toast.LENGTH_SHORT).show();
                syncCockpitStates();
            }

            @Override
            public void onToggleNetShield() {
                boolean currentlyEnabled = AppConfigStore.getBoolean(OverlayService.this, AppConfigStore.KEY_BG_NET_SHIELD, false);
                boolean next = !currentlyEnabled;
                if (next && GameExitStateRestorer.isHotspotOrTetheringActive(OverlayService.this)) {
                    Toast.makeText(OverlayService.this, "Hotspot / Tethering Active — Net Shield Disabled", Toast.LENGTH_SHORT).show();
                    return;
                }
                AppConfigStore.setBoolean(OverlayService.this, AppConfigStore.KEY_BG_NET_SHIELD, next);
                if (bgHandler != null) {
                    bgHandler.post(() -> {
                        PrivilegeManager pm = PrivilegeManager.getInstance(OverlayService.this);
                        if (pm.isElevated()) {
                            pm.executeShellCommand("cmd netpolicy set restrict-background " + (next ? "true" : "false"));
                            mainHandler.post(() -> Toast.makeText(OverlayService.this,
                                    next ? "Background Net Shield: ACTIVE" : "Background Net Shield: OFF", Toast.LENGTH_SHORT).show());
                        } else {
                            mainHandler.post(() -> Toast.makeText(OverlayService.this,
                                    "Connect Shizuku/ADB for NetPolicy Shield", Toast.LENGTH_SHORT).show());
                        }
                    });
                }
                syncCockpitStates();
            }

            @Override
            public void onToggleAntiDim() {
                boolean next = !AppConfigStore.getBoolean(OverlayService.this, AppConfigStore.KEY_AUTO_BRIGHTNESS_LOCK, true);
                AppConfigStore.setBoolean(OverlayService.this, AppConfigStore.KEY_AUTO_BRIGHTNESS_LOCK, next);
                try {
                    if (Settings.System.canWrite(OverlayService.this)) {
                        Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                                next ? Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                                     : Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC);
                    }
                } catch (Throwable ignored) {}
                if (next) {
                    GameExitStateRestorer.getInstance().markAntiDimModified();
                }
                Toast.makeText(OverlayService.this, next ? "Anti-Dim Lock: ON" : "Auto-Brightness: RESTORED", Toast.LENGTH_SHORT).show();
                syncCockpitStates();
            }

            @Override
            public void onToggleTouchLock() {
                try {
                    toggleTouchLock();
                    syncCockpitStates();
                } catch (Throwable ignored) {}
            }

            @Override
            public void onTriggerClutchSnap() {
                dismissDualWingCockpit();
                if (bgHandler != null) {
                    bgHandler.postDelayed(() -> {
                        try {
                            PrivilegeManager pm = PrivilegeManager.getInstance(OverlayService.this);
                            if (pm.isElevated()) {
                                String out = "/sdcard/Pictures/GameTurbo_Clutch_" + System.currentTimeMillis() + ".png";
                                pm.executeShellCommand("screencap -p " + out);
                                mainHandler.post(() -> Toast.makeText(OverlayService.this, "Clutch Snap saved to Pictures", Toast.LENGTH_SHORT).show());
                            } else {
                                mainHandler.post(() -> Toast.makeText(OverlayService.this, "Connect Shizuku/ADB for zero-popup Clutch Snap", Toast.LENGTH_SHORT).show());
                            }
                        } catch (Throwable ignored) {}
                    }, 220L);
                }
            }

            @Override
            public void onToggleMuteCalls() {
                boolean next = !AppConfigStore.getBoolean(OverlayService.this, AppConfigStore.KEY_MUTE_CALLS, false);
                AppConfigStore.setBoolean(OverlayService.this, AppConfigStore.KEY_MUTE_CALLS, next);
                Toast.makeText(OverlayService.this, next ? "Call Silence: ON" : "Call Silence: OFF", Toast.LENGTH_SHORT).show();
                syncCockpitStates();
            }

            @Override
            public void onTriggerRamClean() {
                if (bgHandler != null) {
                    bgHandler.post(() -> {
                        PrivilegeManager pm = PrivilegeManager.getInstance(OverlayService.this);
                        if (pm.isElevated()) pm.executeShellCommand("am kill-all");
                        mainHandler.post(() -> Toast.makeText(OverlayService.this, "Background cache purged", Toast.LENGTH_SHORT).show());
                    });
                }
            }
        });

        try {
            windowManager.addView(dualWingCockpitView, cockpitParams);
            syncCockpitStates();
            pollLiveCpuFreqAsync();
            dualWingCockpitView.animateOpen();
        } catch (Exception e) {
            dualWingCockpitView = null;
            if (overlay != null) overlay.setVisibility(View.VISIBLE);
        }
    }

    private void dismissDualWingCockpit() {
        final DualWingCockpitView viewToRemove = dualWingCockpitView;
        dualWingCockpitView = null;
        if (viewToRemove != null) {
            viewToRemove.animateClose(() -> {
                try {
                    if (windowManager != null) windowManager.removeView(viewToRemove);
                } catch (Exception ignored) {}
                isMinimizedToEdge = true;
                if (overlay != null) overlay.setVisibility(View.VISIBLE);
                if (panel != null) panel.setVisibility(View.GONE);
                if (edgeHandleView != null) edgeHandleView.setVisibility(View.VISIBLE);
            });
        } else {
            isMinimizedToEdge = true;
            if (overlay != null) overlay.setVisibility(View.VISIBLE);
        }
    }

    private void syncCockpitStates() {
        if (dualWingCockpitView == null) return;
        boolean eqOn = EsportsAudioEngine.getInstance(this).isAudioEnabled();
        boolean dndOn = AppConfigStore.getBoolean(this, AppConfigStore.KEY_DND_SHIELD, true);
        boolean netShield = AppConfigStore.getBoolean(this, AppConfigStore.KEY_BG_NET_SHIELD, false);
        boolean antiDim = AppConfigStore.getBoolean(this, AppConfigStore.KEY_AUTO_BRIGHTNESS_LOCK, true);
        boolean muteCalls = AppConfigStore.getBoolean(this, AppConfigStore.KEY_MUTE_CALLS, false);
        dualWingCockpitView.updateToggleStates(isCrosshairActive, eqOn, dndOn, netShield, antiDim, isTouchLocked, muteCalls);
    }

    /**
     * Reads verified Dimensity 7300 cpufreq (policy4 big cores, fallback policy0) off the UI thread.
     */
    private void pollLiveCpuFreqAsync() {
        if (bgHandler == null) return;
        bgHandler.post(() -> {
            try {
                PrivilegeManager pm = PrivilegeManager.getInstance(OverlayService.this);
                String raw = pm.readSysNode("/sys/devices/system/cpu/cpufreq/policy4/scaling_cur_freq");
                if (raw == null || raw.trim().isEmpty()) {
                    raw = pm.readSysNode("/sys/devices/system/cpu/cpufreq/policy0/scaling_cur_freq");
                }
                if (raw != null && !raw.trim().isEmpty()) {
                    long khz = Long.parseLong(raw.trim().split("\\s+")[0]);
                    cachedCpuGhz = String.format(Locale.US, "%.2f GHz", khz / 1_000_000.0);
                }
            } catch (Throwable ignored) {}

            long nowMs = System.currentTimeMillis();
            long rx = TrafficStats.getTotalRxBytes();
            if (lastNetSampleMs > 0 && nowMs > lastNetSampleMs && rx >= lastRxBytes) {
                long kbps = ((rx - lastRxBytes) * 1000L) / ((nowMs - lastNetSampleMs) * 1024L);
                cachedNetSpeed = kbps + " KB/s";
            }
            lastRxBytes = rx;
            lastNetSampleMs = nowMs;
        });
    }

    private void updateEdgeHandleAppearance(int accentColor) {
        if (edgeHandleView == null) return;
        int activeAccent = (accentColor == 0xFFFF1744) ? 0xFFFF1744 : ThemeManager.getAccentColor(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ThemeManager.getSurfaceColor(this));
        bg.setStroke(dp(1.3f), activeAccent);
        float rad = dp(13);
        if (isDockedOnRightEdge) {
            bg.setCornerRadii(new float[]{rad, rad, 0, 0, 0, 0, rad, rad});
            edgeHandleView.setPadding(dp(5), dp(8), dp(3), dp(8));
        } else {
            bg.setCornerRadii(new float[]{0, 0, rad, rad, rad, rad, 0, 0});
            edgeHandleView.setPadding(dp(3), dp(8), dp(5), dp(8));
        }
        edgeHandleView.setBackground(bg);
        if (edgeHandleChevron != null) {
            edgeHandleChevron.setText(isDockedOnRightEdge ? "‹" : "›");
            edgeHandleChevron.setTextColor(activeAccent);
        }
    }

    private GradientDrawable createCircleDrawable(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (overlay != null && overlayParams != null) {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            if (isMinimizedToEdge) {
                int handleW = edgeHandleView != null && edgeHandleView.getWidth() > 0 ? edgeHandleView.getWidth() : dp(26);
                overlayParams.x = isDockedOnRightEdge ? (dm.widthPixels - handleW) : 0;
                overlayParams.y = Math.max(dp(20), Math.min(dm.heightPixels - dp(90), overlayParams.y));
            } else {
                int pW = panel != null && panel.getWidth() > 0 ? panel.getWidth() : dp(280);
                int pH = panel != null && panel.getHeight() > 0 ? panel.getHeight() : dp(160);
                overlayParams.x = Math.max(dp(8), Math.min(overlayParams.x, dm.widthPixels - pW));
                overlayParams.y = Math.max(dp(24), Math.min(overlayParams.y, dm.heightPixels - pH));
            }
            try {
                windowManager.updateViewLayout(overlay, overlayParams);
            } catch (Exception ignored) {}
        }
    }

    private void updateOverlayUi(TelemetrySnapshot snap) {
        if (overlay == null || snap == null) return;
        updateOverlayVisibility();
        if (statusDot != null) {
            statusDot.setTextColor(snap.statusColor);
        }

        // Multi-Zone Thermal Guardian Alert Check (Feature 1)
        if (snap.isThermalOverheat || snap.isEarlyThrottleRisk) {
            if (!thermalWarningTriggered) {
                thermalWarningTriggered = true;
                vibrateThermalAlert();
            }
        } else {
            thermalWarningTriggered = false;
        }

        // Update RedMagic Edge Handle Telemetry (Feature 3)
        if (edgeHandleStatusDot != null) {
            edgeHandleStatusDot.setBackground(createCircleDrawable(snap.statusColor));
        }
        if (edgeHandleFpsText != null) {
            if (snap.hasTrueFps && snap.activeFps > 0) {
                edgeHandleFpsText.setText(String.valueOf(snap.activeFps));
            } else {
                edgeHandleFpsText.setText(snap.displayHz + "Hz");
            }
            edgeHandleFpsText.setTextColor(snap.isThermalOverheat ? 0xFFFF1744 : (snap.isEarlyThrottleRisk ? 0xFFFF9100 : 0xFFE2F1F8));
        }
        if (isMinimizedToEdge) {
            updateEdgeHandleAppearance(snap.statusColor);
        }

        if (expanded) {
            if (metricsView != null) metricsView.setText(snap.fullText);
            if (headerText != null) {
                if (snap.throttleWarningMsg != null) {
                    headerText.setText(snap.throttleWarningMsg);
                    headerText.setTextColor(snap.statusColor);
                } else {
                    headerText.setText(isTouchLocked ? "LAVA TURBO HUD [LOCKED]" : "LAVA TURBO HUD  •  −");
                    headerText.setTextColor(Color.WHITE);
                }
            }
        } else {
            if (headerText != null) {
                if (snap.throttleWarningMsg != null) {
                    headerText.setText(snap.miniText + (snap.isThermalOverheat ? "  [HOT]" : "  [THROTTLE RISK]"));
                    headerText.setTextColor(snap.statusColor);
                } else {
                    headerText.setText(snap.miniText);
                    headerText.setTextColor(Color.WHITE);
                }
            }
        }
        updateFooterControlsState();

        if (dualWingCockpitView != null) {
            pollLiveCpuFreqAsync();
            int batPct = 0;
            float tempC = 0f;
            try {
                Intent bat = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (bat != null) {
                    int lvl = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                    int scale = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                    if (lvl >= 0 && scale > 0) batPct = (lvl * 100) / scale;
                    tempC = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
                }
            } catch (Throwable ignored) {}
            dualWingCockpitView.updateTelemetry(
                    cachedCpuGhz,
                    snap.hasTrueFps ? snap.activeFps : 0,
                    batPct,
                    tempC,
                    cachedNetSpeed,
                    PerformanceGovernor.getModeLabel()
            );
        }
    }

    private void vibrateThermalAlert() {
        try {
            Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                v.vibrate(new long[]{0, 120, 80, 120}, -1);
            }
        } catch (Exception ignored) {}
    }

    private TelemetrySnapshot sampleTelemetry() {
        TelemetrySnapshot snap = new TelemetrySnapshot();

        String cpu = readCpuLoad();

        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mi);
        long totalMb = mi.totalMem / (1024 * 1024);
        long usedMb = (mi.totalMem - mi.availMem) / (1024 * 1024);
        int ramPct = totalMb > 0 ? (int) ((usedMb * 100L) / totalMb) : 0;

        batteryCurrentMa = 0;
        // Battery Current (mA)
        try {
            BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
            if (bm != null) {
                int ua = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                if (ua != Integer.MIN_VALUE && ua != 0) {
                    batteryCurrentMa = ua / 1000;
                }
            }
        } catch (Exception ignored) {}

        String levelText = batteryLevel >= 0 ? batteryLevel + "%" : "N/A";
        float tempC = batteryTempTenths >= 0 ? batteryTempTenths / 10.0f : 0f;
        String tempText = batteryTempTenths >= 0
                ? String.format(Locale.US, "%.1f°C", tempC)
                : "N/A";

        snap.currentTempC = tempC;
        snap.isThermalOverheat = (batteryTempTenths >= 410); // 41.0°C alert threshold

        String voltText = batteryVoltageMv > 0
                ? String.format(Locale.US, "%.2fV", batteryVoltageMv / 1000.0)
                : "";

        String currentText = batteryCurrentMa != 0
                ? (batteryCurrentMa > 0 ? "+" : "") + batteryCurrentMa + "mA"
                : "";

        StringBuilder battDetails = new StringBuilder(levelText).append(" • ").append(tempText);
        if (!currentText.isEmpty()) battDetails.append(" (").append(currentText).append(")");
        if (!voltText.isEmpty()) battDetails.append(" • ").append(voltText);

        float hz = Float.NaN;
        try {
            DisplayManager dm = (DisplayManager) getSystemService(DISPLAY_SERVICE);
            Display d = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
            if (d != null) hz = d.getRefreshRate();
        } catch (Exception ignored) {}



        String thermal = "N/A";
        int thermalIndex = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                if (pm != null) {
                    thermalIndex = pm.getCurrentThermalStatus();
                    String[] names = {"Normal", "Light", "Moderate", "Severe", "Critical", "Emergency", "Shutdown"};
                    thermal = names[Math.max(0, Math.min(thermalIndex, names.length - 1))];
                }
            } catch (Throwable ignored) {}
        }

        // Measure live TCP latency & jitter every 2 seconds
        if (pingTick % 2 == 0) {
            int newPing = NetworkGovernor.measureDiagnosticsPing(150);
            if (newPing >= 0) {
                if (pingMs >= 0) {
                    pingJitterMs = Math.abs(newPing - pingMs);
                }
                prevPingMs = pingMs;
                pingMs = newPing;
            } else {
                pingMs = -1;
            }
        }
        pingTick++;

        String pingRating = "Offline";
        if (pingMs >= 0) {
            if (pingMs < 45) pingRating = "EXCELLENT";
            else if (pingMs < 80) pingRating = "GOOD";
            else if (pingMs < 120) pingRating = "FAIR";
            else pingRating = "LAG";
        }
        String pingText = pingMs >= 0
                ? String.format(Locale.US, "%d ms (±%dms • %s)", pingMs, pingJitterMs, pingRating)
                : "Offline";

        GameFpsInfo gameInfo = readSurfaceFlingerGameFps();
        boolean isElevated = PrivilegeManager.getInstance(this).isElevated();
        boolean hasTrueGameFps = isElevated && gameInfo.isActive && gameInfo.fps > 0;
        int activeFps = hasTrueGameFps ? gameInfo.fps : -1;
        int displayHz = (int) Math.round(hz > 0 ? hz : 120);
        String fpsText = hasTrueGameFps ? Integer.toString(activeFps) : "--";
        String fpsMetricLabel = hasTrueGameFps ? "GAME FPS   " : "DISPLAY HZ ";
        String displayHzStr = hz > 0 ? String.format(Locale.US, "%.1f Hz", hz) : "120.0 Hz";

        float cpuT = gameInfo.cpuTemp;
        float gpuT = gameInfo.gpuTemp;
        snap.cpuTempC = cpuT;
        snap.gpuTempC = gpuT;

        String cpuTemp = Float.isFinite(cpuT) && cpuT > 0
                ? String.format(Locale.US, "%.1f °C", cpuT) : "N/A";
        String gpuTemp = Float.isFinite(gpuT) && gpuT > 0
                ? String.format(Locale.US, "%.1f °C", gpuT) : "N/A";
        if (gameInfo.isActive) {
            lastActiveGame = gameInfo.game;
            if (lastActivePkg != null && !lastActivePkg.isEmpty()) {
                GameExitStateRestorer.getInstance().onGameSessionStarted(this, lastActivePkg, false);
            }
        }

        // Feature 1: Multi-Zone Predictive Thermal Guardian & Early Throttle Alert
        // MT6878 Dimensity 7300 throttling thresholds:
        // CPU/GPU 70.0°C - 74.9°C: Early throttle danger zone (scheduler begins stepping down clocks)
        // CPU/GPU >= 75.0°C: Active critical throttling
        // Battery >= 43.0°C: Chassis overheat
        boolean isCpuEarlyRisk = (Float.isFinite(cpuT) && cpuT >= 70.0f);
        boolean isGpuEarlyRisk = (Float.isFinite(gpuT) && gpuT >= 70.0f);
        boolean isCpuCritical = (Float.isFinite(cpuT) && cpuT >= 75.0f);
        boolean isGpuCritical = (Float.isFinite(gpuT) && gpuT >= 75.0f);
        boolean isBattOverheat = (batteryTempTenths >= 430);
        boolean isBattWarm = (batteryTempTenths >= 400);

        snap.isThermalOverheat = (isCpuCritical || isGpuCritical || isBattOverheat || thermalIndex >= 4);
        snap.isEarlyThrottleRisk = (isCpuEarlyRisk || isGpuEarlyRisk || isBattWarm || (thermalIndex >= 2 && thermalIndex < 4));

        if (snap.isThermalOverheat) {
            snap.statusColor = 0xFFFF1744; // Severe Red
            if (isCpuCritical) {
                snap.throttleWarningMsg = String.format(Locale.US, "[CRITICAL THROTTLE] CPU %.1f°C • Tap [FSR]", cpuT);
            } else if (isGpuCritical) {
                snap.throttleWarningMsg = String.format(Locale.US, "[CRITICAL THROTTLE] GPU %.1f°C • Tap [FSR]", gpuT);
            } else if (isBattOverheat) {
                snap.throttleWarningMsg = String.format(Locale.US, "[CHASSIS OVERHEAT] %.1f°C", tempC);
            } else {
                snap.throttleWarningMsg = "[CRITICAL THERMAL THROTTLE]";
            }
        } else if (snap.isEarlyThrottleRisk) {
            snap.statusColor = 0xFFFF9100; // Early Throttle Risk Warning (Amber)
            if (isCpuEarlyRisk) {
                snap.throttleWarningMsg = String.format(Locale.US, "[THROTTLE RISK] CPU %.1f°C • Tap [FSR] to cool", cpuT);
            } else if (isGpuEarlyRisk) {
                snap.throttleWarningMsg = String.format(Locale.US, "[THROTTLE RISK] GPU %.1f°C • Tap [FSR] to cool", gpuT);
            } else if (isBattWarm) {
                snap.throttleWarningMsg = String.format(Locale.US, "[WARM CHASSIS] %.1f°C", tempC);
            } else {
                snap.throttleWarningMsg = "[THERMAL ELEVATED]";
            }
        } else {
            snap.statusColor = 0xFF00E676; // Cool Green
            snap.throttleWarningMsg = null;
        }

        // Query extended engine metrics for 1% Low and Power wattage
        com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine.LiveMetrics engineMetrics =
                com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine.getInstance(this).getLatestMetrics();
        int onePctLowFps = (engineMetrics != null && engineMetrics.fps1PercentLow > 0) ? engineMetrics.fps1PercentLow : -1;
        float powerWatts = (engineMetrics != null && engineMetrics.powerWatts > 0f) ? engineMetrics.powerWatts : 0f;

        String onePctLowText = onePctLowFps > 0 ? onePctLowFps + " FPS" : "N/A";
        String powerText = powerWatts > 0f ? String.format(Locale.US, "%.2f W", powerWatts) : "";

        String fpsHeader = hasTrueGameFps
                ? (fpsMetricLabel + fpsText + (onePctLowFps > 0 ? " (1% LOW: " + onePctLowText + ")" : "") + "\nDISPLAY    " + displayHzStr + "\n")
                : ("DISPLAY    " + displayHzStr + "  (NO GAME FPS)\n");
        String gpu = gameInfo.isActive ? gameInfo.gpuLoad : "N/A";
        if (gameInfo.isActive && !"N/A".equals(gameInfo.cpuLoad)) cpu = gameInfo.cpuLoad;

        SharedPreferences mini = getSharedPreferences(PREFS, MODE_PRIVATE);
        StringBuilder strip = new StringBuilder(hasTrueGameFps ? ("FPS " + fpsText) : (displayHz + "Hz"))
                .append("   CPU ").append(cpu).append("   GPU ").append(gpu);
        if (mini.getBoolean("mini_extra_0", false) && hasTrueGameFps) strip.append("   ").append(displayHzStr);
        if (mini.getBoolean("mini_extra_1", false)) strip.append("   Battery ").append(tempText);
        if (mini.getBoolean("mini_extra_2", false)) strip.append("   Charge ").append(levelText);
        if (mini.getBoolean("mini_extra_3", false)) strip.append("   RAM ").append(ramPct).append("%");
        if (mini.getBoolean("mini_extra_4", false)) strip.append("   CPU temp ").append(cpuTemp);
        if (mini.getBoolean("mini_extra_5", false)) strip.append("   GPU temp ").append(gpuTemp);
        snap.miniText = strip.toString().replaceAll("(?<! ) (?! )", "\u00a0");
        snap.activeFps = activeFps;
        snap.hasTrueFps = hasTrueGameFps;
        snap.displayHz = displayHz;

        // Auto-Session Recording for Recognized Esports Games
        boolean isEsports = isEsportsGame(gameInfo.game);
        if (hasTrueGameFps && isEsports) {
            if (!BenchmarkEngine.isRecording()) {
                try {
                    com.rk.lavadashboard.telemetry.data.GameSessionRecorder.getInstance(this).startSession(this, gameInfo.game, tempC, batteryLevel);
                } catch (Throwable ignored) {}
                BenchmarkEngine.startSession(gameInfo.game, tempC, batteryLevel, reportCard -> {
                    mainHandler.post(() -> showBenchmarkReportDialog(reportCard));
                });
                mainHandler.post(() -> Toast.makeText(this, "Match Session Auto-Recording: " + gameInfo.game, Toast.LENGTH_SHORT).show());
            }
        }

        if (BenchmarkEngine.isRecording()) {
            if (hasTrueGameFps) {
                BenchmarkEngine.recordSample(this, activeFps, tempC, batteryLevel);
                try {
                    com.rk.lavadashboard.telemetry.data.GameSessionRecorder.getInstance(this).recordSample(this, activeFps, tempC, batteryLevel);
                } catch (Throwable ignored) {}
            }
            if (!gameInfo.isActive || !isEsports) {
                outOfGameSeconds++;
                if (outOfGameSeconds >= 6) { // 6 consecutive seconds out of game
                    outOfGameSeconds = 0;
                    BenchmarkEngine.stopAndGenerateReport(this, tempC, batteryLevel);
                    try {
                        com.rk.lavadashboard.telemetry.data.GameSessionRecorder.getInstance(this).stopSession(this, tempC, batteryLevel);
                    } catch (Throwable ignored) {}
                    mainHandler.post(() -> Toast.makeText(this, "Match Ended! Session Report Saved.", Toast.LENGTH_LONG).show());
                }
            } else {
                outOfGameSeconds = 0;
            }
        }

        String gpuModel = getGpuModelName();
        String thermalLine = "CPU " + cpuTemp + "   GPU " + gpuTemp + " · BATT " + tempText + " (" + thermal + ")";
        String powerLine = !powerText.isEmpty() ? "POWER      " + powerText + "\n" : "";
        String guardianLine = snap.throttleWarningMsg != null
                ? "GUARDIAN   " + snap.throttleWarningMsg + "\n"
                : "";

        snap.fullText = fpsHeader + "GPU LOAD   " + gpu + "\n"
                + String.format(Locale.US,
                "CPU LOAD   %s\n"
                + "RAM USED   %d / %d MB (%d%%)\n"
                + "BATTERY    %s\n"
                + "%s"
                + "%s"
                + "DNS TCP   %s\n"
                + "THERMAL    %s\n"
                + "GPU CHIP   %s",
                cpu, usedMb, totalMb, ramPct, battDetails.toString(), powerLine, guardianLine, pingText, thermalLine, gpuModel);

        return snap;
    }

    private boolean isEsportsGame(String gameName) {
        if (gameName == null || gameName.isEmpty()) return false;
        String lower = gameName.toLowerCase(Locale.US);
        if (lower.contains("launcher") || lower.contains("settings") || lower.contains("system")
                || lower.contains("chrome") || lower.contains("intent") || lower.contains("spacedesk")
                || lower.contains("whatsapp") || lower.contains("active game") || lower.contains("in-game")) {
            return false;
        }
        return lower.contains("gangstar") || lower.contains("mirage") || lower.contains("cod")
                || lower.contains("callofduty") || lower.contains("delta") || lower.contains("free fire")
                || lower.contains("pubg") || lower.contains("new state") || lower.contains("legends")
                || lower.contains("winlator") || lower.contains("moonlight") || lower.contains("genshin");
    }

    private String cachedGpuName = null;

    private String getGpuModelName() {
        if (cachedGpuName != null) return cachedGpuName;
        try {
            javax.microedition.khronos.egl.EGL10 egl = (javax.microedition.khronos.egl.EGL10) javax.microedition.khronos.egl.EGLContext.getEGL();
            javax.microedition.khronos.egl.EGLDisplay dpy = egl.eglGetDisplay(javax.microedition.khronos.egl.EGL10.EGL_DEFAULT_DISPLAY);
            egl.eglInitialize(dpy, new int[2]);
            int[] confAttr = {
                    javax.microedition.khronos.egl.EGL10.EGL_RENDERABLE_TYPE, 4,
                    javax.microedition.khronos.egl.EGL10.EGL_NONE
            };
            javax.microedition.khronos.egl.EGLConfig[] configs = new javax.microedition.khronos.egl.EGLConfig[1];
            int[] numConfigs = new int[1];
            egl.eglChooseConfig(dpy, confAttr, configs, 1, numConfigs);
            int[] ctxAttr = { 0x3098, 2, javax.microedition.khronos.egl.EGL10.EGL_NONE };
            javax.microedition.khronos.egl.EGLContext ctx = egl.eglCreateContext(dpy, configs[0], javax.microedition.khronos.egl.EGL10.EGL_NO_CONTEXT, ctxAttr);
            int[] surfAttr = { javax.microedition.khronos.egl.EGL10.EGL_WIDTH, 1, javax.microedition.khronos.egl.EGL10.EGL_HEIGHT, 1, javax.microedition.khronos.egl.EGL10.EGL_NONE };
            javax.microedition.khronos.egl.EGLSurface surf = egl.eglCreatePbufferSurface(dpy, configs[0], surfAttr);
            egl.eglMakeCurrent(dpy, surf, surf, ctx);
            String renderer = android.opengl.GLES20.glGetString(android.opengl.GLES20.GL_RENDERER);
            egl.eglMakeCurrent(dpy, javax.microedition.khronos.egl.EGL10.EGL_NO_SURFACE, javax.microedition.khronos.egl.EGL10.EGL_NO_SURFACE, javax.microedition.khronos.egl.EGL10.EGL_NO_CONTEXT);
            egl.eglDestroySurface(dpy, surf);
            egl.eglDestroyContext(dpy, ctx);
            egl.eglTerminate(dpy);
            if (renderer != null && !renderer.trim().isEmpty()) {
                cachedGpuName = renderer.trim();
                return cachedGpuName;
            }
        } catch (Throwable ignored) {}

        cachedGpuName = "N/A";
        return cachedGpuName;
    }

    private void updateOverlayVisibility() {
        if (overlay != null) {
            overlay.setVisibility(View.VISIBLE);
        }
    }

    private static class GameFpsInfo {
        int fps = -1;
        String game = "In-Game";
        String cpuLoad = "N/A", gpuLoad = "N/A";
        float cpuTemp = -1f;
        float gpuTemp = -1f;
        boolean isActive = false;
    }

    private GameFpsInfo readSurfaceFlingerGameFps() {
        GameFpsInfo info = new GameFpsInfo();

        try {
            com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine engine =
                    com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine.getInstance(this);
            com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine.LiveMetrics m = engine.sampleMetrics();
            if (m != null) {
                if (m.fps > 0) info.fps = m.fps;
                if (m.cpuTempC > 0) info.cpuTemp = m.cpuTempC;
                if (m.gpuTempC > 0) info.gpuTemp = m.gpuTempC;
                if (m.cpuLoadPct >= 0 && m.cpuLoadPct <= 100) info.cpuLoad = m.cpuLoadPct + "%";
                if (m.gpuLoadPct >= 0 && m.gpuLoadPct <= 100) info.gpuLoad = m.gpuLoadPct + "%";
                if (m.activeGamePkg != null && !m.activeGamePkg.isEmpty()) {
                    info.game = cleanGameName(m.activeGamePkg);
                    int slash = m.activeGamePkg.indexOf('/');
                    lastActivePkg = slash > 0 ? m.activeGamePkg.substring(0, slash) : m.activeGamePkg;
                }
                info.isActive = isKnownGame(m.activeGamePkg);
                return info;
            }
        } catch (Throwable ignored) {}

        return info;
    }

    private boolean isKnownGame(String pkg) {
        if (pkg == null) return false;
        String lower = pkg.toLowerCase(Locale.US);
        int slash = lower.indexOf('/');
        String cleanPkg = slash > 0 ? lower.substring(0, slash) : lower;
        try {
            if (com.rk.lavadashboard.gameprofile.GameProfileCatalog.loadCatalog(this).containsKey(cleanPkg)) {
                return true;
            }
        } catch (Throwable ignored) {}
        return cleanPkg.contains("callofduty") || cleanPkg.contains("dfm") || cleanPkg.contains("gst")
                || cleanPkg.contains("mobile.legends") || cleanPkg.contains("ffi") || cleanPkg.contains("limelight")
                || cleanPkg.contains("minecraft") || cleanPkg.contains("pubg") || cleanPkg.contains("freefire");
    }

    private String cleanGameName(String pkgOrActivity) {
        if (pkgOrActivity == null || pkgOrActivity.isEmpty() || "None".equals(pkgOrActivity)) {
            return "Active Game";
        }
        int slash = pkgOrActivity.indexOf('/');
        String pkg = slash > 0 ? pkgOrActivity.substring(0, slash) : pkgOrActivity;

        // Known top esports titles
        if (pkg.contains("dfm") || pkg.contains("deltaforce") || pkg.contains("proxima")) return "Delta Force";
        if (pkg.contains("levelinfinite.gst") || pkg.contains("gangstar") || pkg.contains("mirage")) return "Gangstar Mirage City";
        if (pkg.contains("callofduty") || pkg.contains("cod") || pkg.contains("activision")) return "COD: Mobile";
        if (pkg.contains("garena.game.ffi") || pkg.contains("freefire")) return "Free Fire";
        if (pkg.contains("freefiremax") || pkg.contains("dts.freefiremax")) return "Free Fire MAX";
        if (pkg.contains("newstate")) return "NEW STATE";
        if (pkg.contains("pubg") || pkg.contains("imobile") || pkg.contains("tencent.ig")) return "BGMI / PUBG";
        if (pkg.contains("mobile.legends")) return "Mobile Legends";
        if (pkg.contains("winlator")) return "Winlator PC";
        if (pkg.contains("limelight")) return "Moonlight";
        if (pkg.contains("GenshinImpact")) return "Genshin Impact";
        if (pkg.contains("spacedesk")) return "Spacedesk USB";

        int dot = pkg.lastIndexOf('.');
        if (dot >= 0 && dot < pkg.length() - 1) {
            String shortName = pkg.substring(dot + 1);
            if (shortName.length() > 1) {
                return Character.toUpperCase(shortName.charAt(0)) + shortName.substring(1);
            }
        }
        return pkg;
    }

    private int measurePingMs() {
        long start = System.nanoTime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("1.1.1.1", 53), 750);
            return (int) ((System.nanoTime() - start) / 1_000_000L);
        } catch (Exception e) {
            try (Socket s2 = new Socket()) {
                long s2Start = System.nanoTime();
                s2.connect(new InetSocketAddress("8.8.8.8", 53), 750);
                return (int) ((System.nanoTime() - s2Start) / 1_000_000L);
            } catch (Exception ignored) {
                return -1;
            }
        }
    }

    private String readCpuLoad() {
        String line = null;
        try (BufferedReader br = new BufferedReader(new FileReader("/proc/stat"))) {
            line = br.readLine();
        } catch (Exception ignored) {}

        if (line == null || !line.startsWith("cpu ")) {
            try {
                com.rk.lavadashboard.telemetry.privilege.PrivilegeManager pm =
                        com.rk.lavadashboard.telemetry.privilege.PrivilegeManager.getInstance(this);
                if (pm.isElevated()) {
                    String raw = pm.executeShellCommand("head -n 1 /proc/stat");
                    if (raw != null && raw.startsWith("cpu ")) line = raw.trim();
                }
            } catch (Exception ignored) {}
        }

        if (line != null && line.startsWith("cpu ")) {
            try {
                String[] p = line.trim().split("\\s+");
                long total = 0;
                for (int i = 1; i < Math.min(p.length, 9); i++) total += Long.parseLong(p[i]);
                long idle = Long.parseLong(p[4]) + (p.length > 5 ? Long.parseLong(p[5]) : 0);
                if (previousTotal < 0) {
                    previousTotal = total;
                    previousIdle = idle;
                    return "sampling…";
                }
                long dt = total - previousTotal;
                long di = idle - previousIdle;
                previousTotal = total;
                previousIdle = idle;
                if (dt > 0) {
                    int pct = (int) Math.round(100.0 * (dt - di) / dt);
                    return Math.max(0, Math.min(100, pct)) + "%";
                }
            } catch (Exception ignored) {}
        }
        return "N/A";
    }

    private void stopOverlay() {
        isRunning = false;
        isTouchLocked = false;
        hideCrosshair();
        hideNotes();
        hideBrowser();

        if (bgHandler != null) {
            bgHandler.removeCallbacks(refreshTask);
        }
        if (overlay != null) {
            try {
                windowManager.removeView(overlay);
            } catch (Exception ignored) {}
            overlay = null;
            panel = null;
            edgeHandleView = null;
            edgeHandleChevron = null;
            edgeHandleFpsText = null;
            edgeHandleStatusDot = null;
            metricsView = null;
            headerText = null;
            statusDot = null;
            footerControls = null;
            btnMode = null;
            btnFsr = null;
            btnFpsgo = null;
            btnAim = null;
            btnNotes = null;
            btnWeb = null;
            btnDnd = null;
            btnSteps = null;
            btnDpi = null;
            btnBench = null;
            btnSnap = null;
            btnBoost = null;
            btnLock = null;
            btnClose = null;
        }
    }

    @Override
    public void onDestroy() {
        activeInstance = null;
        stopChoreographer();
        try {
            com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine.getInstance(this).release();
        } catch (Exception ignored) {}
        stopOverlay();
        if (receiverRegistered) {
            try {
                unregisterReceiver(batteryReceiver);
            } catch (Exception ignored) {}
            receiverRegistered = false;
        }
        if (blockerReceiverRegistered) {
            try {
                unregisterReceiver(blockerReceiver);
            } catch (Exception ignored) {}
            blockerReceiverRegistered = false;
        }
        // Phase 6B: Force system state restoration on service destruction if session was active
        try {
            GameExitStateRestorer.getInstance().restoreSystemState(this, true);
        } catch (Throwable ignored) {}

        if (bgThread != null) {
            bgThread.quitSafely();
            bgThread = null;
            bgHandler = null;
        }
        if (dualWingCockpitView != null && windowManager != null) {
            try {
                windowManager.removeView(dualWingCockpitView);
            } catch (Exception ignored) {}
            dualWingCockpitView = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
