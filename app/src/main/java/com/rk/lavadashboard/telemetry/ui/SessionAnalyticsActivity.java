package com.rk.lavadashboard.telemetry.ui;

import android.app.Activity;
import com.rk.lavadashboard.ui.ThemeManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.rk.lavadashboard.telemetry.data.GameSessionEntity;
import com.rk.lavadashboard.telemetry.data.SessionDao;
import com.rk.lavadashboard.telemetry.data.TelemetryDatabase;
import com.rk.lavadashboard.telemetry.data.TelemetrySampleEntity;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Full-screen Performance & Thermal Analytics View:
 * Matches Game Turbo Ultra styling (0xFF080C1E background, 0xFF101728 cards, Electric Cyan accents).
 */
public class SessionAnalyticsActivity extends Activity {
    private long sessionId = -1L;
    private TelemetryDatabase db;
    private SessionDao dao;

    private TextView tvSessionHeader;
    private TextView tvScrubFps;
    private TextView tvScrubThermal;

    private TelemetryLineChartView chartFps;
    private TelemetryLineChartView chartThermals;

    private TelemetryLineChartView chartFrameTime, chartPower, chartGameMemory;
    private TextView slowSamples;
    private TextView valAvgFps, val1PctLow, valFrameTime;
    private TextView valPeakCpu, valPeakGpu, valPeakBatt;
    private TextView valPowerWatts, valBattHealth, valBattDrain;

    private boolean carbonFibre;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        carbonFibre = ThemeManager.isCarbonFibreTheme(this);
        setupWindow();

