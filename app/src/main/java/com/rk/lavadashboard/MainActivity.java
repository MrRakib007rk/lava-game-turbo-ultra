package com.rk.lavadashboard;

import android.Manifest;
import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.rk.lavadashboard.audio.EsportsAudioEngine;
import com.rk.lavadashboard.display.GamingDpiManager;
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;
import com.rk.lavadashboard.ui.AppConfigStore;
import com.rk.lavadashboard.ui.CrosshairOverlayView;
import com.rk.lavadashboard.ui.Cyber3DIconView;
import com.rk.lavadashboard.ui.DisplayColorManager;
import com.rk.lavadashboard.ui.GameTurboLaunchOverlay;
import com.rk.lavadashboard.ui.PluginLibraryActivity;
import com.rk.lavadashboard.ui.SettingsActivity;
import com.rk.lavadashboard.ui.ThemeManager;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends ComponentActivity {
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
    private View serviceStatusDot;
    private LinearLayout headerStatusPill;
    private View headerStatusDot;
    private TextView headerStatusText;
    private android.animation.ObjectAnimator headerStatusPulseAnim;
    private android.animation.ObjectAnimator serviceStatusPulseAnim;
    private TextView badgeGpuDaemon;
    private TextView badgeCrosshair;
    private TextView badgePerfMode;
    private TextView badgeTabletFov;
    private TextView badgeDownscale;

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
    private Button btnToggleDownscale;
    private Button btnSelectDownscaleLevel;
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

    // RedMagic Game Space UI Components
    private RedMagicCarouselView redMagicCarouselView;
    private RedMagicReactorView redMagicReactorView;
    private RedMagicBottomBar redMagicBottomBar;
    private ScrollView superBaseScrollView;
    private boolean isCarouselModeActive = true;
    private boolean isLobbyModeActive = true;
    private int lastAppliedTheme = -1;
    private int lastAppliedFont = -1;
    private int lastAppliedReactorCards = -1;
    private android.app.Dialog diagnosticsConsentDialog = null;
    private android.app.Dialog exitDialog = null;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (!isLobbyModeActive) {
                    if (redMagicBottomBar != null) {
                        redMagicBottomBar.selectTab(true);
                    }
                    if (!isLobbyModeActive) {
                        setGameSpaceMode(true);
                    }
                    return;
                }
                showExitConfirmDialog();
            }
        });
        ThemeManager.applySystemBars(this);
        lastAppliedTheme = ThemeManager.getActiveTheme(this);
        lastAppliedFont = ThemeManager.getFontMode(this);
        lastAppliedReactorCards = AppConfigStore.getReactorVisibleCardCount(this);
        setupStatusBar();
        PerformanceGovernor.init(this);
        NetworkGovernor.init(this);
        initAutoGamesDefaults();
        NotificationBlockerHelper.initDefaultsIfNeeded(this);
        com.rk.lavadashboard.billing.EntitlementManager.syncTrialWithServer(this);

        if (!AppConfigStore.getBoolean(this, AppConfigStore.KEY_SETUP_COMPLETED, false)) {
            startActivity(new Intent(this, com.rk.lavadashboard.ui.SetupWizardActivity.class));
        } else {
            if (BuildConfig.ENABLE_GITHUB_UPDATER) {
                com.rk.lavadashboard.update.GitHubUpdateChecker.checkSilentlyOnLaunch(this);
            }
            com.rk.lavadashboard.telemetry.HardwareDiagnosticsReporter.sendIfOptedIn(this);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(ThemeManager.getBackgroundColor(this));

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
            logoBg.setColor(ThemeManager.getSurfaceColor(this));
            logoBg.setCornerRadius(dp(14));
            logoBg.setStroke(dp(1.5f), ThemeManager.getAccentColor(this));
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
        brandTag.setTextColor(ThemeManager.getAccentColor(this));
        brandTag.setTextSize(10.5f);
        brandTag.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        brandTextCol.addView(brandTag);

        TextView title = new TextView(this);
        title.setText("Game Turbo Ultra");
        title.setTextColor(ThemeManager.getTextPrimary(this));
        title.setTextSize(21f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(2), 0, 0);
        brandTextCol.addView(title);

        brandRow.addView(brandTextCol, new LinearLayout.LayoutParams(0, -2, 1f));
        headerCard.addView(brandRow);

        TextView subtitle = new TextView(this);
        subtitle.setText("Gaming Profiles • Telemetry HUD • Game Auto-Launch • Esports Suite");
        subtitle.setTextColor(ThemeManager.getTextSecondary(this));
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
        engineStatusCard.addView(createSectionHeader("GAME TELEMETRY HUB", Cyber3DIconView.TYPE_BENCHMARK, 0xFF00E5FF, 0xFF00E676));

        TextView engineSubtitle = new TextView(this);
        engineSubtitle.setText("Measure game FPS, processor load and temperatures. Available readings depend on device access.");
        engineSubtitle.setTextColor(carbonBodyColor(0xFF90A4AE));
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
        LinearLayout perfCard = createCard(0xFF101728, 0xFFFF3D00, dp(1.5f));
        perfCard.addView(createSectionHeader("HARDWARE PERFORMANCE PROFILES", Cyber3DIconView.TYPE_REACTOR_TURBO, 0xFFFF3D00, 0xFFFF6E40));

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
        thermalCard.addView(createSectionHeader("HARDWARE THERMALS & COOLING", Cyber3DIconView.TYPE_REACTOR_TURBO, 0xFF00E5FF, 0xFF00E676));

        TextView thermalSub = new TextView(this);
        thermalSub.setText("Live temperature sensors for CPU, GPU, Battery & System Casing.");
        thermalSub.setTextColor(carbonBodyColor(0xFF90A4AE));
        thermalSub.setTextSize(12);
        thermalSub.setPadding(0, 0, 0, dp(8));
        thermalCard.addView(thermalSub);

        badgeThermalCpu = createStatusRow(thermalCard, "CPU Cluster Thermal");
        badgeThermalGpu = createStatusRow(thermalCard, "GPU Thermal");
        badgeThermalBatt = createStatusRow(thermalCard, "Battery Temperature");
        badgeThermalRisk = createStatusRow(thermalCard, "Thermal Throttling State");

        Button btnViewThermalGraphs = createStyledButton("VIEW THERMAL CURVE GRAPHS & HISTORY", 0xFF172338, 0xFFFF9100);
        btnViewThermalGraphs.setOnClickListener(v -> {
            Intent intent = new Intent(this, com.rk.lavadashboard.telemetry.ui.SessionAnalyticsActivity.class);
            startActivity(intent);
        });
        thermalCard.addView(btnViewThermalGraphs, buttonLayoutParams());

        // My Games & Auto-Launch Card (Internal container preserved, excluded from Super Base tabs)
        LinearLayout myGamesCard = createCard(0xFF101728, 0xFF00E676, dp(1.5f));
        myGamesCard.addView(createSectionHeader("GAME LOBBY CATALOG", Cyber3DIconView.TYPE_THEME, 0xFFFF3D00, 0xFF00E5FF));

        TextView gamesSubtitle = new TextView(this);
        gamesSubtitle.setText("Choose a game to launch or manage its overlay.");
        gamesSubtitle.setTextColor(carbonBodyColor(0xFF90A4AE));
        gamesSubtitle.setTextSize(12);
        gamesSubtitle.setPadding(0, 0, 0, dp(10));
        myGamesCard.addView(gamesSubtitle);

        gamesContainer = new LinearLayout(this);
        gamesContainer.setOrientation(LinearLayout.VERTICAL);
        myGamesCard.addView(gamesContainer);

        Button btnAddCustomGame = createStyledButton("ADD ANY INSTALLED GAME / APP", 0xFF172338, 0xFF00E676);
        btnAddCustomGame.setOnClickListener(v -> showAddGameDialog());
        myGamesCard.addView(btnAddCustomGame, buttonLayoutParams());


        // Advanced Gaming Suite & Tools Card
        LinearLayout suiteCard = createCard(0xFF101728, 0xFFFF3D00, dp(1.5f));
        suiteCard.addView(createSectionHeader("ESPORTS PERFORMANCE TUNING", Cyber3DIconView.TYPE_GAMING_DPI, 0xFFFF3D00, 0xFF80CBC4));

        badgeTabletFov = createStatusRow(suiteCard, "Tablet Wide FOV");
        badgeDownscale = createStatusRow(suiteCard, "Game Manager Render Downscaler");

        btnTabletFov = createStyledButton("CONFIGURE GAMING DPI & FOV PRESETS", 0xFF172338, 0xFF80CBC4);
        btnTabletFov.setOnClickListener(v -> {
            if (!com.rk.lavadashboard.telemetry.privilege.PrivilegeManager.getInstance(this).isElevated()) {
                Toast.makeText(this, "Needs Shizuku running", Toast.LENGTH_SHORT).show();
            } else {
                GamingDpiManager.showDpiSelectionDialog(this);
            }
        });
        suiteCard.addView(btnTabletFov, buttonLayoutParams());

        btnToggleDownscale = createStyledButton("GAME MANAGER RENDER SCALE (75%)", 0xFF172338, 0xFF80D8FF);
        btnToggleDownscale.setOnClickListener(v -> {
            if (!PrivilegeManager.getInstance(this).isElevated()) {
                Toast.makeText(this, "Needs Shizuku running -- open Settings > Privilege & Root", Toast.LENGTH_SHORT).show();
                return;
            }
            String targetPkg = getSelectedGamePackage();
            if (targetPkg == null) {
                Toast.makeText(this, "Select a game in Game Lobby first", Toast.LENGTH_SHORT).show();
                return;
            }
            PerformanceGovernor.toggleRenderDownscale(this, targetPkg);
            updateDashboardState();
        });
        suiteCard.addView(btnToggleDownscale, buttonLayoutParams());

        btnSelectDownscaleLevel = createStyledButton("CONFIGURE RENDER SCALE (90% / 85% / 75%)", 0xFF172338, 0xFF00E5FF);
        btnSelectDownscaleLevel.setOnClickListener(v -> {
            if (!PrivilegeManager.getInstance(this).isElevated()) {
                Toast.makeText(this, "Needs Shizuku running -- open Settings > Privilege & Root", Toast.LENGTH_SHORT).show();
                return;
            }
            String targetPkg = getSelectedGamePackage();
            if (targetPkg == null) {
                Toast.makeText(this, "Select a game in Game Lobby first", Toast.LENGTH_SHORT).show();
                return;
            }
            showDownscaleDialog(targetPkg);
        });
        suiteCard.addView(btnSelectDownscaleLevel, buttonLayoutParams());

        Button btnRamPurge = createStyledButton("ONE-TAP SMART RAM PURGE (FREE CACHE)", 0xFF172338, 0xFFFFD54F);
        btnRamPurge.setOnClickListener(v -> PerformanceGovernor.purgeBackgroundRam(this));
        suiteCard.addView(btnRamPurge, buttonLayoutParams());

        Button btnSoundEq = createStyledButton("SOUND EQUALIZER & FOOTSTEP ENHANCER", 0xFF172338, 0xFFCE93D8);
        btnSoundEq.setOnClickListener(v -> PerformanceGovernor.openAudioEqualizer(this));
        suiteCard.addView(btnSoundEq, buttonLayoutParams());

        Button btnAnalytics = createStyledButton("Session benchmarks and graphs", 0xFF00E5FF, 0xFF080C1E);
        btnAnalytics.setOnClickListener(v -> {
            Intent intent = new Intent(this, com.rk.lavadashboard.telemetry.ui.SessionAnalyticsActivity.class);
            startActivity(intent);
        });
        suiteCard.addView(btnAnalytics, buttonLayoutParams());

        btnViewBenchmark = createStyledButton("VIEW GAME SESSION REPORT (AVG / MIN / MAX / STABILITY)", 0xFF172338, 0xFFFFB74D);
        btnViewBenchmark.setOnClickListener(v ->
                startActivity(new Intent(this, com.rk.lavadashboard.ui.MatchHistoryActivity.class)));
        suiteCard.addView(btnViewBenchmark, buttonLayoutParams());

        Button btnShareMatchCard = createStyledButton("SHARE LAST MATCH CARD (1080x640 PNG)", 0xFF172338, 0xFF00E676);
        btnShareMatchCard.setOnClickListener(v -> {
            if (!requireProOrTrial("30-day Pro trial expired -- unlock Pro to export PNG cards")) return;
            com.rk.lavadashboard.benchmark.BenchmarkCardRenderer.shareLastMatchCard(this);
        });
        suiteCard.addView(btnShareMatchCard, buttonLayoutParams());

        Button btnExportHistory = createStyledButton("EXPORT MATCH HISTORY (CSV & LOG FILE)", 0xFF172338, 0xFF80D8FF);
        btnExportHistory.setOnClickListener(v -> showHistoryDialog());
        suiteCard.addView(btnExportHistory, buttonLayoutParams());

        Button btnClutchSnap = createStyledButton("INSTANT CLUTCH SCREENSHOT TRIGGER", 0xFF172338, 0xFF40C4FF);
        btnClutchSnap.setOnClickListener(v -> PerformanceGovernor.takeInstantScreenshot(this));
        suiteCard.addView(btnClutchSnap, buttonLayoutParams());


        // Floating Overlays & In-Game Windows Card
        LinearLayout toolsCard = createCard(0xFF101728, 0xFFE040FB, dp(1.5f));
        toolsCard.addView(createSectionHeader("IN-GAME FLOATING OVERLAYS", Cyber3DIconView.TYPE_DISPLAY_REFRESH, 0xFF00E5FF, 0xFFE040FB));

        badgeCrosshair = createStatusRow(toolsCard, "Precision Aim Crosshair");

        btnToggleCrosshair = createStyledButton("TOGGLE CUSTOM CROSSHAIR", 0xFF172338, 0xFF00E676);
        btnToggleCrosshair.setOnClickListener(v -> {
            if (!requireProOrTrial("30-day Pro trial expired -- unlock Pro for Crosshair Studio")) return;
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
        btnCustomizeCrosshair.setOnClickListener(v -> {
            if (!requireProOrTrial("30-day Pro trial expired -- unlock Pro for Crosshair Studio")) return;
            showCrosshairCustomizerDialog();
        });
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
        LinearLayout sceneCard = createCard(0xFF101728, 0xFFFFB800, dp(1.5f));
        sceneCard.addView(createSectionHeader("SCENE ENGINE — MEDIATEK TUNER", Cyber3DIconView.TYPE_REACTOR_TURBO, 0xFFFFB800, 0xFFFF3D00));

        TextView sceneSub = new TextView(this);
        sceneSub.setText("PPM power policies, GED graphics boost, GPU frequency lock, sched_boost / EAS, zRAM & memory compaction, app freezer, FSTRIM and charge-current limits — reproduced from Scene's on-device techniques.");
        sceneSub.setTextColor(carbonBodyColor(0xFF90A4AE));
        sceneSub.setTextSize(12);
        sceneSub.setPadding(0, 0, 0, dp(10));
        sceneCard.addView(sceneSub);

        Button btnScene = createStyledButton("Open MediaTek tuner", 0xFF172338, 0xFF00E5FF);
        btnScene.setOnClickListener(v -> startActivity(
                new Intent(MainActivity.this, com.rk.lavadashboard.scene.SceneControlActivity.class)));
        sceneCard.addView(btnScene, buttonLayoutParams());


        // Esports Network Booster & Ultra-Low Ping Latency Accelerator Card
        LinearLayout netCard = createCard(0xFF101728, 0xFF00E5FF, dp(1.5f));
        netCard.addView(createSectionHeader("ESPORTS NETWORK & PING ACCELERATOR", Cyber3DIconView.TYPE_NETWORK_PING, 0xFF00E5FF, 0xFF00E676));

        TextView netSub = new TextView(this);
        netSub.setText("Locks high-performance Wi-Fi packets (WIFI_MODE_FULL_LOW_LATENCY), suppresses Wi-Fi scan packet throttle, keeps mobile data link warm for seamless failover, and activates ultra-fast gaming DNS for lowest ping & peak download speeds.");
        netSub.setTextColor(carbonBodyColor(0xFF90A4AE));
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
        LinearLayout notifShieldCard = createCard(0xFF101728, 0xFF00E676, dp(1.5f));
        notifShieldCard.addView(createSectionHeader("ESPORTS NOTIFICATION SHIELD (GAME DND)", Cyber3DIconView.TYPE_SHIELD_DND, 0xFF00E676, 0xFF00E5FF));

        TextView notifSub = new TextView(this);
        notifSub.setText("Silences notification heads-up banners, alerts and chimes while you are gaming so you never get interrupted during clutch matches! Select which apps to block.");
        notifSub.setTextColor(carbonBodyColor(0xFF90A4AE));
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
        permCard.addView(createSectionHeader("DEVICE ACCESS & PERMISSIONS", Cyber3DIconView.TYPE_SHIELD_DND, 0xFF00E5FF, 0xFF80CBC4));

        badgeOverlay = createStatusRow(permCard, "1. Floating Overlay Permission");
        badgeNotif = createStatusRow(permCard, "2. Foreground Notification (Android 13+)");
        badgeBattery = createStatusRow(permCard, "3. Unrestricted Battery Mode");
        badgeService = createStatusRow(permCard, "4. Overlay Engine Status");
        serviceStatusDot = attachStatusDotToBadge(badgeService);
        badgeGpuDaemon = createStatusRow(permCard, "5. FPS collector");
        badgeNotifAccessPerm = createStatusRow(permCard, "6. Notification Shield Access (Game DND)");

        // Permission Action Buttons Card
        LinearLayout actionsCard = createCard(0xFF101728, 0xFF233042, dp(1));
        actionsCard.addView(createSectionHeader("SETUP & SYSTEM CONTROLS", Cyber3DIconView.TYPE_REACTOR_TURBO, 0xFFFF3D00, 0xFFFF9100));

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
        hudCard.addView(createSectionHeader("GAMING HUD CONTROLS", Cyber3DIconView.TYPE_DISPLAY_REFRESH, 0xFF00E676, 0xFF00E5FF));

        btnToggleService = createStyledButton("START GAME TURBO OVERLAY", 0xFF00C853, 0xFFFFFFFF);
        com.rk.lavadashboard.ui.UiMotionHelper.attachPressSpring(btnToggleService);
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
                if (!requireProOrTrial("30-day Pro trial expired -- unlock Pro to use HUD")) return;
                com.rk.lavadashboard.ui.UiMotionHelper.hapticConfirm(v);
                requestNotificationPermissionSilently();
                Intent service = new Intent(this, OverlayService.class);
                service.setAction(OverlayService.ACTION_START);
                startForegroundService(service);
            }
            root.postDelayed(this::updateDashboardState, 250);
        });
        hudCard.addView(btnToggleService, buttonLayoutParams());

        btnTouchLock = createStyledButton("Toggle Ghost Touch-Through Mode (Pass Clicks to Game)", 0xFF172338, 0xFFE040FB);
        com.rk.lavadashboard.ui.UiMotionHelper.attachPressSpring(btnTouchLock);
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
        com.rk.lavadashboard.ui.UiMotionHelper.attachPressSpring(configure);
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
        footerDev.setText("Developed by RK GamerXtec");
        footerDev.setTextColor(ThemeManager.getAccentColor(this));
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

        // Adaptive Theme & Display Calibration Card
        LinearLayout themeCard = createCard(0xFF101728, 0xFFFF3D00, dp(1.5f));
        themeCard.addView(createSectionHeader("THEME & DISPLAY CALIBRATION", Cyber3DIconView.TYPE_COLOR_PALETTE, 0xFFFF3D00, 0xFFE040FB));

        TextView themeSubtitle = new TextView(this);
        themeSubtitle.setText("Customize dashboard palette with Dynamic Material You or OLED stealth dark, and calibrate display saturation to natural sRGB.");
        themeSubtitle.setTextColor(carbonBodyColor(0xFF90A4AE));
        themeSubtitle.setTextSize(12);
        themeSubtitle.setPadding(0, 0, 0, dp(10));
        themeCard.addView(themeSubtitle);

        Button btnChooseTheme = createStyledButton("SELECT APP THEME & DYNAMIC ACCENT", 0xFF172338, 0xFFE040FB);
        btnChooseTheme.setOnClickListener(v -> ThemeManager.showThemeSelectionDialog(this, () -> recreate()));
        themeCard.addView(btnChooseTheme, buttonLayoutParams());

        Button btnChooseColor = createStyledButton("DISPLAY SATURATION & NATURAL CALIBRATION", 0xFF172338, 0xFFFF3D00);
        btnChooseColor.setOnClickListener(v -> DisplayColorManager.showDisplayColorDialog(this, this::updateDashboardState));
        themeCard.addView(btnChooseColor, buttonLayoutParams());

        Button btnAudioEngine = createStyledButton("3D ESPORTS AUDIO & FOOTSTEP ENGINE", 0xFF172338, 0xFF00E5FF);
        btnAudioEngine.setOnClickListener(v -> EsportsAudioEngine.showAudioEngineDialog(this));
        themeCard.addView(btnAudioEngine, buttonLayoutParams());

        root.addView(headerCard, cardLayoutParams());
        headerCard.removeView(legalBar);
        headerCard.removeView(subtitle);

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(0, dp(4), 0, dp(10));
        root.addView(nav, cardLayoutParams());

        // Super Base Pages (Excluding redundant game lobby card)
        View[][] pages = {
                {engineStatusCard, perfCard, thermalCard, netCard, suiteCard},
                {hudCard, toolsCard, sceneCard, notifShieldCard, themeCard},
                {permCard, actionsCard, footerCard}
        };
        for (View[] page : pages) {
            for (View card : page) root.addView(card, cardLayoutParams());
        }

        String[] labels = {"PERFORMANCE", "GAMING TOOLS", "SETUP & ACCESS"};
        final TextView[] tabButtons = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView tab = new TextView(this);
            tabButtons[i] = tab;
            tab.setText(labels[i]);
            tab.setGravity(Gravity.CENTER);
            tab.setTextSize(9.5f);
            tab.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            tab.setPadding(dp(4), dp(8), dp(4), dp(8));
            tab.setClickable(true);
            tab.setFocusable(true);

            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
            tlp.setMargins(dp(3), 0, dp(3), 0);
            nav.addView(tab, tlp);

            tab.setOnClickListener(v -> {
                for (int j = 0; j < labels.length; j++) {
                    boolean active = (index == j);
                    TextView btn = tabButtons[j];
                    btn.setSelected(active);
                    GradientDrawable bg = new GradientDrawable();
                    bg.setCornerRadius(dp(12));
                    int tabAccent = ThemeManager.getAccentColor(this);
                    if (active) {
                        bg.setColor(Color.argb(46, Color.red(tabAccent), Color.green(tabAccent), Color.blue(tabAccent)));
                        bg.setStroke(dp(1.2f), tabAccent);
                        btn.setTextColor(tabAccent);
                    } else {
                        bg.setColor(ThemeManager.getSurfaceColor(this));
                        bg.setStroke(dp(1), ThemeManager.getCardBorderColor(this));
                        btn.setTextColor(ThemeManager.getTextSecondary(this));
                    }
                    btn.setBackground(bg);
                    for (View card : pages[j]) {
                        card.setVisibility(active ? View.VISIBLE : View.GONE);
                        if (active) card.setAlpha(1f);
                    }
                }
                scroll.scrollTo(0, 0);
            });
        }
        tabButtons[0].performClick();

        superBaseScrollView = scroll;
        superBaseScrollView.setVisibility(View.GONE);
        superBaseScrollView.setPadding(0, 0, 0, dp(88));
        superBaseScrollView.setClipToPadding(false);
        // Extra padding at bottom of Super Base so the floating capsule bar never covers buttons
        root.setPadding(dp(18), dp(18), dp(18), dp(96));

        // Master RedMagic Game Space Frame
        FrameLayout mainContainer = new FrameLayout(this);
        mainContainer.setBackgroundColor(ThemeManager.getBackgroundColor(this)); // Stealth obsidian or dynamic theme
        mainContainer.setFitsSystemWindows(true);

        // Content Viewport (Holds Carousel Mode A, Reactor Mode B, and Super Base Mode C)
        FrameLayout contentFrame = new FrameLayout(this);
        FrameLayout.LayoutParams contentLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        );
        contentLp.setMargins(0, dp(44), 0, dp(112));
        mainContainer.addView(contentFrame, contentLp);

        // 1. Super Base Tools Suite
        contentFrame.addView(superBaseScrollView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        // 2. Mode A: 3D Parallax Cover Flow Carousel View (Image 1)
        redMagicCarouselView = new RedMagicCarouselView(this);
        contentFrame.addView(redMagicCarouselView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        // 3. Mode B: Central Reactor Dial HUD View (Image 2)
        redMagicReactorView = new RedMagicReactorView(this);
        redMagicReactorView.setVisibility(View.GONE);
        contentFrame.addView(redMagicReactorView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        // 4. RedMagic Top Header Stack (Header + Optional Days 26-30 Trial Banner)
        View topHeader = createRedMagicHeader();
        LinearLayout topStack = new LinearLayout(this);
        topStack.setOrientation(LinearLayout.VERTICAL);
        topStack.addView(topHeader);

        com.rk.lavadashboard.billing.EntitlementState entState =
                com.rk.lavadashboard.billing.EntitlementManager.getEntitlementState(this);
        if (entState instanceof com.rk.lavadashboard.billing.EntitlementState.TrialActive) {
            int remDays = ((com.rk.lavadashboard.billing.EntitlementState.TrialActive) entState).getDaysRemaining();
            if (remDays <= 5) {
                TextView trialBanner = new TextView(this);
                String dayWord = (remDays == 1) ? "day" : "days";
                String bannerMsg = BuildConfig.ENABLE_EXTERNAL_PAYMENT
                        ? ("Trial ends in " + remDays + " " + dayWord + " - Unlock Forever (Rs. 100)")
                        : ("Free Trial ends in " + remDays + " " + dayWord + " - Pro Status");
                trialBanner.setText(bannerMsg);
                trialBanner.setTextSize(10.5f);
                trialBanner.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
                int accent = ThemeManager.getAccentColor(this);
                trialBanner.setTextColor(accent);
                trialBanner.setBackgroundColor(Color.argb(32, Color.red(accent), Color.green(accent), Color.blue(accent)));
                trialBanner.setGravity(Gravity.CENTER);
                trialBanner.setPadding(dp(10), dp(4), dp(10), dp(4));
                trialBanner.setOnClickListener(v ->
                        com.rk.lavadashboard.billing.EntitlementManager.openUnlockScreen(this));
                topStack.addView(trialBanner, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            }
        }

        FrameLayout.LayoutParams headerLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP
        );
        mainContainer.addView(topStack, headerLp);

        // 5. RedMagic Floating Bottom Capsule Bar
        redMagicBottomBar = new RedMagicBottomBar(this);
        FrameLayout.LayoutParams bottomLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
        );
        bottomLp.setMargins(dp(12), 0, dp(12), dp(8));
        mainContainer.addView(redMagicBottomBar, bottomLp);

        // Dynamically compute exact bottom clearance to prevent any viewport overlapping
        redMagicBottomBar.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int barHeight = bottom - top;
            if (barHeight > 0) {
                int desiredBottomMargin = barHeight + dp(14);
                int headerH = topStack.getHeight() > 0 ? topStack.getHeight() : dp(44);
                if (contentLp.bottomMargin != desiredBottomMargin || contentLp.topMargin != headerH) {
                    contentLp.topMargin = headerH;
                    contentLp.bottomMargin = desiredBottomMargin;
                    contentFrame.setLayoutParams(contentLp);
                }
            }
        });

        setupRedMagicListeners();
        isCarouselModeActive = (AppConfigStore.getDefaultSpaceMode(this) == 1);
        redMagicBottomBar.setViewMode(isCarouselModeActive);
        setGameSpaceMode(isLobbyModeActive);
        setContentView(mainContainer);

        refreshRedMagicGames();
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
            for (String pkg : com.rk.lavadashboard.gameprofile.GameProfileCatalog.loadCatalog(this).keySet()) {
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
        for (String pkg : com.rk.lavadashboard.gameprofile.GameProfileCatalog.loadCatalog(this).keySet()) {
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

            Button btnLaunchNow = createStyledButton("Play", 0xFF8B0000, 0xFFFFFFFF);
            btnLaunchNow.setTextSize(12);
            btnLaunchNow.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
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
        refreshRedMagicGames();
    }

    private View createRedMagicHeader() {
        int surface = ThemeManager.getSurfaceColor(this);
        int cardBg = ThemeManager.getCardBackgroundColor(this);
        int border = ThemeManager.getCardBorderColor(this);
        int accent = ThemeManager.getAccentColor(this);
        int secondary = ThemeManager.getAccentSecondary(this);
        int textPrimary = ThemeManager.getTextPrimary(this);
        int textSecondary = ThemeManager.getTextSecondary(this);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(14), dp(8), dp(14), dp(8));
        header.setBackgroundColor(surface);

        // Left: GAME TURBO // ULTRA Brand Lockup
        TextView logoTv = new TextView(this);
        logoTv.setText("GAME TURBO");
        logoTv.setTextColor(textPrimary);
        logoTv.setTextSize(15.5f);
        logoTv.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        logoTv.setLetterSpacing(0.12f);
        header.addView(logoTv);

        TextView tagTv = new TextView(this);
        tagTv.setText(" // ULTRA");
        tagTv.setTextColor(accent);
        tagTv.setTextSize(10.5f);
        tagTv.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        tagTv.setPadding(dp(2), 0, 0, 0);
        header.addView(tagTv);

        // 120Hz Theme-Synced Badge
        TextView hzBadge = new TextView(this);
        hzBadge.setText("120Hz");
        hzBadge.setTextColor(accent);
        hzBadge.setTextSize(9f);
        hzBadge.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        hzBadge.setPadding(dp(6), dp(2), dp(6), dp(2));
        GradientDrawable hzBg = new GradientDrawable();
        hzBg.setColor(Color.argb(36, Color.red(accent), Color.green(accent), Color.blue(accent)));
        hzBg.setCornerRadius(dp(6));
        hzBg.setStroke(dp(1), accent);
        hzBadge.setBackground(hzBg);
        LinearLayout.LayoutParams hzLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hzLp.setMargins(dp(8), 0, 0, 0);
        header.addView(hzBadge, hzLp);

        headerStatusPill = new LinearLayout(this);
        headerStatusPill.setOrientation(LinearLayout.HORIZONTAL);
        headerStatusPill.setGravity(Gravity.CENTER_VERTICAL);
        headerStatusPill.setPadding(dp(8), dp(4), dp(8), dp(4));
        headerStatusPill.setBackground(com.rk.lavadashboard.ui.UiMotionHelper.buildGlassCardDrawable(this, 9f, 1f));

        headerStatusDot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(textSecondary);
        headerStatusDot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(6), dp(6));
        dotLp.rightMargin = dp(5);
        headerStatusPill.addView(headerStatusDot, dotLp);

        headerStatusText = new TextView(this);
        headerStatusText.setText("STANDBY");
        headerStatusText.setTextColor(textSecondary);
        headerStatusText.setTextSize(9.5f);
        headerStatusText.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        headerStatusText.setSingleLine(true);
        headerStatusPill.addView(headerStatusText);

        com.rk.lavadashboard.ui.UiMotionHelper.attachPressSpring(headerStatusPill);
        headerStatusPill.setOnClickListener(v -> {
            com.rk.lavadashboard.ui.UiMotionHelper.hapticTick(v);
            if (redMagicBottomBar != null) {
                redMagicBottomBar.selectTab(false);
            } else {
                setGameSpaceMode(false);
            }
        });
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        statusLp.setMargins(dp(6), 0, 0, 0);
        header.addView(headerStatusPill, statusLp);

        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(0, 0, 1.0f));

        // Theme-matched Battery Icon + Percentage Pill
        int batLevel = 85;
        boolean isCharging = false;
        try {
            android.content.Intent batIntent = registerReceiver(null, new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
            if (batIntent != null) {
                int lvl = batIntent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
                int scale = batIntent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100);
                if (lvl >= 0 && scale > 0) batLevel = (lvl * 100) / scale;
                int status = batIntent.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1);
                isCharging = (status == android.os.BatteryManager.BATTERY_STATUS_CHARGING
                        || status == android.os.BatteryManager.BATTERY_STATUS_FULL);
            }
        } catch (Throwable ignored) {}

        LinearLayout batPill = new LinearLayout(this);
        batPill.setOrientation(LinearLayout.HORIZONTAL);
        batPill.setGravity(Gravity.CENTER_VERTICAL);
        batPill.setPadding(dp(8), dp(4), dp(8), dp(4));
        GradientDrawable batBg = new GradientDrawable();
        batBg.setColor(cardBg);
        batBg.setCornerRadius(dp(9));
        batBg.setStroke(dp(1), border);
        batPill.setBackground(batBg);

        View batIcon = new ThemeBatteryIconView(this, batLevel, isCharging, accent, textSecondary);
        LinearLayout.LayoutParams biLp = new LinearLayout.LayoutParams(dp(20), dp(11));
        biLp.rightMargin = dp(5);
        batPill.addView(batIcon, biLp);

        TextView tvBattery = new TextView(this);
        tvBattery.setText(batLevel + "%");
        tvBattery.setTextColor(textPrimary);
        tvBattery.setTextSize(10f);
        tvBattery.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        com.rk.lavadashboard.ui.UiMotionHelper.applyTabularNumbers(tvBattery);
        batPill.addView(tvBattery);

        LinearLayout.LayoutParams batLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(30));
        batLp.rightMargin = dp(6);
        com.rk.lavadashboard.ui.UiMotionHelper.attachPressSpring(batPill);
        batPill.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(this)) {
                com.rk.lavadashboard.haptics.HapticEngine.getInstance(this).click();
            }
            Intent intent = new Intent(this, com.rk.lavadashboard.ui.BatteryStatsActivity.class);
            startActivity(intent);
        });
        header.addView(batPill, batLp);

        // View Mode Switch Button ([::] Reactor <-> 3D Carousel)
        TextView btnGridSwitch = buildHeaderActionPill("[::]", accent, cardBg, border);
        com.rk.lavadashboard.ui.UiMotionHelper.attachPressSpring(btnGridSwitch);
        btnGridSwitch.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(this)) {
                com.rk.lavadashboard.haptics.HapticEngine.getInstance(this).click();
            }
            toggleGameSpaceViewMode();
        });
        LinearLayout.LayoutParams gsLp = new LinearLayout.LayoutParams(dp(38), dp(30));
        gsLp.rightMargin = dp(6);
        header.addView(btnGridSwitch, gsLp);

        // Plugin Library Button (RedMagic Two-Pane Customization Hub)
        TextView btnPlugins = buildHeaderActionPill("◈ PLUGINS", textPrimary, cardBg, border);
        btnPlugins.setPadding(dp(10), 0, dp(10), 0);
        com.rk.lavadashboard.ui.UiMotionHelper.attachPressSpring(btnPlugins);
        btnPlugins.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(this)) {
                com.rk.lavadashboard.haptics.HapticEngine.getInstance(this).click();
            }
            startActivity(new Intent(this, PluginLibraryActivity.class));
        });
        LinearLayout.LayoutParams plLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(30));
        plLp.rightMargin = dp(6);
        header.addView(btnPlugins, plLp);

        // Theme Switcher Icon Button
        Cyber3DIconView iconTheme = new Cyber3DIconView(this, Cyber3DIconView.TYPE_THEME, accent, secondary);
        LinearLayout.LayoutParams thLp = new LinearLayout.LayoutParams(dp(30), dp(30));
        thLp.rightMargin = dp(6);
        com.rk.lavadashboard.ui.UiMotionHelper.attachPressSpring(iconTheme);
        iconTheme.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(this)) {
                com.rk.lavadashboard.haptics.HapticEngine.getInstance(this).click();
            }
            ThemeManager.showThemeSelectionDialog(this, this::recreate);
        });
        header.addView(iconTheme, thLp);

        // Dedicated Settings Gear Button
        TextView btnSettings = buildHeaderActionPill("⚙", accent, cardBg, accent);
        btnSettings.setTextSize(14f);
        com.rk.lavadashboard.ui.UiMotionHelper.attachPressSpring(btnSettings);
        btnSettings.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(this)) {
                com.rk.lavadashboard.haptics.HapticEngine.getInstance(this).click();
            }
            startActivity(new Intent(this, SettingsActivity.class));
        });
        header.addView(btnSettings, new LinearLayout.LayoutParams(dp(34), dp(30)));

        return header;
    }

    private TextView buildHeaderActionPill(String label, int textColor, int bgColor, int strokeColor) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(textColor);
        tv.setTextSize(10f);
        tv.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(9));
        bg.setStroke(dp(1), strokeColor);
        tv.setBackground(bg);
        return tv;
    }

    private static final class ThemeBatteryIconView extends View {
        private final int level;
        private final int fillColor;
        private final int strokeColor;
        private final android.graphics.Paint strokePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint fillPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF bodyRect = new android.graphics.RectF();

        ThemeBatteryIconView(android.content.Context ctx, int level, boolean charging, int accentColor, int borderColor) {
            super(ctx);
            this.level = Math.max(0, Math.min(100, level));
            this.fillColor = (this.level <= 15 && !charging) ? 0xFFFF5252 : accentColor;
            this.strokeColor = borderColor;
            float d = ctx.getResources().getDisplayMetrics().density;
            strokePaint.setStyle(android.graphics.Paint.Style.STROKE);
            strokePaint.setStrokeWidth(1.3f * d);
            fillPaint.setStyle(android.graphics.Paint.Style.FILL);
        }

        @Override
        protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            float capW = Math.max(2f, w * 0.11f);
            float pad = strokePaint.getStrokeWidth();
            float bodyRight = w - capW - pad;

            strokePaint.setColor(strokeColor);
            bodyRect.set(pad, pad, bodyRight, h - pad);
            canvas.drawRoundRect(bodyRect, 3f, 3f, strokePaint);

            fillPaint.setColor(strokeColor);
            canvas.drawRoundRect(bodyRight + 1f, h * 0.28f, w - 0.5f, h * 0.72f, 2f, 2f, fillPaint);

            float innerPad = pad + 1.5f;
            float maxFillW = Math.max(0f, (bodyRight - innerPad) - innerPad);
            float fillW = maxFillW * (level / 100f);
            if (fillW > 1f) {
                fillPaint.setColor(fillColor);
                canvas.drawRoundRect(innerPad, innerPad, innerPad + fillW, h - innerPad, 1.5f, 1.5f, fillPaint);
            }
        }
    }

    private void setupRedMagicListeners() {
        redMagicBottomBar.setOnActionListener(new RedMagicBottomBar.OnBottomBarActionListener() {
            @Override
            public void onTabSelected(boolean isGameLobby) {
                com.rk.lavadashboard.ui.UiMotionHelper.hapticTick(redMagicBottomBar);
                setGameSpaceMode(isGameLobby);
            }

            @Override
            public void onToggleCoolingFan() {
                int nextMode = (PerformanceGovernor.currentMode == PerformanceGovernor.MODE_TURBO)
                        ? PerformanceGovernor.MODE_BALANCED : PerformanceGovernor.MODE_TURBO;
                PerformanceGovernor.setMode(MainActivity.this, nextMode);
                redMagicBottomBar.setCoolingFanActive(nextMode == PerformanceGovernor.MODE_TURBO);
                updateDashboardState();
            }

            @Override
            public void onToggleRainbowRibbon() {
                DisplayColorManager.showDisplayColorDialog(MainActivity.this, () -> updateDashboardState());
            }

            @Override
            public void onToggleShieldNotification() {
                boolean enabled = NotificationBlockerHelper.toggleBlocker(MainActivity.this);
                redMagicBottomBar.setShieldActive(enabled);
                updateDashboardState();
                Toast.makeText(MainActivity.this,
                        enabled ? "Gaming Shield: ACTIVE" : "Gaming Shield: OFF", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onToggleBlockCalls() {
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if (nm != null && Build.VERSION.SDK_INT >= 24 && nm.isNotificationPolicyAccessGranted()) {
                    int curr = nm.getCurrentInterruptionFilter();
                    boolean mute = (curr == NotificationManager.INTERRUPTION_FILTER_ALL);
                    nm.setInterruptionFilter(mute ? NotificationManager.INTERRUPTION_FILTER_PRIORITY : NotificationManager.INTERRUPTION_FILTER_ALL);
                    Toast.makeText(MainActivity.this, mute ? "Calls & Alerts Muted during Game" : "Calls Restored", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(MainActivity.this, "Grant DND permission to mute calls", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onToggleViewMode() {
                toggleGameSpaceViewMode();
            }

            @Override
            public void onOpenAudioEq() {
                EsportsAudioEngine.showAudioEngineDialog(MainActivity.this);
            }

            @Override
            public void onToggleTabletFov() {
                GamingDpiManager.showDpiSelectionDialog(MainActivity.this);
            }

            @Override
            public void onOpenThemeSelector() {
                ThemeManager.showThemeSelectionDialog(MainActivity.this, () -> recreate());
            }

            @Override
            public void onOpenDisplayColorSelector() {
                DisplayColorManager.showDisplayColorDialog(MainActivity.this, () -> updateDashboardState());
            }
        });

        redMagicCarouselView.setOnCarouselActionListener(new RedMagicCarouselView.OnCarouselActionListener() {
            @Override
            public void onGameLaunch(RedMagicGameModel game) {
                if (game != null && game.packageName != null) {
                    GameTurboLaunchOverlay.launchGameWithOverdrive(MainActivity.this, game.packageName, game.title, game.icon);
                }
            }

            @Override
            public void onGameConfigure(RedMagicGameModel game) {
                if (game != null && game.packageName != null) {
                    com.rk.lavadashboard.haptics.HapticEngine.getInstance(MainActivity.this).click();
                    Intent intent = new Intent(MainActivity.this, com.rk.lavadashboard.gameprofile.GameProfileActivity.class);
                    intent.putExtra("package_name", game.packageName);
                    intent.putExtra("game_title", game.title);
                    startActivity(intent);
                }
            }

            @Override
            public void onAddGameRequested() {
                com.rk.lavadashboard.haptics.HapticEngine.getInstance(MainActivity.this).click();
                showAddGameDialog();
            }
        });

        redMagicReactorView.setOnReactorActionListener(new RedMagicReactorView.OnReactorActionListener() {
            @Override
            public void onGameLaunch(RedMagicGameModel game) {
                if (game != null && game.packageName != null) {
                    com.rk.lavadashboard.haptics.HapticEngine.getInstance(MainActivity.this).heavyClick();
                    GameTurboLaunchOverlay.launchGameWithOverdrive(MainActivity.this, game.packageName, game.title, game.icon);
                }
            }

            @Override
            public void onGameConfigure(RedMagicGameModel game) {
                if (game != null && game.packageName != null) {
                    com.rk.lavadashboard.haptics.HapticEngine.getInstance(MainActivity.this).click();
                    Intent intent = new Intent(MainActivity.this, com.rk.lavadashboard.gameprofile.GameProfileActivity.class);
                    intent.putExtra("package_name", game.packageName);
                    intent.putExtra("game_title", game.title);
                    startActivity(intent);
                }
            }
        });
    }

    private void setGameSpaceMode(boolean isLobby) {
        isLobbyModeActive = isLobby;
        if (isLobby) {
            superBaseScrollView.setVisibility(View.GONE);
            if (isCarouselModeActive) {
                redMagicCarouselView.setVisibility(View.VISIBLE);
                redMagicReactorView.setVisibility(View.GONE);
            } else {
                redMagicCarouselView.setVisibility(View.GONE);
                redMagicReactorView.setVisibility(View.VISIBLE);
            }
        } else {
            redMagicCarouselView.setVisibility(View.GONE);
            redMagicReactorView.setVisibility(View.GONE);
            superBaseScrollView.setVisibility(View.VISIBLE);
        }
    }

    private void toggleGameSpaceViewMode() {
        isCarouselModeActive = !isCarouselModeActive;
        getSharedPreferences("lava_ui_prefs", MODE_PRIVATE).edit().putBoolean("key_carousel_mode", isCarouselModeActive).apply();
        redMagicBottomBar.setViewMode(isCarouselModeActive);
        if (isLobbyModeActive) {
            redMagicCarouselView.setVisibility(isCarouselModeActive ? View.VISIBLE : View.GONE);
            redMagicReactorView.setVisibility(isCarouselModeActive ? View.GONE : View.VISIBLE);
        }
        Toast.makeText(this, isCarouselModeActive ? "Mode: 3D Cover Flow Carousel" : "Mode: Central Reactor Dial HUD", Toast.LENGTH_SHORT).show();
    }

    private List<RedMagicGameModel> loadRedMagicGamesList() {
        List<RedMagicGameModel> list = new ArrayList<>();
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        Set<String> autoGames = new HashSet<>(prefs.getStringSet(KEY_AUTO_GAMES, new HashSet<>()));
        PackageManager pm = getPackageManager();

        Set<String> candidatePackages = new HashSet<>(autoGames);
        for (String pkg : DEFAULT_KNOWN_GAMES) {
            try {
                pm.getPackageInfo(pkg, 0);
                candidatePackages.add(pkg);
            } catch (Exception ignored) {}
        }
        for (String pkg : com.rk.lavadashboard.gameprofile.GameProfileCatalog.loadCatalog(this).keySet()) {
            try {
                pm.getPackageInfo(pkg, 0);
                candidatePackages.add(pkg);
            } catch (Exception ignored) {}
        }

        List<String> sortedList = new ArrayList<>(candidatePackages);
        Collections.sort(sortedList);

        for (String pkg : sortedList) {
            String appName = pkg;
            Drawable appIcon = null;
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                appName = pm.getApplicationLabel(ai).toString();
                appIcon = pm.getApplicationIcon(ai);
            } catch (Exception ignored) {}

            RedMagicGameModel model = new RedMagicGameModel(pkg, appName, appIcon);
            model.isAutoLaunch = autoGames.contains(pkg);
            list.add(model);
        }
        return list;
    }

    private String getSelectedGamePackage() {
        RedMagicGameModel primary = isCarouselModeActive
                ? (redMagicCarouselView != null ? redMagicCarouselView.getSelectedGame() : null)
                : (redMagicReactorView != null ? redMagicReactorView.getSelectedGame() : null);
        if (primary == null) {
            primary = redMagicCarouselView != null ? redMagicCarouselView.getSelectedGame() : null;
        }
        if (primary == null) {
            primary = redMagicReactorView != null ? redMagicReactorView.getSelectedGame() : null;
        }
        if (primary == null || primary.packageName == null || primary.packageName.trim().isEmpty()) {
            return null;
        }
        return primary.packageName.trim();
    }

    private void refreshRedMagicGames() {
        List<RedMagicGameModel> list = loadRedMagicGamesList();
        if (redMagicCarouselView != null) {
            redMagicCarouselView.setGames(list);
        }
        if (redMagicReactorView != null) {
            redMagicReactorView.setGames(list);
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

    private boolean requireProOrTrial(String expiredMsg) {
        if (com.rk.lavadashboard.billing.EntitlementManager.isProOrTrialActive(this)) {
            return true;
        }
        Toast.makeText(this, expiredMsg, Toast.LENGTH_SHORT).show();
        com.rk.lavadashboard.billing.EntitlementManager.openUnlockScreen(this);
        return false;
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
            int sysBar = ThemeManager.getBackgroundColor(this);
            w.setStatusBarColor(sysBar);
            w.setNavigationBarColor(sysBar);
            if (Build.VERSION.SDK_INT >= 23) {
                WindowManager.LayoutParams lp = w.getAttributes();
                lp.preferredRefreshRate = 120.0f;
                android.view.Display display = getWindowManager().getDefaultDisplay();
                for (android.view.Display.Mode mode : display.getSupportedModes()) {
                    if (mode.getRefreshRate() >= 119.0f) {
                        lp.preferredDisplayModeId = mode.getModeId();
                        break;
                    }
                }
                w.setAttributes(lp);
            }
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

        // Live Thermal Section Update - sampled asynchronously to keep UI thread at 120Hz
        new Thread(() -> {
            try {
                com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine engine =
                        com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine.getInstance(MainActivity.this);
                com.rk.lavadashboard.telemetry.engine.HardwareTelemetryEngine.LiveMetrics m = engine.sampleMetrics();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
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
                    }

                    // Battery Temp
                    try {
                        Intent battIntent = registerReceiver(null, new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                        if (battIntent != null) {
                            int battTenths = battIntent.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 0);
                            float battC = battTenths / 10f;
                            setBadge(badgeThermalBatt, String.format(java.util.Locale.US, "%.1f °C", battC),
                                    battC >= 45f ? 0xFFFF1744 : battC >= 40f ? 0xFFFFB74D : 0xFF00E676);
                        }
                    } catch (Throwable ignored) {}

                    // Thermal Throttling State
                    PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                    if (Build.VERSION.SDK_INT >= 29 && pm != null) {
                        int status = pm.getCurrentThermalStatus();
                        String[] statusNames = {"NONE (Safe)", "LIGHT", "MODERATE", "SEVERE (Throttling)", "CRITICAL", "EMERGENCY", "SHUTDOWN"};
                        int color = status >= 3 ? 0xFFFF1744 : status >= 1 ? 0xFFFFB74D : 0xFF00E676;
                        setBadge(badgeThermalRisk, statusNames[Math.min(status, statusNames.length - 1)], color);
                    }
                });
            } catch (Throwable ignored) {}
        }).start();
    }

    private final Runnable refreshCollector = new Runnable() {
        @Override public void run() {
            refreshCollectorLabels();
            statusHandler.postDelayed(this, 1500);
        }
    };

    @Override protected void onPause() {
        stopStatusDotPulses();
        if (redMagicReactorView != null) redMagicReactorView.pauseAnimations();
        if (redMagicCarouselView != null) redMagicCarouselView.pauseAnimations();
        statusHandler.removeCallbacks(refreshCollector);
        if (blockerReceiverRegistered) {
            try {
                unregisterReceiver(blockerReceiver);
            } catch (Exception ignored) {}
            blockerReceiverRegistered = false;
        }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (lastAppliedTheme != -1 && (
                lastAppliedTheme != ThemeManager.getActiveTheme(this)
                || lastAppliedFont != ThemeManager.getFontMode(this)
                || lastAppliedReactorCards != AppConfigStore.getReactorVisibleCardCount(this))) {
            recreate();
            return;
        }
        if (redMagicReactorView != null) redMagicReactorView.resumeAnimations();
        if (redMagicCarouselView != null) redMagicCarouselView.resumeAnimations();
        if (!blockerReceiverRegistered) {
            try {
                android.content.IntentFilter f = new android.content.IntentFilter();
                f.addAction(NotificationBlockerHelper.ACTION_NOTIFICATION_BLOCKED);
                f.addAction(NotificationBlockerHelper.ACTION_BLOCKER_SETTINGS_CHANGED);
                if (Build.VERSION.SDK_INT >= 34) {
                    registerReceiver(blockerReceiver, f, android.content.Context.RECEIVER_NOT_EXPORTED);
                } else {
                    registerReceiver(blockerReceiver, f);
                }
                blockerReceiverRegistered = true;
            } catch (Exception ignored) {}
        }
        populateGamesList();
        updateDashboardState();
        statusHandler.post(refreshCollector);
        if (AppConfigStore.getBoolean(this, AppConfigStore.KEY_SETUP_COMPLETED, false)
                && !AppConfigStore.getBoolean(this, AppConfigStore.KEY_DIAGNOSTICS_CONSENT_ASKED, false)
                && (diagnosticsConsentDialog == null || !diagnosticsConsentDialog.isShowing())) {
            diagnosticsConsentDialog = com.rk.lavadashboard.telemetry.HardwareDiagnosticsReporter.showConsentDialogIfNeeded(this);
        }
    }

    private void showExitConfirmDialog() {
        if (isFinishing() || isDestroyed()) return;
        if (exitDialog != null && exitDialog.isShowing()) return;

        final boolean hudRunning = OverlayService.isRunning;
        int surface = ThemeManager.getSurfaceColor(this);
        int cardBg = ThemeManager.getCardBackgroundColor(this);
        int border = ThemeManager.getCardBorderColor(this);
        int textPri = ThemeManager.getTextPrimary(this);
        int textSec = ThemeManager.getTextSecondary(this);
        int accent = ThemeManager.getAccentColor(this);
        int onAccent = ThemeManager.getOnAccentTextColor(this);

        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(18));

        GradientDrawable cardBgDrawable = new GradientDrawable();
        cardBgDrawable.setColor(cardBg);
        cardBgDrawable.setCornerRadius(dp(16));
        cardBgDrawable.setStroke(dp(1.5f), accent);
        card.setBackground(cardBgDrawable);

        TextView titleTv = new TextView(this);
        titleTv.setText("EXIT GAME TURBO ULTRA?");
        titleTv.setTextColor(textPri);
        titleTv.setTextSize(15.5f);
        titleTv.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        titleTv.setLetterSpacing(0.04f);
        card.addView(titleTv);

        TextView msgTv = new TextView(this);
        msgTv.setText(hudRunning
                ? "Closing will stop the active HUD overlay and background monitoring service."
                : "Do you want to close Game Turbo Ultra?");
        msgTv.setTextColor(textSec);
        msgTv.setTextSize(13f);
        msgTv.setTypeface(ThemeManager.getTypeface(this, Typeface.NORMAL));
        msgTv.setPadding(0, dp(10), 0, dp(18));
        card.addView(msgTv);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView btnCancel = buildExitDialogAction("CANCEL", surface, border, textPri);
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cancelLp.setMargins(0, 0, dp(8), 0);
        btnRow.addView(btnCancel, cancelLp);

        final TextView btnKeepHud;
        final GradientDrawable keepHudDrawable;
        if (hudRunning) {
            btnKeepHud = buildExitDialogAction("KEEP HUD", surface, accent, accent);
            keepHudDrawable = (GradientDrawable) btnKeepHud.getBackground();
            btnKeepHud.setOnClickListener(v -> {
                dialog.dismiss();
                moveTaskToBack(true);
            });
            LinearLayout.LayoutParams keepLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            keepLp.setMargins(0, 0, dp(8), 0);
            btnRow.addView(btnKeepHud, keepLp);
        } else {
            btnKeepHud = null;
            keepHudDrawable = null;
        }

        TextView btnClose = buildExitDialogAction("CLOSE APP", accent, accent, onAccent);
        final GradientDrawable closeDrawable = (GradientDrawable) btnClose.getBackground();
        btnClose.setOnClickListener(v -> {
            dialog.dismiss();
            stopService(new Intent(MainActivity.this, OverlayService.class));
            GameTurboTileService.requestTileSync(MainActivity.this);
            finishAndRemoveTask();
        });
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnRow.addView(btnClose, closeLp);

        card.addView(btnRow);

        android.widget.ScrollView scroller = new android.widget.ScrollView(this);
        scroller.setFillViewport(true);
        scroller.addView(card, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(scroller);

        final android.animation.ValueAnimator rgbAnimator = ThemeManager.isRgbTheme(this)
                ? ThemeManager.createRgbHueAnimator(this, anim -> {
                    float hue = (float) anim.getAnimatedValue();
                    int dynAccent = ThemeManager.getRgbSpectrumColor(hue);
                    cardBgDrawable.setStroke(dp(1.5f), dynAccent);
                    closeDrawable.setColor(dynAccent);
                    closeDrawable.setStroke(dp(1), dynAccent);
                    if (keepHudDrawable != null && btnKeepHud != null) {
                        keepHudDrawable.setStroke(dp(1), dynAccent);
                        btnKeepHud.setTextColor(dynAccent);
                    }
                })
                : null;
        if (rgbAnimator != null) {
            rgbAnimator.start();
        }

        dialog.setOnDismissListener(d -> {
            if (rgbAnimator != null) {
                rgbAnimator.cancel();
            }
            if (exitDialog == d) {
                exitDialog = null;
            }
        });

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int dialogW = Math.min(screenW - dp(32), Math.max(dp(280), Math.min(dp(460), (int) (screenW * 0.62f))));
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            window.setLayout(dialogW, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        exitDialog = dialog;
        dialog.show();
    }

    private TextView buildExitDialogAction(String label, int fillColor, int strokeColor, int textColor) {
        TextView btn = new TextView(this);
        btn.setText(label);
        btn.setTextColor(textColor);
        btn.setTextSize(11.5f);
        btn.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        btn.setGravity(Gravity.CENTER);
        btn.setSingleLine(true);
        btn.setMinHeight(dp(40));
        btn.setPadding(dp(10), dp(9), dp(10), dp(9));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fillColor);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), strokeColor);
        btn.setBackground(bg);
        return btn;
    }

    @Override
    protected void onDestroy() {
        stopStatusDotPulses();
        if (exitDialog != null) {
            try {
                exitDialog.dismiss();
            } catch (Throwable ignored) {}
            exitDialog = null;
        }
        if (diagnosticsConsentDialog != null) {
            try {
                diagnosticsConsentDialog.dismiss();
            } catch (Throwable ignored) {}
            diagnosticsConsentDialog = null;
        }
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
        boolean locked = OverlayService.isTouchLocked.get();
        boolean crosshair = OverlayService.isCrosshairActive.get();

        int accent = ThemeManager.getAccentColor(this);
        int textSec = ThemeManager.getTextSecondary(this);

        setBadge(badgeOverlay, overlayOk ? "GRANTED" : "REQUIRED", overlayOk ? 0xFF00E676 : 0xFFFF5252);
        setBadge(badgeNotif, notifOk ? "GRANTED" : "NOT GRANTED", notifOk ? 0xFF00E676 : 0xFFFFB74D);
        setBadge(badgeBattery, batteryOk ? "UNRESTRICTED" : "OPTIMIZED", batteryOk ? 0xFF00E676 : 0xFFFFB74D);
        setBadge(badgeService, running ? (locked ? "ACTIVE (LOCKED)" : "ACTIVE") : "STOPPED",
                running ? accent : textSec);
        setBadge(badgeCrosshair, crosshair ? "ACTIVE (CENTER)" : "OFF",
                crosshair ? 0xFF00E676 : textSec);

        if (redMagicBottomBar != null) {
            redMagicBottomBar.setCoolingFanActive(PerformanceGovernor.currentMode == PerformanceGovernor.MODE_TURBO);
            redMagicBottomBar.setShieldActive(NotificationBlockerHelper.isBlockerEnabled(this));
        }

        // Performance Mode Badge
        switch (PerformanceGovernor.currentMode) {
            case PerformanceGovernor.MODE_TURBO:
                setBadge(badgePerfMode, " TURBO selected", 0xFFFF1744);
                break;
            case PerformanceGovernor.MODE_ECO:
                setBadge(badgePerfMode, " ECO (60Hz Capped)", 0xFF00E676);
                break;
            default:
                setBadge(badgePerfMode, " BALANCED (Dynamic)", accent);
                break;
        }

        boolean elevated = com.rk.lavadashboard.telemetry.privilege.PrivilegeManager.getInstance(this).isElevated();
        updateLiveStatusDots(running, elevated);
        String shizukuSuffix = elevated ? "" : " (NEEDS SHIZUKU)";

        // Gaming DPI Badge & Button
        int currentDpi = GamingDpiManager.getActiveDpi(this);
        boolean isCustomDpi = (currentDpi != GamingDpiManager.DEFAULT_DPI);
        setBadge(badgeTabletFov, currentDpi + " DPI • " + GamingDpiManager.getDpiDescription(currentDpi),
                isCustomDpi ? 0xFF00E676 : textSec);
        styleButton(btnTabletFov, "CONFIGURE GAMING DPI (" + currentDpi + " DPI)" + shizukuSuffix, 0xFF172338, accent);

        // Render Downscaler Badge & Button
        boolean isDownscale = PerformanceGovernor.isDownscaleActive;
        int downscalePct = Math.round(PerformanceGovernor.downscaleValue * 100f);
        setBadge(badgeDownscale, isDownscale ? "ACTIVE (" + downscalePct + "% Render Scale)" : "OFF (100% Native)",
                isDownscale ? accent : textSec);
        if (isDownscale) {
            styleButton(btnToggleDownscale, "DISABLE RENDER SCALE (RESTORE NATIVE)", 0xFF37474F, 0xFFFF8A80);
        } else {
            styleButton(btnToggleDownscale, "GAME MANAGER RENDER SCALE (" + downscalePct + "% TARGET)" + shizukuSuffix, 0xFF172338, 0xFF80D8FF);
        }
        btnSelectDownscaleLevel.setText("CONFIGURE RENDER SCALE (90% / 85% / 75%)" + shizukuSuffix);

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
        setBadge(badgeNotifShield, shieldEnabled ? (onlyGaming ? "ARMED (DURING GAMING)" : "ARMED (ALWAYS)") : "OFF", shieldEnabled ? 0xFF00E676 : textSec);
        setBadge(badgeNotifMode, blockAll ? "BLOCK ALL APPS" : "BLOCK SELECTED (" + blockedCount + " APPS)", accent);
        setBadge(badgeNotifCount, totalSilenced + " SILENCED", totalSilenced > 0 ? 0xFFFFD54F : textSec);

        if (shieldEnabled) {
            styleButton(btnToggleShield, "DISABLE NOTIFICATION SHIELD", 0xFF37474F, 0xFFFF8A80);
        } else {
            styleButton(btnToggleShield, "ENABLE NOTIFICATION SHIELD", 0xFF00C853, 0xFFFFFFFF);
        }

        styleButton(btnSelectApps, "SELECT APPS TO BLOCK (" + blockedCount + " APPS SELECTED)", 0xFF172338, accent);
        styleButton(btnToggleMode, blockAll ? "MODE: BLOCK ALL APPS (TAP TO SWITCH)" : "MODE: BLOCK SELECTED APPS (" + blockedCount + " APPS)", 0xFF172338, accent);
        styleButton(btnToggleOnlyGaming, onlyGaming ? "TRIGGER: ONLY WHILE GAMING" : "TRIGGER: ALWAYS ON", 0xFF172338, accent);
        styleButton(btnViewBlockedLog, "VIEW BLOCKED NOTIFICATIONS LOG (" + totalSilenced + " RECORDED)", 0xFF172338, accent);

        // Network Booster State
        boolean netBoostOn = NetworkGovernor.isNetworkBoostEnabled(this);
        int dnsMode = NetworkGovernor.getDnsMode(this);
        setBadge(badgeNetBoost, netBoostOn ? "ACTIVE (LOW LATENCY LOCK)" : "OFF", netBoostOn ? 0xFF00E676 : textSec);
        setBadge(badgeNetDns, NetworkGovernor.getDnsLabel(dnsMode), accent);

        if (netBoostOn) {
            styleButton(btnToggleNetBoost, "DISABLE NETWORK BOOSTER", 0xFF37474F, 0xFFFF8A80);
        } else {
            styleButton(btnToggleNetBoost, "ENABLE NETWORK BOOSTER (LOW PING)", 0xFF00C853, 0xFFFFFFFF);
        }

        // Game telemetry & Privilege State
        com.rk.lavadashboard.telemetry.privilege.PrivilegeManager pmgr =
                com.rk.lavadashboard.telemetry.privilege.PrivilegeManager.getInstance(this);
        com.rk.lavadashboard.telemetry.privilege.PrivilegeMode pmode = pmgr.getCurrentMode();
        if (pmode == com.rk.lavadashboard.telemetry.privilege.PrivilegeMode.BASIC_API) {
            pmode = pmgr.detectHighestTier();
        }
        switch (pmode) {
            case ROOT:
                setBadge(badgePrivilegeTier, "ROOT (UID 0 - FULL HARDWARE ACCESS)", 0xFFFF1744);
                break;
            case BUILT_IN_ADB:
                setBadge(badgePrivilegeTier, "BUILT-IN WIRELESS ADB (UID 2000)", 0xFF00E676);
                break;
            case SHIZUKU:
                setBadge(badgePrivilegeTier, "SHIZUKU (UID 2000 BINDER)", accent);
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

        int dlgSurface = ThemeManager.getSurfaceColor(this);
        int dlgCard = ThemeManager.getCardBackgroundColor(this);
        int dlgAccent = ThemeManager.getAccentColor(this);
        int dlgTextPrimary = ThemeManager.getTextPrimary(this);
        int dlgTextSecondary = ThemeManager.getTextSecondary(this);

        ScrollView dialogScroll = new ScrollView(this);
        LinearLayout dialogView = new LinearLayout(this);
        dialogView.setOrientation(LinearLayout.VERTICAL);
        dialogView.setPadding(dp(20), dp(16), dp(20), dp(16));
        dialogView.setBackgroundColor(dlgSurface);
        dialogScroll.addView(dialogView);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Game telemetry");
        tvTitle.setTextColor(dlgTextPrimary);
        tvTitle.setTextSize(16f);
        tvTitle.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        dialogView.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText("Connect the USB collector to measure game frames and temperatures. FPS appears when the foreground game presents frames.");
        tvSub.setTextColor(dlgTextSecondary);
        tvSub.setTextSize(12f);
        tvSub.setPadding(0, dp(4), 0, dp(10));
        dialogView.addView(tvSub);

        // Live Tier Status
        TextView tvRoot = new TextView(this);
        tvRoot.setText("Root access   " + (current == com.rk.lavadashboard.telemetry.privilege.PrivilegeMode.ROOT ? "Active" : "Inactive"));
        tvRoot.setTextColor(current == com.rk.lavadashboard.telemetry.privilege.PrivilegeMode.ROOT ? 0xFF00E676 : dlgTextSecondary);
        tvRoot.setTextSize(12f);
        dialogView.addView(tvRoot);

        TextView tvAdb = new TextView(this);
        tvAdb.setText(CollectorSamples.latest() != null ? "USB collector   Connected" : "USB collector   Waiting for a sample");
        tvAdb.setTextColor(current == com.rk.lavadashboard.telemetry.privilege.PrivilegeMode.BUILT_IN_ADB ? 0xFF00E676 : dlgTextSecondary);
        tvAdb.setTextSize(12f);
        dialogView.addView(tvAdb);

        TextView tvShizuku = new TextView(this);
        tvShizuku.setText("Shizuku   " + (current == com.rk.lavadashboard.telemetry.privilege.PrivilegeMode.SHIZUKU ? "Active" : "Inactive"));
        tvShizuku.setTextColor(current == com.rk.lavadashboard.telemetry.privilege.PrivilegeMode.SHIZUKU ? 0xFF00E676 : dlgTextSecondary);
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
        tvPcHeader.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        dialogView.addView(tvPcHeader);

        TextView tvPcDesc = new TextView(this);
        tvPcDesc.setText("Enable USB debugging, connect your phone, then run this command on your PC. Repeat after a restart.");
        tvPcDesc.setTextColor(dlgTextSecondary);
        tvPcDesc.setTextSize(11f);
        tvPcDesc.setPadding(0, dp(2), 0, dp(6));
        dialogView.addView(tvPcDesc);

        String pcCmd = pmgr.getPcUsbActivationCommand();
        TextView tvCmdBox = new TextView(this);
        tvCmdBox.setText(pcCmd);
        tvCmdBox.setTextColor(dlgAccent);
        tvCmdBox.setTextSize(11f);
        tvCmdBox.setTypeface(Typeface.MONOSPACE);
        tvCmdBox.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable cmdBg = new GradientDrawable();
        cmdBg.setColor(dlgCard);
        cmdBg.setCornerRadius(dp(8));
        cmdBg.setStroke(dp(1), dlgAccent);
        tvCmdBox.setBackground(cmdBg);
        LinearLayout.LayoutParams cmdLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cmdLp.setMargins(0, 0, 0, dp(8));
        dialogView.addView(tvCmdBox, cmdLp);

        Button btnCopyPcCmd = createStyledButton("Copy USB command", dlgCard, dlgAccent);
        btnCopyPcCmd.setOnClickListener(v -> {
            android.content.ClipboardManager cb = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cb != null) {
                cb.setPrimaryClip(android.content.ClipData.newPlainText("LavaAdbCmd", pcCmd));
                Toast.makeText(this, "Copied PC ADB command to clipboard!", Toast.LENGTH_SHORT).show();
            }
        });
        dialogView.addView(btnCopyPcCmd, buttonLayoutParams());

        Button btnCheckDaemon = createStyledButton("Check connection", dlgCard, 0xFF00E676);
        dialogView.addView(btnCheckDaemon, buttonLayoutParams());

        // ============================================================
        // METHOD 2: WIRELESS DEBUGGING (NO PC REQUIRED)
        // ============================================================
        TextView tvPairHeader = new TextView(this);
        tvPairHeader.setText("Wireless debugging");
        tvPairHeader.setTextColor(dlgAccent);
        tvPairHeader.setTextSize(12f);
        tvPairHeader.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        tvPairHeader.setPadding(0, dp(8), 0, 0);
        dialogView.addView(tvPairHeader);

        TextView tvPairDesc = new TextView(this);
        tvPairDesc.setText("On the same Wi-Fi, open Wireless debugging in Developer options. Choose Pair device with pairing code. On your computer run adb pair IP:PAIRING_PORT and enter the code there. Then run adb connect IP:CONNECTION_PORT using the address on the main Wireless debugging screen. Run the collector command over that connection.");
        tvPairDesc.setTextColor(dlgTextSecondary);
        tvPairDesc.setTextSize(13f);
        tvPairDesc.setPadding(0, dp(4), 0, dp(8));
        dialogView.addView(tvPairDesc);

        Button btnDevOpts = createStyledButton("Open developer options", dlgCard, dlgAccent);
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
                new android.graphics.drawable.ColorDrawable(dlgSurface));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(dlgAccent);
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
                .setNegativeButton("Share Card", (d, w) ->
                        com.rk.lavadashboard.benchmark.BenchmarkCardRenderer.shareLastMatchCard(this))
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

    private void showDownscaleDialog(final String targetPkg) {
        String[] options = {
                "90% -- High Quality (~15% GPU relief, crisp text)",
                "85% -- Ultra Balanced (~25% GPU relief, Recommended)",
                "75% -- Max Performance (~40% GPU relief, Highest FPS)"
        };
        float[] scales = {
                PerformanceGovernor.DOWNSCALE_HIGH,
                PerformanceGovernor.DOWNSCALE_ULTRA,
                PerformanceGovernor.DOWNSCALE_PERF
        };
        int currentIdx = 1; // default 85%
        if (Math.abs(PerformanceGovernor.downscaleValue - PerformanceGovernor.DOWNSCALE_HIGH) < 0.01f) currentIdx = 0;
        else if (Math.abs(PerformanceGovernor.downscaleValue - PerformanceGovernor.DOWNSCALE_PERF) < 0.01f) currentIdx = 2;

        new AlertDialog.Builder(this)
                .setTitle("Select FSR Render Scale")
                .setSingleChoiceItems(options, currentIdx, (dialog, which) -> {
                    PerformanceGovernor.downscaleValue = scales[which];
                    if (!PerformanceGovernor.isDownscaleActive) {
                        PerformanceGovernor.toggleRenderDownscale(MainActivity.this, targetPkg);
                    } else {
                        PerformanceGovernor.setDownscaleLevel(MainActivity.this, targetPkg, scales[which]);
                    }
                    updateDashboardState();
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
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
        String targetPkg = getSelectedGamePackage();
        CrosshairOverlayView.showCustomizerDialog(this, targetPkg, cfg -> {
            if (OverlayService.activeInstance != null) {
                OverlayService.activeInstance.applyLiveCrosshairConfig(cfg);
            }
            return kotlin.Unit.INSTANCE;
        });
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
        float strokeDp = strokeWidth > 0 ? Math.max(1f, strokeWidth / getResources().getDisplayMetrics().density) : 1.2f;
        card.setBackground(com.rk.lavadashboard.ui.UiMotionHelper.buildGlassCardDrawable(this, 16f, strokeDp));
        return card;
    }

    private View attachStatusDotToBadge(TextView badge) {
        if (badge == null || !(badge.getParent() instanceof LinearLayout)) return null;
        LinearLayout row = (LinearLayout) badge.getParent();
        int idx = row.indexOfChild(badge);
        if (idx < 0) return null;
        View dot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(ThemeManager.getTextSecondary(this));
        dot.setBackground(dotBg);
        dot.setVisibility(View.GONE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(6), dp(6));
        lp.gravity = Gravity.CENTER_VERTICAL;
        lp.setMargins(dp(8), 0, 0, 0);
        row.addView(dot, idx, lp);
        return dot;
    }

    private void stopStatusDotPulses() {
        if (headerStatusPulseAnim != null) {
            headerStatusPulseAnim.cancel();
            headerStatusPulseAnim = null;
        }
        if (headerStatusDot != null) {
            headerStatusDot.setAlpha(1f);
        }
        if (serviceStatusPulseAnim != null) {
            serviceStatusPulseAnim.cancel();
            serviceStatusPulseAnim = null;
        }
        if (serviceStatusDot != null) {
            serviceStatusDot.setAlpha(1f);
        }
    }

    private void updateLiveStatusDots(boolean hudRunning, boolean shizukuElevated) {
        stopStatusDotPulses();
        int accent = ThemeManager.getAccentColor(this);
        int secondary = ThemeManager.getAccentSecondary(this);
        int textSec = ThemeManager.getTextSecondary(this);

        if (headerStatusDot != null && headerStatusText != null) {
            boolean active = hudRunning || shizukuElevated;
            int dotColor = hudRunning ? accent : (shizukuElevated ? secondary : textSec);
            if (headerStatusDot.getBackground() instanceof GradientDrawable) {
                ((GradientDrawable) headerStatusDot.getBackground()).setColor(dotColor);
            }
            headerStatusText.setText(hudRunning ? "HUD LIVE" : (shizukuElevated ? "SHIZUKU" : "STANDBY"));
            headerStatusText.setTextColor(active ? ThemeManager.getTextPrimary(this) : textSec);
            if (active) {
                headerStatusPulseAnim = com.rk.lavadashboard.ui.UiMotionHelper.startBreathingPulse(headerStatusDot);
            }
        }

        if (serviceStatusDot != null) {
            if (hudRunning) {
                if (serviceStatusDot.getBackground() instanceof GradientDrawable) {
                    ((GradientDrawable) serviceStatusDot.getBackground()).setColor(accent);
                }
                serviceStatusDot.setVisibility(View.VISIBLE);
                serviceStatusPulseAnim = com.rk.lavadashboard.ui.UiMotionHelper.startBreathingPulse(serviceStatusDot);
            } else {
                serviceStatusDot.setVisibility(View.GONE);
            }
        }
    }

    private View createSectionHeader(String title, int iconType, int primaryColor, int secondaryColor) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 0, 0, dp(10));

        int accent = ThemeManager.getAccentColor(this);
        int secondary = ThemeManager.getAccentSecondary(this);
        Cyber3DIconView icon = new Cyber3DIconView(this, iconType, accent, secondary);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(32), dp(32));
        iLp.setMargins(0, 0, dp(10), 0);
        row.addView(icon, iLp);

        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(ThemeManager.getTextPrimary(this));
        tv.setTextSize(12.5f);
        tv.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        tv.setLetterSpacing(0.08f);
        row.addView(tv);
        return row;
    }

    private TextView createSectionTitle(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(ThemeManager.getAccentColor(this));
        tv.setTextSize(12.5f);
        tv.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        tv.setPadding(0, 0, 0, dp(10));
        return tv;
    }

    private int carbonBodyColor(int fallback) {
        return ThemeManager.getTextSecondary(this);
    }

    private TextView createStatusRow(LinearLayout parent, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, dp(4));

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextColor(ThemeManager.getTextPrimary(this));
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
        int surface = ThemeManager.getSurfaceColor(this);
        int border = ThemeManager.getCardBorderColor(this);
        int accent = ThemeManager.getAccentColor(this);
        int primaryText = ThemeManager.getTextPrimary(this);

        btn.setText(text);
        btn.setAllCaps(false);
        btn.setMinHeight(dp(44));
        btn.setPadding(dp(12), dp(8), dp(12), dp(8));
        btn.setTextColor(primaryText);
        btn.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));

        GradientDrawable gd = new GradientDrawable();
        gd.setColor(surface);
        gd.setCornerRadius(dp(10));
        gd.setStroke(dp(1), border);
        int ripple = Color.argb(56, Color.red(accent), Color.green(accent), Color.blue(accent));
        btn.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(ripple), gd, null));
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
