package com.rk.lavadashboard;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int REQ_NOTIF = 101;
    private static final String PREFS = "lava_hud_prefs";
    private static final String KEY_AUTO_GAMES = "auto_launch_games";

    private final String[] DEFAULT_KNOWN_GAMES = {
            "com.proxima.dfm",                     // Delta Force Mobile
            "com.levelinfinite.gst",              // Gangstar Mirage City
            "com.activision.callofduty.shooter",  // Call of Duty Mobile
            "com.garena.game.ffi",                // Free Fire
            "com.dts.freefiremax",                // Free Fire MAX
            "com.mobile.legends",                 // Mobile Legends: Bang Bang
            "com.pubg.newstate",                  // PUBG: New State
            "com.tencent.ig",                     // PUBG Mobile Global
            "com.pubg.imobile",                   // BGMI
            "com.winlator.banner",                // Winlator PC Emulator
            "com.limelight"                       // Moonlight Game Streaming
    };

    private TextView badgeOverlay;
    private TextView badgeNotif;
    private TextView badgeBattery;
    private TextView badgeService;
    private TextView badgeGpuDaemon;
    private TextView badgeCrosshair;
    private TextView badgePerfMode;
    private TextView badgeTabletFov;
    private TextView badgeTouchBoost;

    // Hardware Thermals Badges
    private TextView badgeThermalCpu;
    private TextView badgeThermalGpu;
    private TextView badgeThermalBatt;
    private TextView badgeThermalRisk;

    // Notification Shield Badges & Buttons
    private TextView badgeNotifAccess;
    private TextView badgeNotifShield;
    private TextView badgeNotifMode;
    private TextView badgeNotifCount;
    private TextView badgeNotifAccessPerm;

    private Button btnGrantNotifAccess;
    private Button btnToggleShield;
    private Button btnSelectApps;
    private Button btnToggleMode;
    private Button btnToggleOnlyGaming;
    private Button btnViewBlockedLog;

    private Button btnToggleService;
    private Button btnTouchLock;
    private Button btnToggleCrosshair;
    private Button btnCustomizeCrosshair;
    private Button btnToggleNotes;
    private Button btnToggleBrowser;
    private Button btnTabletFov;
    private Button btnTouchBoost;
    private Button btnViewBenchmark;

    // Network Booster Badges & Buttons
    private TextView badgeNetBoost;
    private TextView badgeNetDns;
    private TextView badgeNetPing;
    private Button btnToggleNetBoost;
    private Button btnSelectDns;
    private Button btnTestPing;

    // Privilege Engine & Hardware Readiness Badges & Card
    private TextView badgePrivilegeTier;
    private TextView badgeSensorReadiness;
    private Button btnPrivilegePairing;
    private LinearLayout engineStatusCard;

    private LinearLayout gamesContainer;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setupStatusBar();
        PerformanceGovernor.init(this);
        NetworkGovernor.init(this);
        initAutoGamesDefaults();
        NotificationBlockerHelper.initDefaultsIfNeeded(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFF080C1E);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(24), dp(18), dp(24));
        scroll.addView(root);

        // Header Card with Game Turbo Ultra Branding & Credits
        LinearLayout headerCard = createCard(0xFF101728, 0xFF00E5FF, dp(1.5f));

        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setOrientation(LinearLayout.HORIZONTAL);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        brandRow.setPadding(0, 0, 0, dp(8));

        try {
            android.widget.ImageView logoImg = new android.widget.ImageView(this);
            logoImg.setImageResource(R.drawable.app_logo);
            logoImg.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            GradientDrawable logoBg = new GradientDrawable();
            logoBg.setColor(0xFF172033);
            logoBg.setCornerRadius(dp(14));
            logoBg.setStroke(dp(1.5f), 0xFF00E5FF);
            logoImg.setBackground(logoBg);
            logoImg.setClipToOutline(true);

            LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(52), dp(52));
            logoLp.setMargins(0, 0, dp(14), 0);
            brandRow.addView(logoImg, logoLp);
        } catch (Throwable ignored) {}

        LinearLayout brandTextCol = new LinearLayout(this);
        brandTextCol.setOrientation(LinearLayout.VERTICAL);

        TextView brandTag = new TextView(this);
        brandTag.setText("DEVELOPER: RK GAMERXTEC  •  XTECH TECHNOLOGIES");
        brandTag.setTextColor(0xFF00E5FF);
        brandTag.setTextSize(10.5f);
        brandTag.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        brandTextCol.addView(brandTag);

        TextView title = new TextView(this);
        title.setText("Game Turbo Ultra");
        title.setTextColor(Color.WHITE);
        title.setTextSize(21f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(2), 0, 0);
        brandTextCol.addView(title);

        brandRow.addView(brandTextCol, new LinearLayout.LayoutParams(0, -2, 1f));
        headerCard.addView(brandRow);

        TextView subtitle = new TextView(this);
        subtitle.setText("Gaming Profiles • Telemetry HUD • Game Auto-Launch • Esports Suite");
        subtitle.setTextColor(0xFF90A4AE);
        subtitle.setTextSize(12f);
        subtitle.setLineSpacing(dp(3), 1.0f);
        headerCard.addView(subtitle);

        // Legal Policy Quick Buttons Row in Header
        LinearLayout legalBar = new LinearLayout(this);
        legalBar.setOrientation(LinearLayout.HORIZONTAL);
        legalBar.setPadding(0, dp(12), 0, 0);

        Button btnTerms = createStyledButton(" Terms & Conditions", 0xFF172338, 0xFF00E5FF);
        btnTerms.setTextSize(11f);
        btnTerms.setOnClickListener(v -> LegalPolicyDialog.show(this, false));
        LinearLayout.LayoutParams lpTerms = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        lpTerms.setMargins(0, 0, dp(4), 0);
        legalBar.addView(btnTerms, lpTerms);

        Button btnPrivacy = createStyledButton(" Privacy Policy", 0xFF172338, 0xFFE040FB);
        btnPrivacy.setTextSize(11f);
        btnPrivacy.setOnClickListener(v -> LegalPolicyDialog.show(this, true));
        LinearLayout.LayoutParams lpPrivacy = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        lpPrivacy.setMargins(dp(4), 0, 0, 0);
        legalBar.addView(btnPrivacy, lpPrivacy);

        headerCard.addView(legalBar);

        // Game telemetry & Privilege Broker Status Card
        engineStatusCard = createCard(0xFF101728, 0xFF00E5FF, dp(1.5f));
        TextView engineTitle = createSectionTitle("Game telemetry");
        engineStatusCard.addView(engineTitle);

        TextView engineSubtitle = new TextView(this);
        engineSubtitle.setText("Measure game FPS, processor load and temperatures. Available readings depend on device access.");
        engineSubtitle.setTextColor(0xFF90A4AE);
        engineSubtitle.setTextSize(12);
        engineSubtitle.setPadding(0, 0, 0, dp(8));
        engineStatusCard.addView(engineSubtitle);

        badgePrivilegeTier = createStatusRow(engineStatusCard, "Telemetry Privilege Tier");
        badgeSensorReadiness = createStatusRow(engineStatusCard, "Telemetry samples");

        btnPrivilegePairing = createStyledButton("Connect telemetry", 0xFF172338, 0xFF00E5FF);
        btnPrivilegePairing.setOnClickListener(v -> showPrivilegeActivationDialog());
        engineStatusCard.addView(btnPrivilegePairing, buttonLayoutParams());

        engineStatusCard.setOnClickListener(v -> showPrivilegeActivationDialog());

        // Hardware Performance Modes Card
        LinearLayout perfCard = createCard(0xFF101728, 0xFFFF1744, dp(1.5f));
        TextView perfTitle = createSectionTitle("Performance profiles");
        perfCard.addView(perfTitle);

        badgePerfMode = createStatusRow(perfCard, "Active Hardware Profile");

        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(0, dp(8), 0, dp(4));

        Button btnTurbo = createStyledButton(" TURBO", 0xFF880E4F, 0xFFFF5252);
        btnTurbo.setTextSize(11.5f);
        btnTurbo.setOnClickListener(v -> {
            PerformanceGovernor.setMode(this, PerformanceGovernor.MODE_TURBO);
            updateDashboardState();
        });
        LinearLayout.LayoutParams lpTurbo = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        lpTurbo.setMargins(0, 0, dp(4), 0);
        modeRow.addView(btnTurbo, lpTurbo);

        Button btnBal = createStyledButton(" BALANCED", 0xFF102A43, 0xFF00E5FF);
        btnBal.setTextSize(11.5f);
        btnBal.setOnClickListener(v -> {
            PerformanceGovernor.setMode(this, PerformanceGovernor.MODE_BALANCED);
            updateDashboardState();
        });
        LinearLayout.LayoutParams lpBal = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        lpBal.setMargins(dp(4), 0, dp(4), 0);
        modeRow.addView(btnBal, lpBal);

        Button btnEco = createStyledButton(" ECO (60Hz)", 0xFF003820, 0xFF00E676);
        btnEco.setTextSize(11.5f);
        btnEco.setOnClickListener(v -> {
            PerformanceGovernor.setMode(this, PerformanceGovernor.MODE_ECO);
            updateDashboardState();
        });
        LinearLayout.LayoutParams lpEco = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        lpEco.setMargins(dp(4), 0, 0, 0);
        modeRow.addView(btnEco, lpEco);

        perfCard.addView(modeRow);

        // Hardware Thermals & Cooling Status Card
        LinearLayout thermalCard = createCard(0xFF101728, 0xFFFF9100, dp(1.5f));
        TextView thermalTitle = createSectionTitle("Hardware thermals & cooling");
        thermalCard.addView(thermalTitle);

        TextView thermalSub = new TextView(this);
        thermalSub.setText("Live temperature sensors for Dimensity 7300 CPU, Mali GPU, Battery & System Casing.");
        thermalSub.setTextColor(0xFF90A4AE);
        thermalSub.setTextSize(12);
        thermalSub.setPadding(0, 0, 0, dp(8));
        thermalCard.addView(thermalSub);

        badgeThermalCpu = createStatusRow(thermalCard, "CPU Cluster Thermal");
        badgeThermalGpu = createStatusRow(thermalCard, "Mali GPU Thermal");
        badgeThermalBatt = createStatusRow(thermalCard, "Battery Temperature");
        badgeThermalRisk = createStatusRow(thermalCard, "Thermal Throttling State");

        Button btnViewThermalGraphs = createStyledButton("VIEW THERMAL CURVE GRAPHS & HISTORY", 0xFF172338, 0xFFFF9100);
        btnViewThermalGraphs.setOnClickListener(v -> {
            Intent intent = new Intent(this, com.rk.lavadashboard.telemetry.ui.SessionAnalyticsActivity.class);
            startActivity(intent);
        });
        thermalCard.addView(btnViewThermalGraphs, buttonLayoutParams());

        // My Games & Auto-Launch Card
        LinearLayout myGamesCard = createCard(0xFF101728, 0xFF00E676, dp(1.5f));
        TextView gamesTitle = createSectionTitle("Game library");
        myGamesCard.addView(gamesTitle);

        TextView gamesSubtitle = new TextView(this);
        gamesSubtitle.setText("Choose a game to launch or manage its overlay.");
        gamesSubtitle.setTextColor(0xFF90A4AE);
        gamesSubtitle.setTextSize(12);
        gamesSubtitle.setPadding(0, 0, 0, dp(10));
        myGamesCard.addView(gamesSubtitle);

        gamesContainer = new LinearLayout(this);
        gamesContainer.setOrientation(LinearLayout.VERTICAL);
        myGamesCard.addView(gamesContainer);

        Button btnAddCustomGame = createStyledButton(" ADD ANY INSTALLED GAME / APP", 0xFF172338, 0xFF00E676);
        btnAddCustomGame.setOnClickListener(v -> showAddGameDialog());
        myGamesCard.addView(btnAddCustomGame, buttonLayoutParams());


        // Advanced Gaming Suite & Tools Card
        LinearLayout suiteCard = createCard(0xFF101728, 0xFF00E5FF, dp(1.5f));
        TextView suiteTitle = createSectionTitle("Game controls");
        suiteCard.addView(suiteTitle);

        badgeTabletFov = createStatusRow(suiteCard, "Tablet Wide FOV");
        badgeTouchBoost = createStatusRow(suiteCard, "Esports Touch Latency");

        btnTabletFov = createStyledButton("SWITCH TO WIDE TABLET FOV (480 DPI)", 0xFF172338, 0xFF80CBC4);
        btnTabletFov.setOnClickListener(v -> {
            PerformanceGovernor.toggleTabletFov(this);
            updateDashboardState();
        });
        suiteCard.addView(btnTabletFov, buttonLayoutParams());

        btnTouchBoost = createStyledButton(" TOGGLE TOUCH BOOSTER (250ms INSTANT TAP)", 0xFF172338, 0xFFFF8A80);
        btnTouchBoost.setOnClickListener(v -> {
            PerformanceGovernor.toggleTouchBoost(this);
            updateDashboardState();
        });
        suiteCard.addView(btnTouchBoost, buttonLayoutParams());

        Button btnRamPurge = createStyledButton(" ONE-TAP SMART RAM PURGE (FREE CACHE)", 0xFF172338, 0xFFFFD54F);
        btnRamPurge.setOnClickListener(v -> PerformanceGovernor.purgeBackgroundRam(this));
        suiteCard.addView(btnRamPurge, buttonLayoutParams());

        Button btnSoundEq = createStyledButton(" SOUND EQUALIZER & FOOTSTEP ENHANCER", 0xFF172338, 0xFFCE93D8);
        btnSoundEq.setOnClickListener(v -> PerformanceGovernor.openAudioEqualizer(this));
        suiteCard.addView(btnSoundEq, buttonLayoutParams());

        Button btnAnalytics = createStyledButton("Session benchmarks and graphs", 0xFF00E5FF, 0xFF080C1E);
        btnAnalytics.setOnClickListener(v -> {
            Intent intent = new Intent(this, com.rk.lavadashboard.telemetry.ui.SessionAnalyticsActivity.class);
            startActivity(intent);
        });
        suiteCard.addView(btnAnalytics, buttonLayoutParams());

        btnViewBenchmark = createStyledButton(" VIEW GAME SESSION REPORT (AVG / MIN / MAX / STABILITY)", 0xFF172338, 0xFFFFB74D);
        btnViewBenchmark.setOnClickListener(v -> showLastBenchmarkDialog());
        suiteCard.addView(btnViewBenchmark, buttonLayoutParams());

        Button btnExportHistory = createStyledButton(" EXPORT MATCH HISTORY (CSV & LOG FILE)", 0xFF172338, 0xFF80D8FF);
        btnExportHistory.setOnClickListener(v -> showHistoryDialog());
        suiteCard.addView(btnExportHistory, buttonLayoutParams());

        Button btnClutchSnap = createStyledButton(" INSTANT CLUTCH SCREENSHOT TRIGGER", 0xFF172338, 0xFF40C4FF);
        btnClutchSnap.setOnClickListener(v -> PerformanceGovernor.takeInstantScreenshot(this));
        suiteCard.addView(btnClutchSnap, buttonLayoutParams());


        // Floating Overlays & In-Game Windows Card
        LinearLayout toolsCard = createCard(0xFF101728, 0xFFE040FB, dp(1.5f));
        TextView toolsTitle = createSectionTitle("IN-GAME FLOATING OVERLAYS");
        toolsCard.addView(toolsTitle);

        badgeCrosshair = createStatusRow(toolsCard, "Precision Aim Crosshair");

        btnToggleCrosshair = createStyledButton("TOGGLE CUSTOM CROSSHAIR", 0xFF172338, 0xFF00E676);
        btnToggleCrosshair.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Overlay permission required!", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!OverlayService.isRunning) {
                startServiceWithAction(OverlayService.ACTION_START);
                root.postDelayed(() -> startServiceWithAction(OverlayService.ACTION_TOGGLE_CROSSHAIR), 200);
            } else {
                startServiceWithAction(OverlayService.ACTION_TOGGLE_CROSSHAIR);
            }
            root.postDelayed(this::updateDashboardState, 250);
        });
        toolsCard.addView(btnToggleCrosshair, buttonLayoutParams());

        btnCustomizeCrosshair = createStyledButton("Customize Crosshair (Shape & Color)", 0xFF172338, 0xFF80CBC4);
        btnCustomizeCrosshair.setOnClickListener(v -> showCrosshairCustomizerDialog());
        toolsCard.addView(btnCustomizeCrosshair, buttonLayoutParams());

        btnToggleNotes = createStyledButton("TOGGLE FLOATING SCRATCHPAD / NOTES", 0xFF172338, 0xFF00E5FF);
        btnToggleNotes.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Overlay permission required!", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!OverlayService.isRunning) {
                startServiceWithAction(OverlayService.ACTION_START);
                root.postDelayed(() -> startServiceWithAction(OverlayService.ACTION_TOGGLE_NOTES), 200);
            } else {
                startServiceWithAction(OverlayService.ACTION_TOGGLE_NOTES);
            }
            root.postDelayed(this::updateDashboardState, 250);
        });
        toolsCard.addView(btnToggleNotes, buttonLayoutParams());

        btnToggleBrowser = createStyledButton("TOGGLE FLOATING WEB HELPER (BROWSER)", 0xFF172338, 0xFFE040FB);
        btnToggleBrowser.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Overlay permission required!", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!OverlayService.isRunning) {
                startServiceWithAction(OverlayService.ACTION_START);
                root.postDelayed(() -> startServiceWithAction(OverlayService.ACTION_TOGGLE_BROWSER), 200);
            } else {
                startServiceWithAction(OverlayService.ACTION_TOGGLE_BROWSER);
            }
            root.postDelayed(this::updateDashboardState, 250);
        });
        toolsCard.addView(btnToggleBrowser, buttonLayoutParams());

        // Scene-Parity MediaTek Tuner Card (clean-room port of Scene's on-device techniques)
        LinearLayout sceneCard = createCard(0xFF101728, 0xFF00E5FF, dp(1.5f));
        TextView sceneTitle = createSectionTitle("SCENE ENGINE — MEDIATEK TUNER");
        sceneCard.addView(sceneTitle);

        TextView sceneSub = new TextView(this);
        sceneSub.setText("PPM power policies, GED graphics boost, GPU frequency lock, sched_boost / EAS, zRAM & memory compaction, app freezer, FSTRIM and charge-current limits — reproduced from Scene's on-device techniques.");
        sceneSub.setTextColor(0xFF90A4AE);
        sceneSub.setTextSize(12);
        sceneSub.setPadding(0, 0, 0, dp(10));
        sceneCard.addView(sceneSub);

        Button btnScene = createStyledButton("Open MediaTek tuner", 0xFF172338, 0xFF00E5FF);
        btnScene.setOnClickListener(v -> startActivity(
                new Intent(MainActivity.this, com.rk.lavadashboard.scene.SceneControlActivity.class)));
        sceneCard.addView(btnScene, buttonLayoutParams());


        // Esports Network Booster & Ultra-Low Ping Latency Accelerator Card
        LinearLayout netCard = createCard(0xFF101728, 0xFF00E5FF, dp(1.5f));
        TextView netTitle = createSectionTitle("ESPORTS NETWORK & PING ACCELERATOR");
        netCard.addView(netTitle);

        TextView netSub = new TextView(this);
        netSub.setText("Locks high-performance Wi-Fi packets (WIFI_MODE_FULL_LOW_LATENCY), suppresses Wi-Fi scan packet throttle, keeps mobile data link warm for seamless failover, and activates ultra-fast gaming DNS for lowest ping & peak download speeds.");
        netSub.setTextColor(0xFF90A4AE);
        netSub.setTextSize(12);
        netSub.setPadding(0, 0, 0, dp(10));
        netCard.addView(netSub);

        badgeNetBoost = createStatusRow(netCard, "1. Latency Booster Status");
        badgeNetDns = createStatusRow(netCard, "2. Gaming DNS Optimization");
        badgeNetPing = createStatusRow(netCard, "3. Real-Time Ping Latency");

        btnToggleNetBoost = createStyledButton("ENABLE NETWORK BOOSTER (LOW PING)", 0xFF00C853, 0xFFFFFFFF);
        btnToggleNetBoost.setOnClickListener(v -> {
            boolean current = NetworkGovernor.isNetworkBoostEnabled(this);
            NetworkGovernor.setNetworkBoostEnabled(this, !current);
            Toast.makeText(this, !current ? " Network Booster: ACTIVE (Low Latency Mode)" : "Network Booster: DISABLED", Toast.LENGTH_SHORT).show();
            updateDashboardState();
        });
        netCard.addView(btnToggleNetBoost, buttonLayoutParams());

        btnSelectDns = createStyledButton("OPTIMIZE GAMING DNS (CLOUDFLARE / GOOGLE)", 0xFF172338, 0xFF00E5FF);
        btnSelectDns.setOnClickListener(v -> showDnsSelectorDialog());
        netCard.addView(btnSelectDns, buttonLayoutParams());

        btnTestPing = createStyledButton("TEST LIVE NETWORK PING & JITTER", 0xFF172338, 0xFF80CBC4);
        btnTestPing.setOnClickListener(v -> runInstantPingDiagnostics());
        netCard.addView(btnTestPing, buttonLayoutParams());


        // Esports Notification Shield (Game DND) Card
        LinearLayout notifShieldCard = createCard(0xFF101728, 0xFFE040FB, dp(1.5f));
        TextView notifTitle = createSectionTitle("ESPORTS NOTIFICATION SHIELD (GAME DND)");
        notifShieldCard.addView(notifTitle);

        TextView notifSub = new TextView(this);
        notifSub.setText("Silences notification heads-up banners, alerts and chimes while you are gaming so you never get interrupted during clutch matches! Select which apps to block.");
        notifSub.setTextColor(0xFF90A4AE);
        notifSub.setTextSize(12);
        notifSub.setPadding(0, 0, 0, dp(10));
        notifShieldCard.addView(notifSub);

        badgeNotifAccess = createStatusRow(notifShieldCard, "1. Notification Access Permission");
        badgeNotifShield = createStatusRow(notifShieldCard, "2. Notification Shield Status");
        badgeNotifMode = createStatusRow(notifShieldCard, "3. Interception Mode");
        badgeNotifCount = createStatusRow(notifShieldCard, "4. Notifications Silenced In-Game");

        btnToggleShield = createStyledButton("ENABLE NOTIFICATION SHIELD", 0xFF00C853, 0xFFFFFFFF);
        btnToggleShield.setOnClickListener(v -> {
            if (!NotificationBlockerHelper.isNotificationAccessGranted(this)) {
                Toast.makeText(this, "Please grant Notification Access first to enable blocking!", Toast.LENGTH_LONG).show();
                NotificationBlockerHelper.openNotificationAccessSettings(this);
                return;
            }
            NotificationBlockerHelper.toggleBlocker(this);
            updateDashboardState();
        });
        notifShieldCard.addView(btnToggleShield, buttonLayoutParams());

        btnSelectApps = createStyledButton("SELECT APPS TO BLOCK (CUSTOMIZE)", 0xFF172338, 0xFF00E5FF);
        btnSelectApps.setOnClickListener(v -> {
            AppSelectorDialog.show(this, count -> updateDashboardState());
        });
        notifShieldCard.addView(btnSelectApps, buttonLayoutParams());

        btnToggleMode = createStyledButton("MODE: BLOCK SELECTED APPS", 0xFF172338, 0xFF80CBC4);
        btnToggleMode.setOnClickListener(v -> {
            boolean current = NotificationBlockerHelper.isBlockAllApps(this);
            NotificationBlockerHelper.setBlockAllApps(this, !current);
            Toast.makeText(this, !current ? "Mode: Blocking ALL notifications during gaming" : "Mode: Blocking only SELECTED apps", Toast.LENGTH_SHORT).show();
            updateDashboardState();
        });
        notifShieldCard.addView(btnToggleMode, buttonLayoutParams());

        btnToggleOnlyGaming = createStyledButton("ACTIVE: ONLY WHILE GAMING", 0xFF172338, 0xFFCE93D8);
        btnToggleOnlyGaming.setOnClickListener(v -> {
            boolean current = NotificationBlockerHelper.isOnlyWhenGaming(this);
            NotificationBlockerHelper.setOnlyWhenGaming(this, !current);
            Toast.makeText(this, !current ? "Shield active ONLY while in games" : "Shield active ALWAYS", Toast.LENGTH_SHORT).show();
            updateDashboardState();
        });
        notifShieldCard.addView(btnToggleOnlyGaming, buttonLayoutParams());

        btnViewBlockedLog = createStyledButton("VIEW BLOCKED NOTIFICATIONS LOG", 0xFF172338, 0xFFFFB74D);
        btnViewBlockedLog.setOnClickListener(v -> {
            BlockedHistoryDialog.show(this, this::updateDashboardState);
        });
        notifShieldCard.addView(btnViewBlockedLog, buttonLayoutParams());


        // Permissions & System Readiness Checklist Card
        LinearLayout permCard = createCard(0xFF101728, 0xFF233042, dp(1));
        TextView permTitle = createSectionTitle("Device access");
        permCard.addView(permTitle);

        badgeOverlay = createStatusRow(permCard, "1. Floating Overlay Permission");
        badgeNotif = createStatusRow(permCard, "2. Foreground Notification (Android 13+)");
        badgeBattery = createStatusRow(permCard, "3. Unrestricted Battery Mode");
        badgeService = createStatusRow(permCard, "4. Overlay Engine Status");
        badgeGpuDaemon = createStatusRow(permCard, "5. FPS collector");
        badgeNotifAccessPerm = createStatusRow(permCard, "6. Notification Shield Access (Game DND)");

        // Permission Action Buttons Card
        LinearLayout actionsCard = createCard(0xFF101728, 0xFF233042, dp(1));
        TextView actTitle = createSectionTitle("SETUP & PERMISSION CONTROLS");
        actionsCard.addView(actTitle);

        btnGrantNotifAccess = createStyledButton("Grant Notification Shield Access (Game DND)", 0xFF172338, 0xFFE040FB);
        btnGrantNotifAccess.setOnClickListener(v -> {
            if (!NotificationBlockerHelper.isNotificationAccessGranted(this)) {
                NotificationBlockerHelper.openNotificationAccessSettings(this);
                Toast.makeText(this, "Enable 'Game Turbo Ultra' in Notification Access settings", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Notification Shield access is already granted!", Toast.LENGTH_SHORT).show();
            }
            updateDashboardState();
        });
        actionsCard.addView(btnGrantNotifAccess, buttonLayoutParams());

        Button btnOverlayPerm = createStyledButton("Grant Floating Overlay Permission", 0xFF172338, 0xFF00E5FF);
        btnOverlayPerm.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } else {
                Toast.makeText(this, "Overlay permission already granted!", Toast.LENGTH_SHORT).show();
            }
            updateDashboardState();
        });
        actionsCard.addView(btnOverlayPerm, buttonLayoutParams());

        Button btnNotifPerm = createStyledButton("Grant Notification Permission", 0xFF172338, 0xFF80CBC4);
        btnNotifPerm.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33) {
                if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
                } else {
                    Toast.makeText(this, "Notification permission already granted!", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(this, "Granted automatically on this Android version.", Toast.LENGTH_SHORT).show();
            }
            updateDashboardState();
        });
        actionsCard.addView(btnNotifPerm, buttonLayoutParams());

        Button btnBatteryPerm = createStyledButton("Disable Battery Optimization (Keep Alive)", 0xFF172338, 0xFFFFB74D);
        btnBatteryPerm.setOnClickListener(v -> requestIgnoreBatteryOptimizations());
        actionsCard.addView(btnBatteryPerm, buttonLayoutParams());

        Button btnAppSettings = createStyledButton("Open App Info (For Android 15 Restricted Toggle)", 0xFF172338, 0xFFB0BEC5);
        btnAppSettings.setOnClickListener(v -> {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        });
        actionsCard.addView(btnAppSettings, buttonLayoutParams());

        Button btnGpuSetup = createStyledButton("Connect the FPS collector", 0xFF172338, 0xFFE040FB);
        btnGpuSetup.setOnClickListener(v -> showGpuDaemonDialog());
        actionsCard.addView(btnGpuSetup, buttonLayoutParams());

        // Launch & Live HUD Controls Card
        LinearLayout hudCard = createCard(0xFF101728, 0xFF00E676, dp(1.5f));
        TextView hudTitle = createSectionTitle("Gaming HUD");
        hudCard.addView(hudTitle);

        btnToggleService = createStyledButton("START GAME TURBO OVERLAY", 0xFF00C853, 0xFFFFFFFF);
        btnToggleService.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Please grant Floating Overlay Permission first!", Toast.LENGTH_LONG).show();
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
                return;
            }
            if (OverlayService.isRunning) {
                stopService(new Intent(this, OverlayService.class));
            } else {
                requestNotificationPermissionSilently();
                Intent service = new Intent(this, OverlayService.class);
                service.setAction(OverlayService.ACTION_START);
                startForegroundService(service);
            }
            root.postDelayed(this::updateDashboardState, 250);
        });
        hudCard.addView(btnToggleService, buttonLayoutParams());

        btnTouchLock = createStyledButton("Toggle Ghost Touch-Through Mode (Pass Clicks to Game)", 0xFF172338, 0xFFE040FB);
        btnTouchLock.setOnClickListener(v -> {
            if (!OverlayService.isRunning) {
                Toast.makeText(this, "Start the overlay first!", Toast.LENGTH_SHORT).show();
                return;
            }
            startServiceWithAction(OverlayService.ACTION_TOGGLE_LOCK);
            root.postDelayed(this::updateDashboardState, 200);
        });
        hudCard.addView(btnTouchLock, buttonLayoutParams());

        Button configure = createStyledButton("Customize compact HUD", 0, Color.WHITE);
        configure.setOnClickListener(v -> {
            SharedPreferences settings = getSharedPreferences(OverlayService.PREFS, MODE_PRIVATE);
            String[] options = {"Display refresh rate", "Battery temperature", "Battery level", "RAM usage", "CPU temperature", "GPU temperature"};
            boolean[] checked = new boolean[options.length];
            for (int i = 0; i < checked.length; i++) checked[i] = settings.getBoolean("mini_extra_" + i, false);
            new AlertDialog.Builder(this).setTitle("Additional HUD metrics")
                    .setMultiChoiceItems(options, checked, (dialog, which, value) -> checked[which] = value)
                    .setNegativeButton("Cancel", null).setPositiveButton("Save", (dialog, which) -> {
                        SharedPreferences.Editor edit = settings.edit();
                        for (int i = 0; i < checked.length; i++) edit.putBoolean("mini_extra_" + i, checked[i]);
                        edit.apply();
                    }).show();
        });
        hudCard.addView(configure, buttonLayoutParams());


        // Developer & Corporate Legal Footer Card
        LinearLayout footerCard = createCard(0xFF0D121F, 0x4000E5FF, dp(1));
        footerCard.setGravity(Gravity.CENTER);

        TextView footerTitle = new TextView(this);
        footerTitle.setText("Game Turbo Ultra");
        footerTitle.setTextColor(Color.WHITE);
        footerTitle.setTextSize(14f);
        footerTitle.setTypeface(Typeface.DEFAULT_BOLD);
        footerTitle.setGravity(Gravity.CENTER);
        footerCard.addView(footerTitle);

        TextView footerDev = new TextView(this);
        footerDev.setText("Developed by RK GamerXtec • Xtech Technologies");
        footerDev.setTextColor(0xFF00E5FF);
        footerDev.setTextSize(11.5f);
        footerDev.setGravity(Gravity.CENTER);
        footerDev.setPadding(0, dp(2), 0, dp(8));
        footerCard.addView(footerDev);

        LinearLayout footerLegalBar = new LinearLayout(this);
        footerLegalBar.setOrientation(LinearLayout.HORIZONTAL);

        Button btnFooterTerms = createStyledButton("Terms & Conditions", 0xFF172338, 0xFF80CBC4);
        btnFooterTerms.setTextSize(10.5f);
        btnFooterTerms.setOnClickListener(v -> LegalPolicyDialog.show(this, false));
        LinearLayout.LayoutParams lpFT = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        lpFT.setMargins(0, 0, dp(4), 0);
        footerLegalBar.addView(btnFooterTerms, lpFT);

        Button btnFooterPrivacy = createStyledButton("Privacy Policy", 0xFF172338, 0xFFCE93D8);
        btnFooterPrivacy.setTextSize(10.5f);
        btnFooterPrivacy.setOnClickListener(v -> LegalPolicyDialog.show(this, true));
        LinearLayout.LayoutParams lpFP = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        lpFP.setMargins(dp(4), 0, 0, 0);
        footerLegalBar.addView(btnFooterPrivacy, lpFP);

        footerCard.addView(footerLegalBar);


        root.addView(headerCard, cardLayoutParams());
        headerCard.removeView(legalBar);
        headerCard.removeView(subtitle);
        root.addView(engineStatusCard, cardLayoutParams());
        LinearLayout nav = new LinearLayout(this);
        root.addView(nav, cardLayoutParams());
        View[][] pages = {{myGamesCard, hudCard}, {perfCard, thermalCard, netCard, suiteCard, toolsCard, sceneCard, notifShieldCard},
                {permCard, actionsCard, footerCard}};
        for (View[] page : pages) for (View card : page) root.addView(card, cardLayoutParams());
        String[] labels = {"Play", "Tools", "Setup"};
        for (int i = 0; i < pages.length; i++) {
            final int index = i;
            Button tab = createStyledButton(labels[i], 0, Color.WHITE);
            nav.addView(tab, new LinearLayout.LayoutParams(0, -2, 1));
            tab.setOnClickListener(v -> {
                for (int j = 0; j < pages.length; j++) {
                    boolean active = index == j;
                    nav.getChildAt(j).setSelected(active);
                    ((Button) nav.getChildAt(j)).setTextColor(active ? 0xFF80E6C0 : 0xFFB8C5CB);
                    for (View card : pages[j]) {
                        card.animate().cancel();
                        card.setVisibility(active ? View.VISIBLE : View.GONE);
                        if (active && android.animation.ValueAnimator.areAnimatorsEnabled()) {
                            card.setAlpha(0.65f);
                            card.animate().alpha(1f).setDuration(160).start();
                        }
                    }
                }
                scroll.scrollTo(0, 0);
            });
        }
        nav.getChildAt(0).performClick();
        scroll.setFitsSystemWindows(true);
        setContentView(scroll);
    }

    private void initAutoGamesDefaults() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        Set<String> saved = prefs.getStringSet(KEY_AUTO_GAMES, null);
        if (saved == null) {
            Set<String> defaults = new HashSet<>();
            PackageManager pm = getPackageManager();
            for (String pkg : DEFAULT_KNOWN_GAMES) {
                try {
                    pm.getPackageInfo(pkg, 0);
                    defaults.add(pkg);
                } catch (Exception ignored) {}
            }
            prefs.edit().putStringSet(KEY_AUTO_GAMES, defaults).apply();
            PerformanceGovernor.syncAutoGames(defaults);
        } else {
            PerformanceGovernor.syncAutoGames(saved);
        }
    }

    private void populateGamesList() {
        if (gamesContainer == null) return;
        gamesContainer.removeAllViews();

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        Set<String> autoGames = new HashSet<>(prefs.getStringSet(KEY_AUTO_GAMES, new HashSet<>()));
        PackageManager pm = getPackageManager();

        // Collect all candidate games
        Set<String> candidatePackages = new HashSet<>(autoGames);
        for (String pkg : DEFAULT_KNOWN_GAMES) {
            try {
                pm.getPackageInfo(pkg, 0);
                candidatePackages.add(pkg);
            } catch (Exception ignored) {}
        }

        if (candidatePackages.isEmpty()) {
            TextView emptyTv = new TextView(this);
            emptyTv.setText("No games detected yet. Tap 'ADD ANY INSTALLED GAME' below to select your games!");
            emptyTv.setTextColor(0xFF78909C);
            emptyTv.setTextSize(12);
            emptyTv.setPadding(0, dp(4), 0, dp(8));
            gamesContainer.addView(emptyTv);
            return;
        }

        List<String> sortedList = new ArrayList<>(candidatePackages);
        Collections.sort(sortedList);

        for (String pkg : sortedList) {
            String appName = pkg;
            android.graphics.drawable.Drawable appIcon = null;
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                appName = pm.getApplicationLabel(ai).toString();
                appIcon = pm.getApplicationIcon(ai);
            } catch (Exception ignored) {}

            boolean isAutoEnabled = autoGames.contains(pkg);

            LinearLayout itemCard = new LinearLayout(this);
            itemCard.setOrientation(LinearLayout.VERTICAL);
            itemCard.setPadding(dp(12), dp(10), dp(12), dp(10));
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(0xFF17202C);
            gd.setCornerRadius(dp(10));
            gd.setStroke(dp(1), isAutoEnabled ? 0xFF00E676 : 0xFF263238);
            itemCard.setBackground(gd);

            LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            itemLp.setMargins(0, 0, 0, dp(8));
            itemCard.setLayoutParams(itemLp);

            // Title & Icon Row
            LinearLayout titleRow = new LinearLayout(this);
            titleRow.setOrientation(LinearLayout.HORIZONTAL);
            titleRow.setGravity(Gravity.CENTER_VERTICAL);

            if (appIcon != null) {
                android.widget.ImageView iv = new android.widget.ImageView(this);
                iv.setImageDrawable(appIcon);
                LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(26), dp(26));
                ivLp.setMargins(0, 0, dp(10), 0);
                titleRow.addView(iv, ivLp);
            }

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);

            TextView tvName = new TextView(this);
            tvName.setText(appName);
            tvName.setTextColor(Color.WHITE);
            tvName.setTextSize(13.5f);
            tvName.setTypeface(Typeface.DEFAULT_BOLD);
            textCol.addView(tvName);

            TextView tvPkg = new TextView(this);
            tvPkg.setText(pkg);
            tvPkg.setTextColor(0xFF78909C);
            tvPkg.setTextSize(10.5f);
            textCol.addView(tvPkg);

            if (pkg.contains("newstate")) {
                TextView tvTip = new TextView(this);
                tvTip.setText(" Note: Krafton Anti-Cheat requires USB Debugging OFF in Settings before match play");
                tvTip.setTextColor(0xFFFFD54F);
                tvTip.setTextSize(10.5f);
                tvTip.setPadding(0, dp(3), 0, 0);
                textCol.addView(tvTip);
            }

            LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
            titleRow.addView(textCol, textLp);

            TextView badgeAuto = new TextView(this);
            badgeAuto.setText(isAutoEnabled ? "AUTO-LAUNCH: ON" : "AUTO-LAUNCH: OFF");
            badgeAuto.setTextColor(isAutoEnabled ? 0xFF00E676 : 0xFF90A4AE);
            badgeAuto.setTextSize(10.5f);
            badgeAuto.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            itemCard.addView(titleRow);
            itemCard.addView(badgeAuto);

            // Action Buttons Row (Toggle Auto vs Launch)
            LinearLayout btnRow = new LinearLayout(this);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            btnRow.setBaselineAligned(false);
            btnRow.setPadding(0, dp(8), 0, 0);

            final String fPkg = pkg;
            Button btnToggleAuto = createStyledButton(
                    isAutoEnabled ? "Disable Auto-HUD" : "Enable Auto-HUD",
                    isAutoEnabled ? 0xFF37474F : 0xFF172338,
                    isAutoEnabled ? 0xFFFF8A80 : 0xFF00E676);
            btnToggleAuto.setTextSize(11);
            btnToggleAuto.setOnClickListener(v -> {
                if (autoGames.contains(fPkg)) {
                    autoGames.remove(fPkg);
                    Toast.makeText(this, "Auto-launch disabled for " + fPkg, Toast.LENGTH_SHORT).show();
                } else {
                    autoGames.add(fPkg);
                    Toast.makeText(this, "Auto-launch ENABLED for " + fPkg, Toast.LENGTH_SHORT).show();
                }
                prefs.edit().putStringSet(KEY_AUTO_GAMES, autoGames).apply();
                PerformanceGovernor.syncAutoGames(autoGames);
                populateGamesList();
            });
            LinearLayout.LayoutParams lpToggle = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
            lpToggle.setMargins(0, 0, dp(4), 0);
            btnRow.addView(btnToggleAuto, lpToggle);

            Button btnLaunchNow = createStyledButton("Launch with Turbo", 0xFF880E4F, 0xFFFF5252);
            btnLaunchNow.setTextSize(11);
            btnLaunchNow.setOnClickListener(v -> PerformanceGovernor.launchGameWithTurbo(this, fPkg));
            LinearLayout.LayoutParams lpLaunch = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
            lpLaunch.setMargins(dp(4), 0, 0, 0);
            btnRow.addView(btnLaunchNow, lpLaunch);

                    itemCard.addView(btnRow);
        Button monster = createStyledButton("Monster mode", 0, Color.WHITE);
        monster.setOnClickListener(v -> {
            String title = "Game performance profile";
            java.io.File folder = getExternalFilesDir(null);
            if (folder != null) {
                java.io.File report = new java.io.File(folder, "profile-" + fPkg + ".txt");
                if (report.isFile()) try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(report))) {
                    String result = reader.readLine();
                    if (result != null) title = "Last request: " + result;
                } catch (java.io.IOException ignored) {}
            }
            String latestResult = getSharedPreferences("game_profiles", MODE_PRIVATE).getString(fPkg, null);
            if (latestResult != null) title = "Last request: " + latestResult;
            new AlertDialog.Builder(this).setTitle(title)
                
                .setItems(new String[]{"Request performance mode", "Standard mode", "Custom: 90% render scale (restart game)"}, (dialog, choice) -> {
                    try {
                        if (folder == null) throw new java.io.IOException();
                        java.io.File tmp = new java.io.File(folder, "mode.tmp");
                        try (java.io.FileWriter writer = new java.io.FileWriter(tmp)) {
                            writer.write(new String[]{"performance ", "standard ", "scaled "}[choice] + fPkg);
                        }
                        if (!tmp.renameTo(new java.io.File(folder, "mode.request"))) throw new java.io.IOException();
                        Toast.makeText(this, "Profile queued for the collector", Toast.LENGTH_SHORT).show();
                    } catch (java.io.IOException e) {
                        Toast.makeText(this, "Could not queue profile", Toast.LENGTH_SHORT).show();
                    }
                }).show();
        });
        itemCard.addView(monster, buttonLayoutParams());

            if (pkg.contains("freefire")) {
                Button btnFfSensi = createStyledButton(" PRO HEADSHOT SENSI & DRAG GUIDE", 0xFF1A237E, 0xFF82B1FF);
                btnFfSensi.setTextSize(11);
                btnFfSensi.setOnClickListener(v -> showFreeFireSensiDialog());
                LinearLayout.LayoutParams lpSensi = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lpSensi.setMargins(0, dp(6), 0, 0);
                itemCard.addView(btnFfSensi, lpSensi);
            }

            gamesContainer.addView(itemCard);
        }
    }

    private void showAddGameDialog() {
        PackageManager pm = getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(mainIntent, 0);

        List<String> names = new ArrayList<>();
        List<String> packages = new ArrayList<>();

        for (ResolveInfo ri : apps) {
            String pkg = ri.activityInfo.packageName;
            if (getPackageName().equals(pkg)) continue;
            String label = ri.loadLabel(pm).toString();
            names.add(label + " (" + pkg + ")");
            packages.add(pkg);
        }

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        Set<String> currentGames = new HashSet<>(prefs.getStringSet(KEY_AUTO_GAMES, new HashSet<>()));

        String[] itemLabels = names.toArray(new String[0]);
        boolean[] checked = new boolean[packages.size()];
        for (int i = 0; i < packages.size(); i++) {
            checked[i] = currentGames.contains(packages.get(i));
        }

        new AlertDialog.Builder(this)
                .setTitle("Select Games for Auto-Launch HUD")
                .setMultiChoiceItems(itemLabels, checked, (dialog, which, isChecked) -> {
                    String selPkg = packages.get(which);
                    if (isChecked) {
                        currentGames.add(selPkg);
                    } else {
                        currentGames.remove(selPkg);
                    }
                })
                .setPositiveButton("Save Games List", (dialog, which) -> {
                    prefs.edit().putStringSet(KEY_AUTO_GAMES, currentGames).apply();
                    PerformanceGovernor.syncAutoGames(currentGames);
                    populateGamesList();
                    Toast.makeText(this, "Updated My Games list (" + currentGames.size() + " games registered)", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void startServiceWithAction(String action) {
        Intent intent = new Intent(this, OverlayService.class);
        intent.setAction(action);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    private void setupStatusBar() {
        try {
            Window w = getWindow();
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(0xFF080C1E);
            w.setNavigationBarColor(0xFF080C1E);
        } catch (Exception ignored) {}
    }

    private void requestNotificationPermissionSilently() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
            }
        }
    }

    private void requestIgnoreBatteryOptimizations() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } else {
                Toast.makeText(this, "Unrestricted battery mode is already active!", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Intent i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            startActivity(i);
        }
    }

    private final android.content.BroadcastReceiver blockerReceiver = new android.content.BroadcastReceiver() {
        @Override
        public void onReceive(android.content.Context context, android.content.Intent intent) {
            updateDashboardState();
        }
    };
    private boolean blockerReceiverRegistered = false;

    private final android.os.Handler statusHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private TextView collectorDialogStatus;

    private void refreshCollectorLabels() {
        boolean connected = CollectorSamples.latest() != null;
        setBadge(badgeGpuDaemon, connected ? "Receiving samples" : "Waiting", connected ? 0xFF80CBC4 : 0xFF90A4AE);
        boolean privileged = com.rk.lavadashboard.telemetry.privilege.PrivilegeManager.getInstance(this).isElevated();
        setBadge(badgeSensorReadiness, connected ? "Reporting" : privileged ? "Shell access" : "Connect USB collector",
                connected ? 0xFF80CBC4 : 0xFFB0BEC5);
        if (collectorDialogStatus != null) {
            collectorDialogStatus.setText(connected ? "USB collector   Connected" : "USB collector   Waiting for a sample");
            collectorDialogStatus.setTextColor(connected ? 0xFF80CBC4 : 0xFFB0BEC5);
        }

        // Live Thermal Section Update
        try {
            com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine engine =
                    com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine.getInstance(this);
            com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine.LiveMetrics m = engine.sampleMetrics();
            if (m != null) {
                if (m.cpuTempC > 0) {
                    setBadge(badgeThermalCpu, String.format(java.util.Locale.US, "%.1f °C", m.cpuTempC),
                            m.cpuTempC >= 74f ? 0xFFFF1744 : m.cpuTempC >= 60f ? 0xFFFFB74D : 0xFF00E676);
                } else {
                    setBadge(badgeThermalCpu, "N/A", 0xFF90A4AE);
                }

                if (m.gpuTempC > 0) {
                    setBadge(badgeThermalGpu, String.format(java.util.Locale.US, "%.1f °C", m.gpuTempC),
                            m.gpuTempC >= 74f ? 0xFFFF1744 : m.gpuTempC >= 60f ? 0xFFFFB74D : 0xFF00E5FF);
                } else {
                    setBadge(badgeThermalGpu, "N/A", 0xFF90A4AE);
                }

                // Battery Temp
                Intent battIntent = registerReceiver(null, new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (battIntent != null) {
                    int battTenths = battIntent.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 0);
                    float battC = battTenths / 10f;
                    setBadge(badgeThermalBatt, String.format(java.util.Locale.US, "%.1f °C", battC),
                            battC >= 45f ? 0xFFFF1744 : battC >= 40f ? 0xFFFFB74D : 0xFF00E676);
                }

                // Thermal Throttling State
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                if (Build.VERSION.SDK_INT >= 29 && pm != null) {
                    int status = pm.getCurrentThermalStatus();
                    String[] statusNames = {"NONE (Safe)", "LIGHT", "MODERATE", "SEVERE (Throttling)", "CRITICAL", "EMERGENCY", "SHUTDOWN"};
                    int color = status >= 3 ? 0xFFFF1744 : status >= 1 ? 0xFFFFB74D : 0xFF00E676;
                    setBadge(badgeThermalRisk, statusNames[Math.min(status, statusNames.length - 1)], color);
                }
            }
        } catch (Throwable ignored) {}
    }

    private final Runnable refreshCollector = new Runnable() {
        @Override public void run() {
            refreshCollectorLabels();
            statusHandler.postDelayed(this, 1500);
        }
    };

    @Override protected void onPause() {
        statusHandler.removeCallbacks(refreshCollector);
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!blockerReceiverRegistered) {
            try {
                android.content.IntentFilter f = new android.content.IntentFilter();
                f.addAction(NotificationBlockerHelper.ACTION_NOTIFICATION_BLOCKED);
                f.addAction(NotificationBlockerHelper.ACTION_BLOCKER_SETTINGS_CHANGED);
                registerReceiver(blockerReceiver, f);
                blockerReceiverRegistered = true;
            } catch (Exception ignored) {}
        }
        populateGamesList();
        updateDashboardState();
        statusHandler.post(refreshCollector);
    }

    @Override
    protected void onDestroy() {
        if (blockerReceiverRegistered) {
            try {
                unregisterReceiver(blockerReceiver);
            } catch (Exception ignored) {}
            blockerReceiverRegistered = false;
        }
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        updateDashboardState();
    }

    private void updateDashboardState() {
        boolean overlayOk = Settings.canDrawOverlays(this);
        boolean notifOk = Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        boolean batteryOk = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        boolean running = OverlayService.isRunning;
        boolean locked = OverlayService.isTouchLocked;
        boolean crosshair = OverlayService.isCrosshairActive;

        setBadge(badgeOverlay, overlayOk ? "GRANTED" : "REQUIRED", overlayOk ? 0xFF00E676 : 0xFFFF5252);
        setBadge(badgeNotif, notifOk ? "GRANTED" : "NOT GRANTED", notifOk ? 0xFF00E676 : 0xFFFFB74D);
        setBadge(badgeBattery, batteryOk ? "UNRESTRICTED" : "OPTIMIZED", batteryOk ? 0xFF00E676 : 0xFFFFB74D);
        setBadge(badgeService, running ? (locked ? "ACTIVE (LOCKED)" : "ACTIVE") : "STOPPED",
                running ? 0xFF00E5FF : 0xFF78909C);
        setBadge(badgeCrosshair, crosshair ? "ACTIVE (CENTER)" : "OFF",
                crosshair ? 0xFF00E676 : 0xFF78909C);

        // Performance Mode Badge
        switch (PerformanceGovernor.currentMode) {
            case PerformanceGovernor.MODE_TURBO:
                setBadge(badgePerfMode, " TURBO selected", 0xFFFF1744);
                break;
            case PerformanceGovernor.MODE_ECO:
                setBadge(badgePerfMode, " ECO (60Hz Capped)", 0xFF00E676);
                break;
            default:
                setBadge(badgePerfMode, " BALANCED (Dynamic)", 0xFF00E5FF);
                break;
        }

        // Tablet FOV Badge & Button
        boolean isTablet = PerformanceGovernor.isTabletFovActive;
        setBadge(badgeTabletFov, isTablet ? "ACTIVE (480 DPI)" : "STANDARD (PHONE)",
                isTablet ? 0xFF00E676 : 0xFF90A4AE);
        if (isTablet) {
            styleButton(btnTabletFov, "RESTORE STANDARD PHONE FOV", 0xFF37474F, 0xFFFF8A80);
        } else {
            styleButton(btnTabletFov, "SWITCH TO WIDE TABLET FOV (480 DPI)", 0xFF172338, 0xFF80CBC4);
        }

        // Touch Booster Badge & Button
        boolean isTouch = PerformanceGovernor.isTouchBoostActive;
        setBadge(badgeTouchBoost, isTouch ? "ESPORTS BOOST (250ms)" : "DEFAULT (400ms)",
                isTouch ? 0xFF00E676 : 0xFF90A4AE);
        if (isTouch) {
            styleButton(btnTouchBoost, "DISABLE TOUCH BOOSTER", 0xFF37474F, 0xFFFF8A80);
        } else {
            styleButton(btnTouchBoost, " ENABLE TOUCH BOOSTER (250ms INSTANT TAP)", 0xFF172338, 0xFFFF8A80);
        }

        if (running) {
            styleButton(btnToggleService, "STOP GAME TURBO OVERLAY", 0xFFD50000, 0xFFFFFFFF);
        } else {
            styleButton(btnToggleService, "START GAME TURBO OVERLAY", 0xFF00C853, 0xFFFFFFFF);
        }

        if (locked) {
            styleButton(btnTouchLock, "Unlock Overlay Touch (Currently Ghost Mode)", 0xFFAA00FF, 0xFFFFFFFF);
        } else {
            styleButton(btnTouchLock, "Enable Ghost Touch-Through Mode (Pass Clicks to Game)", 0xFF172338, 0xFFE040FB);
        }

        if (crosshair) {
            styleButton(btnToggleCrosshair, "DISABLE CUSTOM CROSSHAIR", 0xFF880E4F, 0xFFFF4081);
        } else {
            styleButton(btnToggleCrosshair, "ENABLE CUSTOM CROSSHAIR", 0xFF172338, 0xFF00E676);
        }

        // Notification Shield State
        boolean notifAccessOk = NotificationBlockerHelper.isNotificationAccessGranted(this);
        boolean shieldEnabled = NotificationBlockerHelper.isBlockerEnabled(this);
        boolean onlyGaming = NotificationBlockerHelper.isOnlyWhenGaming(this);
        boolean blockAll = NotificationBlockerHelper.isBlockAllApps(this);
        int blockedCount = NotificationBlockerHelper.getBlockedPackages(this).size();
        int totalSilenced = NotificationBlockerHelper.getTotalBlockedCount(this);

        setBadge(badgeNotifAccessPerm, notifAccessOk ? "GRANTED" : "REQUIRED", notifAccessOk ? 0xFF00E676 : 0xFFFFB74D);
        setBadge(badgeNotifAccess, notifAccessOk ? "GRANTED (ACTIVE)" : "PERMISSION REQUIRED", notifAccessOk ? 0xFF00E676 : 0xFFFF5252);
        setBadge(badgeNotifShield, shieldEnabled ? (onlyGaming ? "ARMED (DURING GAMING)" : "ARMED (ALWAYS)") : "OFF", shieldEnabled ? 0xFF00E676 : 0xFF78909C);
        setBadge(badgeNotifMode, blockAll ? "BLOCK ALL APPS" : "BLOCK SELECTED (" + blockedCount + " APPS)", 0xFF00E5FF);
        setBadge(badgeNotifCount, totalSilenced + " SILENCED", totalSilenced > 0 ? 0xFFFFD54F : 0xFF90A4AE);

        if (shieldEnabled) {
            styleButton(btnToggleShield, "DISABLE NOTIFICATION SHIELD", 0xFF37474F, 0xFFFF8A80);
        } else {
            styleButton(btnToggleShield, "ENABLE NOTIFICATION SHIELD", 0xFF00C853, 0xFFFFFFFF);
        }

        styleButton(btnSelectApps, "SELECT APPS TO BLOCK (" + blockedCount + " APPS SELECTED)", 0xFF172338, 0xFF00E5FF);
        styleButton(btnToggleMode, blockAll ? "MODE: BLOCK ALL APPS (TAP TO SWITCH)" : "MODE: BLOCK SELECTED APPS (" + blockedCount + " APPS)", 0xFF172338, 0xFF80CBC4);
        styleButton(btnToggleOnlyGaming, onlyGaming ? "TRIGGER: ONLY WHILE GAMING" : "TRIGGER: ALWAYS ON", 0xFF172338, 0xFFCE93D8);
        styleButton(btnViewBlockedLog, "VIEW BLOCKED NOTIFICATIONS LOG (" + totalSilenced + " RECORDED)", 0xFF172338, 0xFFFFB74D);

        // Network Booster State
        boolean netBoostOn = NetworkGovernor.isNetworkBoostEnabled(this);
        int dnsMode = NetworkGovernor.getDnsMode(this);
        setBadge(badgeNetBoost, netBoostOn ? "ACTIVE (LOW LATENCY LOCK)" : "OFF", netBoostOn ? 0xFF00E676 : 0xFF78909C);
        setBadge(badgeNetDns, NetworkGovernor.getDnsLabel(dnsMode), 0xFF00E5FF);

        if (netBoostOn) {
            styleButton(btnToggleNetBoost, "DISABLE NETWORK BOOSTER", 0xFF37474F, 0xFFFF8A80);
        } else {
            styleButton(btnToggleNetBoost, "ENABLE NETWORK BOOSTER (LOW PING)", 0xFF00C853, 0xFFFFFFFF);
        }

        // Game telemetry & Privilege State
        com.rk.lavadashboard.telemetry.privilege.PrivilegeManager pmgr =
                com.rk.lavadashboard.telemetry.privilege.PrivilegeManager.getInstance(this);
        com.rk.lavadashboard.telemetry.privilege.PrivilegeMode pmode = pmgr.getCurrentMode();
        switch (pmode) {
            case ROOT:
                setBadge(badgePrivilegeTier, "ROOT (UID 0 - FULL HARDWARE ACCESS)", 0xFFFF1744);
                break;
            case BUILT_IN_ADB:
                setBadge(badgePrivilegeTier, "BUILT-IN WIRELESS ADB (UID 2000)", 0xFF00E676);
                break;
            case SHIZUKU:
                setBadge(badgePrivilegeTier, "SHIZUKU (UID 2000 BINDER)", 0xFF00E5FF);
                break;
            case BASIC_API:
            default:
                setBadge(badgePrivilegeTier, "Standard access", 0xFFFFB74D);
                break;
        }

        refreshCollectorLabels();
    }

    private void showPrivilegeActivationDialog() {
        com.rk.lavadashboard.telemetry.privilege.PrivilegeManager pmgr =
                com.rk.lavadashboard.telemetry.privilege.PrivilegeManager.getInstance(this);
        com.rk.lavadashboard.telemetry.privilege.PrivilegeMode current = pmgr.detectHighestTier();

        ScrollView dialogScroll = new ScrollView(this);
        LinearLayout dialogView = new LinearLayout(this);
        dialogView.setOrientation(LinearLayout.VERTICAL);
        dialogView.setPadding(dp(20), dp(16), dp(20), dp(16));
        dialogView.setBackgroundColor(0xFF0F1522);
        dialogScroll.addView(dialogView);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Game telemetry");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(16f);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        dialogView.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText("Connect the USB collector to measure game frames and temperatures. FPS appears when the foreground game presents frames.");
        tvSub.setTextColor(0xFF90A4AE);
        tvSub.setTextSize(12f);
        tvSub.setPadding(0, dp(4), 0, dp(10));
        dialogView.addView(tvSub);

        // Live Tier Status
        TextView tvRoot = new TextView(this);
        tvRoot.setText("Root access   " + (current == com.rk.lavadashboard.telemetry.privilege.PrivilegeMode.ROOT ? "Active" : "Inactive"));
        tvRoot.setTextColor(current == com.rk.lavadashboard.telemetry.privilege.PrivilegeMode.ROOT ? 0xFF00E676 : 0xFF78909C);
        tvRoot.setTextSize(12f);
        dialogView.addView(tvRoot);

        TextView tvAdb = new TextView(this);
        tvAdb.setText(CollectorSamples.latest() != null ? "USB collector   Connected" : "USB collector   Waiting for a sample");
        tvAdb.setTextColor(current == com.rk.lavadashboard.telemetry.privilege.PrivilegeMode.BUILT_IN_ADB ? 0xFF00E676 : 0xFF78909C);
        tvAdb.setTextSize(12f);
        dialogView.addView(tvAdb);

        TextView tvShizuku = new TextView(this);
        tvShizuku.setText("Shizuku   " + (current == com.rk.lavadashboard.telemetry.privilege.PrivilegeMode.SHIZUKU ? "Active" : "Inactive"));
        tvShizuku.setTextColor(current == com.rk.lavadashboard.telemetry.privilege.PrivilegeMode.SHIZUKU ? 0xFF00E676 : 0xFF78909C);
        tvShizuku.setTextSize(12f);
        tvShizuku.setPadding(0, 0, 0, dp(14));
        dialogView.addView(tvShizuku);

        // ============================================================
        // METHOD 1: PC USB ADB ACTIVATION (NO WI-FI REQUIRED)
        // ============================================================
        TextView tvPcHeader = new TextView(this);
        tvPcHeader.setText("Connect over USB");
        tvPcHeader.setTextColor(0xFF00E676);
        tvPcHeader.setTextSize(12f);
        tvPcHeader.setTypeface(Typeface.DEFAULT_BOLD);
        dialogView.addView(tvPcHeader);

        TextView tvPcDesc = new TextView(this);
        tvPcDesc.setText("Enable USB debugging, connect your phone, then run this command on your PC. Repeat after a restart.");
        tvPcDesc.setTextColor(0xFFB0BEC5);
        tvPcDesc.setTextSize(11f);
        tvPcDesc.setPadding(0, dp(2), 0, dp(6));
        dialogView.addView(tvPcDesc);

        String pcCmd = pmgr.getPcUsbActivationCommand();
        TextView tvCmdBox = new TextView(this);
        tvCmdBox.setText(pcCmd);
        tvCmdBox.setTextColor(0xFF00E5FF);
        tvCmdBox.setTextSize(11f);
        tvCmdBox.setTypeface(Typeface.MONOSPACE);
        tvCmdBox.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable cmdBg = new GradientDrawable();
        cmdBg.setColor(0xFF080C1E);
        cmdBg.setCornerRadius(dp(8));
        cmdBg.setStroke(dp(1), 0xFF00E5FF);
        tvCmdBox.setBackground(cmdBg);
        LinearLayout.LayoutParams cmdLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cmdLp.setMargins(0, 0, 0, dp(8));
        dialogView.addView(tvCmdBox, cmdLp);

        Button btnCopyPcCmd = createStyledButton("Copy USB command", 0xFF172338, 0xFF00E5FF);
        btnCopyPcCmd.setOnClickListener(v -> {
            android.content.ClipboardManager cb = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cb != null) {
                cb.setPrimaryClip(android.content.ClipData.newPlainText("LavaAdbCmd", pcCmd));
                Toast.makeText(this, "Copied PC ADB command to clipboard!", Toast.LENGTH_SHORT).show();
            }
        });
        dialogView.addView(btnCopyPcCmd, buttonLayoutParams());

        Button btnCheckDaemon = createStyledButton("Check connection", 0xFF003820, 0xFF00E676);
        dialogView.addView(btnCheckDaemon, buttonLayoutParams());

        // ============================================================
        // METHOD 2: WIRELESS DEBUGGING (NO PC REQUIRED)
        // ============================================================
        TextView tvPairHeader = new TextView(this);
        tvPairHeader.setText("Wireless debugging");
        tvPairHeader.setTextColor(0xFF00E5FF);
        tvPairHeader.setTextSize(12f);
        tvPairHeader.setTypeface(Typeface.DEFAULT_BOLD);
        tvPairHeader.setPadding(0, dp(8), 0, 0);
        dialogView.addView(tvPairHeader);

        TextView tvPairDesc = new TextView(this);
        tvPairDesc.setText("On the same Wi-Fi, open Wireless debugging in Developer options. Choose Pair device with pairing code. On your computer run adb pair IP:PAIRING_PORT and enter the code there. Then run adb connect IP:CONNECTION_PORT using the address on the main Wireless debugging screen. Run the collector command over that connection.");
        tvPairDesc.setTextColor(0xFFB0BEC5);
        tvPairDesc.setTextSize(13f);
        tvPairDesc.setPadding(0, dp(4), 0, dp(8));
        dialogView.addView(tvPairDesc);

        Button btnDevOpts = createStyledButton("Open developer options", 0xFF172338, 0xFF80CBC4);
        btnDevOpts.setOnClickListener(v -> {
            try {
                Intent devIntent = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
                devIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(devIntent);
            } catch (Exception e) {
                Toast.makeText(this, "Could not open Developer Options", Toast.LENGTH_SHORT).show();
            }
        });
        dialogView.addView(btnDevOpts, buttonLayoutParams());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogScroll)
                .setPositiveButton("Done", (d, w) -> updateDashboardState())
                .create();

        collectorDialogStatus = tvAdb;
        refreshCollectorLabels();
        btnCheckDaemon.setOnClickListener(v -> refreshCollectorLabels());
        dialog.setOnDismissListener(d -> collectorDialogStatus = null);
        dialog.show();
        if (dialog.getWindow() != null) dialog.getWindow().setBackgroundDrawable(
                new android.graphics.drawable.ColorDrawable(0xFF0F1522));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(0xFF80CBC4);
    }

    private void showDnsSelectorDialog() {
        int current = NetworkGovernor.getDnsMode(this);
        String[] options = {
                "Cloudflare 1.1.1.1 (Lowest In-Game Ping & Jitter)",
                "Google 8.8.8.8 (Fastest Download & Patch Speeds)",
                "System Default / Carrier ISP"
        };
        new AlertDialog.Builder(this)
                .setTitle("Select Esports Gaming DNS")
                .setSingleChoiceItems(options, current, (dialog, which) -> {
                    NetworkGovernor.setDnsMode(this, which);
                    updateDashboardState();
                    Toast.makeText(this, "DNS configured: " + NetworkGovernor.getDnsLabel(which), Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void runInstantPingDiagnostics() {
        if (badgeNetPing != null) {
            badgeNetPing.setText("TESTING PING…");
            badgeNetPing.setTextColor(0xFFFFD54F);
        }
        new Thread(() -> {
            int ping = NetworkGovernor.measureDiagnosticsPing(1000);
            runOnUiThread(() -> {
                if (badgeNetPing != null) {
                    if (ping >= 0) {
                        String rating = ping < 50 ? "EXCELLENT" : (ping < 90 ? "GOOD" : "HIGH");
                        badgeNetPing.setText(ping + " ms (" + rating + ")");
                        badgeNetPing.setTextColor(ping < 50 ? 0xFF00E676 : (ping < 90 ? 0xFF00E5FF : 0xFFFFB74D));
                        Toast.makeText(this, "Real-time Ping: " + ping + " ms (" + rating + ")", Toast.LENGTH_SHORT).show();
                    } else {
                        badgeNetPing.setText("OFFLINE / TIMEOUT");
                        badgeNetPing.setTextColor(0xFFFF5252);
                        Toast.makeText(this, "Ping diagnostic timed out", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }).start();
    }

    private void showLastBenchmarkDialog() {
        String report = BenchmarkEngine.getLastReport(this);
        new AlertDialog.Builder(this)
                .setTitle(" Game Session Report")
                .setMessage(report)
                .setPositiveButton("Close", null)
                .setNeutralButton("Copy Report", (dialog, which) -> {
                    android.content.ClipboardManager cb = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cb != null) {
                        cb.setPrimaryClip(android.content.ClipData.newPlainText("GameTurboSessionReport", report));
                        Toast.makeText(this, "Copied session report to clipboard!", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void showHistoryDialog() {
        String history = BenchmarkEngine.getFullHistory(this);
        new AlertDialog.Builder(this)
                .setTitle(" Match History Log")
                .setMessage(history)
                .setPositiveButton("Close", null)
                .setNeutralButton("Share CSV", (dialog, which) -> {
                    String csv = BenchmarkEngine.getFullCsv(this);
                    Intent sendIntent = new Intent(Intent.ACTION_SEND);
                    sendIntent.putExtra(Intent.EXTRA_TEXT, csv);
                    sendIntent.putExtra(Intent.EXTRA_SUBJECT, "Game Turbo Ultra Match History");
                    sendIntent.setType("text/plain");
                    startActivity(Intent.createChooser(sendIntent, "Export Match History"));
                })
                .setNegativeButton("Copy All", (dialog, which) -> {
                    android.content.ClipboardManager cb = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cb != null) {
                        cb.setPrimaryClip(android.content.ClipData.newPlainText("GameTurboMatchHistory", history));
                        Toast.makeText(this, "Copied full history to clipboard!", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void showFreeFireSensiDialog() {
        String sensiText = " FREE FIRE MAX • 1-TAP DRAG HEADSHOT GUIDE\n"
                + "════════════════════════════════════\n"
                + "• Display: Game Turbo Ultra (FHD+ 120Hz)\n\n"
                + "IN-GAME SENSITIVITY:\n"
                + "────────────────────────────────────\n"
                + "• General      : 97  (Breaks chest auto-aim lock)\n"
                + "• Red Dot      : 93  (Controls hip-fire drag)\n"
                + "• 2X Scope     : 88  (Smooth mid-range spray)\n"
                + "• 4X Scope     : 82  (Controlled Marksman headshot)\n"
                + "• Sniper Scope : 52  (AWM / M82B quick-scope)\n"
                + "• Free Look    : 70\n\n"
                + "CUSTOM HUD CONTROLS:\n"
                + "────────────────────────────────────\n"
                + "• Fire Button Size : 48% - 52%\n"
                + "• Placement        : Low Right (more drag runway)\n"
                + "• Quick Switch     : ON\n\n"
                + "DRAG TECHNIQUES:\n"
                + "────────────────────────────────────\n"
                + "• Mid Range : Straight UP drag\n"
                + "• Close 1v1 : 'J-Curve' rotation drag";

        new AlertDialog.Builder(this)
                .setTitle(" Free Fire MAX Pro Headshot Config")
                .setMessage(sensiText)
                .setPositiveButton("Launch with Turbo", (dialog, which) -> {
                    PerformanceGovernor.launchGameWithTurbo(this, "com.dts.freefiremax");
                })
                .setNeutralButton("Apply Touch Boost", (dialog, which) -> {
                    if (!PerformanceGovernor.isTouchBoostActive) {
                        PerformanceGovernor.toggleTouchBoost(this);
                    } else {
                        Toast.makeText(this, " Touch Booster is already active (250ms Instant Tap)", Toast.LENGTH_SHORT).show();
                    }
                    updateDashboardState();
                })
                .setNegativeButton("Copy Values", (dialog, which) -> {
                    android.content.ClipboardManager cb = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cb != null) {
                        cb.setPrimaryClip(android.content.ClipData.newPlainText("FFMaxSensi", sensiText));
                        Toast.makeText(this, "Copied sensitivity settings!", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void showCrosshairCustomizerDialog() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String[] styles = {"Precision Dot (•)", "Classic Cross (+)", "Circle with Dot (⊕)", "Tactical T-Bar (⊤)"};
        int currentStyle = prefs.getInt("crosshair_style", CrosshairView.STYLE_CROSS);

        new AlertDialog.Builder(this)
                .setTitle("Select Crosshair Style")
                .setSingleChoiceItems(styles, currentStyle, (dialog, which) -> {
                    prefs.edit().putInt("crosshair_style", which).apply();
                    dialog.dismiss();
                    showCrosshairColorDialog();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showCrosshairColorDialog() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String[] colors = {"Cyber Green (#00E676)", "Neon Cyan (#00E5FF)", "Neon Red (#FF1744)", "Solar Yellow (#FFEA00)"};
        int[] colorValues = {0xFF00E676, 0xFF00E5FF, 0xFFFF1744, 0xFFFFEA00};

        new AlertDialog.Builder(this)
                .setTitle("Select Crosshair Color")
                .setItems(colors, (dialog, which) -> {
                    prefs.edit().putInt("crosshair_color", colorValues[which]).apply();
                    Toast.makeText(this, "Crosshair style & color updated!", Toast.LENGTH_SHORT).show();
                    if (OverlayService.isCrosshairActive) {
                        startServiceWithAction(OverlayService.ACTION_TOGGLE_CROSSHAIR);
                        startServiceWithAction(OverlayService.ACTION_TOGGLE_CROSSHAIR);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showGpuDaemonDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Real-Time Game GPU FPS Engine")
                .setMessage("Connect USB debugging and run Start-Game-FPS.cmd from the project on your PC. After activation you can disconnect USB. Activate again after a reboot. Game FPS requires fresh presentation timestamps from the game surface.")
                .setPositiveButton("OK", null)
                .show();
    }

    private void setBadge(TextView badge, String text, int color) {
        if (badge == null) return;
        badge.setText(text);
        badge.setTextColor(color);
    }

    private LinearLayout createCard(int bgColor, int strokeColor, int strokeWidth) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(0xFF1B252B);
        gd.setCornerRadius(dp(16));
        gd.setStroke(dp(1), 0xFF354449);
        card.setBackground(gd);
        return card;
    }

    private TextView createSectionTitle(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(0xFF80CBC4);
        tv.setTextSize(12.5f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setPadding(0, 0, 0, dp(10));
        return tv;
    }

    private TextView createStatusRow(LinearLayout parent, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, dp(4));

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextColor(0xFFCFD8DC);
        tvLabel.setTextSize(13);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        row.addView(tvLabel, lp1);

        TextView tvBadge = new TextView(this);
        tvBadge.setText("CHECKING");
        tvBadge.setTextSize(11.5f);
        tvBadge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvBadge.setGravity(Gravity.END);
        tvBadge.setPadding(dp(8), 0, 0, 0);
        row.addView(tvBadge, new LinearLayout.LayoutParams(0, -2, 0.8f));

        parent.addView(row);
        return tvBadge;
    }

    private Button createStyledButton(String text, int bgColor, int textColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(textColor);
        btn.setTextSize(12.5f);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        styleButton(btn, text, bgColor, textColor);
        return btn;
    }

    private void styleButton(Button btn, String text, int bgColor, int textColor) {
        if (btn == null) return;
        btn.setText(text);
        btn.setTextColor(textColor);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(0xFF1B252B);
        gd.setCornerRadius(dp(10));
        btn.setAllCaps(false);
        btn.setMinHeight(dp(48));
        btn.setPadding(dp(10), dp(8), dp(10), dp(8));
        btn.setTextColor(0xFFE1EEE8);
        btn.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x334ADEAB), gd, null));
    }

    private LinearLayout.LayoutParams cardLayoutParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(14));
        return lp;
    }

    private LinearLayout.LayoutParams buttonLayoutParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        return lp;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