        db = TelemetryDatabase.getInstance(this);
        dao = db.sessionDao();
        sessionId = getIntent().getLongExtra("session_id", -1L);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(carbonFibre ? ThemeManager.getBackgroundColor(this) : 0xFF080C1E);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(24));
        scroll.addView(root);

        // Header Navigation & Title
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(0, 0, 0, dp(14));

        Button btnBack = createStyledButton("‹ BACK", 0xFF172338, 0xFF00E5FF);
        btnBack.setTextSize(11f);
        btnBack.setOnClickListener(v -> finish());
        topBar.addView(btnBack, new LinearLayout.LayoutParams(dp(75), dp(36)));

        tvSessionHeader = new TextView(this);
        tvSessionHeader.setText("Match Performance Analytics");
        tvSessionHeader.setTextColor(carbonFibre ? ThemeManager.getAccentColor(this) : Color.WHITE);
        tvSessionHeader.setTextSize(16f);
        tvSessionHeader.setTypeface(Typeface.DEFAULT_BOLD);
        tvSessionHeader.setPadding(dp(12), 0, 0, 0);
        topBar.addView(tvSessionHeader);

        root.addView(topBar);

        // Card 1: FPS & Frame Pacing Graph
        LinearLayout fpsCard = createCard(0xFF101728, 0xFF00E5FF, dp(1.5f));
        TextView fpsTitle = createSectionTitle("1. FRAME RATE & FRAME TIME");
        fpsCard.addView(fpsTitle);

        tvScrubFps = new TextView(this);
        tvScrubFps.setText("Touch & drag chart to scrub frame timing");
        tvScrubFps.setTextColor(0xFF80CBC4);
        tvScrubFps.setTextSize(11f);
        tvScrubFps.setTypeface(Typeface.MONOSPACE);
        tvScrubFps.setPadding(0, 0, 0, dp(6));
        fpsCard.addView(tvScrubFps);

        chartFps = new TelemetryLineChartView(this);
        chartFps.setForcedRange(0f, 125f);
        chartFps.setOnScrubListener((index, details) -> {
            if (index >= 0 && !details.isEmpty()) {
                tvScrubFps.setText(details);
            } else {
                tvScrubFps.setText("Touch & drag chart to scrub frame timing");
            }
        });
        fpsCard.addView(chartFps, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(160)));

        // Stat Pills Row (AVG FPS | 1% LOW | FRAME TIME)
        LinearLayout pillsFps = new LinearLayout(this);
        pillsFps.setOrientation(LinearLayout.HORIZONTAL);
        pillsFps.setPadding(0, dp(8), 0, 0);

        valAvgFps = addStatPill(pillsFps, "AVG FPS", "--", 0xFF00E5FF);
        val1PctLow = addStatPill(pillsFps, "1% LOW", "--", 0xFFFFD54F);
        valFrameTime = addStatPill(pillsFps, "FRAME TIME", "--", 0xFF80D8FF);
        fpsCard.addView(pillsFps);

        chartFrameTime = addTrendChart(fpsCard, "Frame intervals (measured or estimated from FPS)");
        slowSamples = createSectionTitle("Slow samples: unavailable");
        fpsCard.addView(slowSamples);
        root.addView(fpsCard, cardLayoutParams());

        // Card 2: Thermals & Throttling Graph (CPU / GPU / Battery)
        LinearLayout thermalCard = createCard(0xFF101728, 0xFFFF4D4D, dp(1.5f));
        TextView thermalTitle = createSectionTitle("2. HARDWARE THERMAL CURVE (°C)");
        thermalCard.addView(thermalTitle);

        tvScrubThermal = new TextView(this);
        tvScrubThermal.setText("Touch & drag chart to inspect temperature delta");
        tvScrubThermal.setTextColor(0xFFFF8A80);
        tvScrubThermal.setTextSize(11f);
        tvScrubThermal.setTypeface(Typeface.MONOSPACE);
        tvScrubThermal.setPadding(0, 0, 0, dp(6));
        thermalCard.addView(tvScrubThermal);

        chartThermals = new TelemetryLineChartView(this);
        chartThermals.setForcedRange(25f, 65f);
        chartThermals.setOnScrubListener((index, details) -> {
            if (index >= 0 && !details.isEmpty()) {
                tvScrubThermal.setText(details);
            } else {
                tvScrubThermal.setText("Touch & drag chart to inspect temperature delta");
            }
        });
        thermalCard.addView(chartThermals, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(160)));

        // Thermal Stat Pills Row
        LinearLayout pillsThermal = new LinearLayout(this);
        pillsThermal.setOrientation(LinearLayout.HORIZONTAL);
        pillsThermal.setPadding(0, dp(8), 0, 0);

        valPeakCpu = addStatPill(pillsThermal, "PEAK CPU", "--", 0xFFFF4D4D);
        valPeakGpu = addStatPill(pillsThermal, "PEAK GPU", "--", 0xFF00E5FF);
        valPeakBatt = addStatPill(pillsThermal, "PEAK BATT", "--", 0xFFFFB800);
        thermalCard.addView(pillsThermal);

        root.addView(thermalCard, cardLayoutParams());

        // Card 3: Power & Battery Health Metrics Card
        LinearLayout powerCard = createCard(0xFF101728, 0xFF00E676, dp(1.5f));
        TextView powerTitle = createSectionTitle("3. BATTERY POWER & GAME MEMORY");
        powerCard.addView(powerTitle);

        LinearLayout pillsPower = new LinearLayout(this);
        pillsPower.setOrientation(LinearLayout.HORIZONTAL);
        pillsPower.setPadding(0, dp(4), 0, 0);

        valPowerWatts = addStatPill(pillsPower, "AVG POWER", "--", 0xFF00E676);
        valBattHealth = addStatPill(pillsPower, "HEALTH", "GOOD", 0xFF80CBC4);
        valBattDrain = addStatPill(pillsPower, "BATTERY DRAIN", "--", 0xFFFF8A80);
        powerCard.addView(pillsPower);

        chartPower = addTrendChart(powerCard, "Battery power magnitude");
        chartGameMemory = addTrendChart(powerCard, "Game process memory (PSS)");
        root.addView(powerCard, cardLayoutParams());

        loadSessionDataAsync();
        setContentView(scroll);
    }

    private void loadSessionDataAsync() {
        TelemetryDatabase.databaseWriteExecutor.execute(() -> {
            GameSessionEntity session = null;
            if (sessionId > 0) {
                session = dao.getSessionById(sessionId);
            }
            if (session == null) {
                List<GameSessionEntity> all = dao.getAllSessionsNewestFirst();
                if (!all.isEmpty()) {
                    session = all.get(0);
                    sessionId = session.sessionId;
                }
            }

            final GameSessionEntity finalSession = session;
            final List<TelemetrySampleEntity> samples = (finalSession != null)
                    ? dao.getSamplesForSession(finalSession.sessionId)
                    : new ArrayList<>();

            runOnUiThread(() -> bindDataToUi(finalSession, samples));
        });
    }

    private void bindDataToUi(GameSessionEntity session, List<TelemetrySampleEntity> samples) {
        if (session == null) {
            tvSessionHeader.setText("No recorded game session found yet.");
            Toast.makeText(this, "Start an in-game match to log analytics!", Toast.LENGTH_SHORT).show();
            return;
        }

        String dateStr = new SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(new Date(session.startTimeMillis));
        tvSessionHeader.setText(session.gameName + " • " + dateStr);

        // Bind FPS Stats
        valAvgFps.setText(String.format(Locale.US, "%.1f", session.avgFps));
        val1PctLow.setText(session.fps1PercentLow > 0 ? String.valueOf(session.fps1PercentLow) : "N/A");
        valFrameTime.setText(session.avgFrameTimeMs > 0 ? String.format(Locale.US, "%.1f ms", session.avgFrameTimeMs) : "N/A");

        // Bind Thermal Stats
        valPeakCpu.setText(session.peakCpuTemp > 0 ? String.format(Locale.US, "%.1f°C", session.peakCpuTemp) : "N/A");
        valPeakGpu.setText(session.peakGpuTemp > 0 ? String.format(Locale.US, "%.1f°C", session.peakGpuTemp) : "N/A");
        valPeakBatt.setText(session.peakBatteryTemp > 0 ? String.format(Locale.US, "%.1f°C", session.peakBatteryTemp) : "N/A");

        // Bind Power Stats
        valPowerWatts.setText(session.avgPowerWatts > 0 ? String.format(Locale.US, "%.2f W", session.avgPowerWatts) : "N/A");
        valBattDrain.setText("-" + session.batteryDrainPercent + "%");

        // Prepare Chart Points
        List<Float> framePoints = new ArrayList<>();
        List<Float> powerPoints = new ArrayList<>();
        List<Float> memoryPoints = new ArrayList<>();
        int validIntervals = 0;
        int slowIntervals = 0;
        List<Float> fpsPoints = new ArrayList<>();
        List<Float> cpuPoints = new ArrayList<>();
        List<Float> gpuPoints = new ArrayList<>();
        List<Float> battPoints = new ArrayList<>();

        for (TelemetrySampleEntity s : samples) {
            fpsPoints.add((float) s.fps);
            boolean hasInterval = Float.isFinite(s.frameTimeMs) && s.frameTimeMs > 0;
            framePoints.add(hasInterval ? s.frameTimeMs : Float.NaN);
            if (hasInterval) {
                validIntervals++;
                if (s.frameTimeMs > 1000f / 30f) slowIntervals++;
            }
            powerPoints.add(s.powerWatts > 0 ? s.powerWatts : Float.NaN);
            memoryPoints.add(s.gamePssKb != null ? s.gamePssKb / 1024f : Float.NaN);
            cpuPoints.add(s.cpuTemp > 0 ? s.cpuTemp : 0f);
            gpuPoints.add(s.gpuTemp > 0 ? s.gpuTemp : 0f);
            battPoints.add(s.batteryTemp > 0 ? s.batteryTemp : 0f);
        }

        chartFrameTime.setSeries(java.util.Collections.singletonList(
                new TelemetryLineChartView.ChartSeries("Frame interval", 0xFF80D8FF, framePoints)), " ms");
        chartPower.setSeries(java.util.Collections.singletonList(
                new TelemetryLineChartView.ChartSeries("Battery power", 0xFF00E676, powerPoints)), " W");
        chartGameMemory.setSeries(java.util.Collections.singletonList(
                new TelemetryLineChartView.ChartSeries("Process PSS", 0xFFFFB800, memoryPoints)), " MiB");
        slowSamples.setText(validIntervals == 0 ? "Slow samples: unavailable"
                : String.format(Locale.US, "Samples above 33.3 ms: %d of %d", slowIntervals, validIntervals));

        // Plot FPS Chart
        List<TelemetryLineChartView.ChartSeries> fpsSeries = new ArrayList<>();
        fpsSeries.add(new TelemetryLineChartView.ChartSeries("FPS", 0xFF00E5FF, fpsPoints));
        chartFps.setSeries(fpsSeries, " FPS");
        if (session.avgFps > 0) chartFps.setTargetAvgLine(session.avgFps);

        // Plot Thermal Chart
        List<TelemetryLineChartView.ChartSeries> thermalSeries = new ArrayList<>();
        thermalSeries.add(new TelemetryLineChartView.ChartSeries("CPU", 0xFFFF4D4D, cpuPoints));
        thermalSeries.add(new TelemetryLineChartView.ChartSeries("GPU", 0xFF00E5FF, gpuPoints));
        thermalSeries.add(new TelemetryLineChartView.ChartSeries("BATT", 0xFFFFB800, battPoints));
        chartThermals.setSeries(thermalSeries, "°C");
    }

    private TelemetryLineChartView addTrendChart(LinearLayout card, String title) {
        card.addView(createSectionTitle(title));
        TelemetryLineChartView chart = new TelemetryLineChartView(this);
        card.addView(chart, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(140)));
        return chart;
    }

    private TextView addStatPill(LinearLayout parent, String label, String initialVal, int valColor) {
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.VERTICAL);
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(8), dp(6), dp(8), dp(6));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(carbonFibre ? ThemeManager.getSurfaceColor(this) : 0xFF172033);
        bg.setCornerRadius(dp(8));
        bg.setStroke(dp(1), carbonFibre ? ThemeManager.getCardBorderColor(this) : 0x3300E5FF);
        pill.setBackground(bg);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextColor(carbonFibre ? ThemeManager.getTextSecondary(this) : 0xFF90A4AE);
        tvLabel.setTextSize(10f);
        tvLabel.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvLabel.setGravity(Gravity.CENTER);
        pill.addView(tvLabel);

        TextView tvVal = new TextView(this);
        tvVal.setText(initialVal);
        tvVal.setTextColor(carbonFibre ? ThemeManager.getTextSecondary(this) : valColor);
        tvVal.setTextSize(13f);
        tvVal.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvVal.setGravity(Gravity.CENTER);
        tvVal.setPadding(0, dp(2), 0, 0);
        pill.addView(tvVal);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(pill, lp);
        return tvVal;
    }

    private LinearLayout createCard(int bgColor, int strokeColor, int strokeWidthPx) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        GradientDrawable shape = new GradientDrawable();
        shape.setColor(carbonFibre ? ThemeManager.getCardBackgroundColor(this) : bgColor);
        shape.setCornerRadius(dp(12));
        shape.setStroke(strokeWidthPx, carbonFibre ? ThemeManager.getCardBorderColor(this) : strokeColor);
        card.setBackground(shape);
        return card;
    }

    private TextView createSectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(carbonFibre ? ThemeManager.getAccentColor(this) : 0xFF00E5FF);
        tv.setTextSize(11f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setPadding(0, 0, 0, dp(4));
        return tv;
    }

    private Button createStyledButton(String text, int bgColor, int textColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(textColor);
        b.setTextSize(11f);
        b.setTypeface(Typeface.DEFAULT_BOLD);

        GradientDrawable d = new GradientDrawable();
        d.setColor(bgColor);
        d.setCornerRadius(dp(8));
        d.setStroke(dp(1), textColor);
        b.setBackground(d);
        return b;
    }

    private LinearLayout.LayoutParams cardLayoutParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        return lp;
    }

    private void setupWindow() {
        try {
            Window w = getWindow();
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(0xFF080C1E);
            w.setNavigationBarColor(0xFF080C1E);
        } catch (Exception ignored) {}
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
