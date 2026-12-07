package com.rk.lavadashboard.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import com.rk.lavadashboard.haptics.HapticEngine;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * RedMagic-inspired Dual-Wing In-Game Cockpit Overlay:
 * - Left Slanted Wing: Utility bar, Live Dimensity 7300 CPU GHz gauge, Performance Mode pill,
 *                      vertical segmented Brightness slider, and Quick Plugin cards.
 * - Center Open Window: Transparent view of live game; tap anywhere to collapse smoothly.
 * - Right Slanted Wing: Floating App bubbles (Notes, Browser, Collapse), Live FPS gauge,
 *                       DND Shield pill, vertical segmented Volume slider, and 2-column Quick Toggle Grid.
 * - Bottom Capsule: Live time, battery %, battery temp, and network speed readout.
 */
public class DualWingCockpitView extends FrameLayout {

    public interface CockpitActionListener {
        void onDismissRequested();
        void onOpenHome();
        void onOpenPlugins();
        void onOpenSettings();
        void onCyclePerformanceMode();
        void onToggleCrosshair();
        void onEditCrosshair();
        void onOpenAudioEq();
        void onOpenGamingDpi();
        void onOpenThreadMonitor();
        void onToggleNotes();
        void onToggleBrowser();
        void onToggleDnd();
        void onToggleNetShield();
        void onToggleAntiDim();
        void onToggleTouchLock();
        void onTriggerClutchSnap();
        void onToggleMuteCalls();
        void onTriggerRamClean();
        void onToggleRenderScale();
        void onToggleFpsSync();
        void onToggleAutoRestore();
        void onToggleMiniStats();
    }

    private final CockpitActionListener listener;
    private SlantedWingContainer leftWing;
    private SlantedWingContainer rightWing;
    private FrameTimeSparklineView sparklineView;
    private TextView bottomTelemetryPill;

    private CockpitDiscGauge cpuGauge;
    private CockpitDiscGauge fpsGauge;
    private TextView btnPerfMode;
    private TextView btnDndMode;

    private TextView tileCrosshair;
    private TextView tileAudioEq;
    private TextView tileDpi;

    private TextView tileNetShield;
    private TextView tileAntiDim;
    private TextView tileTouchLock;
    private TextView tileClutchSnap;
    private TextView tileMuteCalls;
    private TextView tileRamClean;
    private TextView tileRenderScale;
    private TextView tileFpsSync;
    private TextView tileAutoRestore;
    private TextView tileDndShield;
    private TextView tileMiniStats;

    private SegmentedVerticalSlider brightnessSlider;
    private SegmentedVerticalSlider volumeSlider;

    private ValueAnimator rgbAnimator;
    private float rgbHue = 0f;
    private final SimpleDateFormat clockFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());

    public DualWingCockpitView(Context context, CockpitActionListener listener) {
        super(context);
        this.listener = listener;
        buildCockpitUi(context);
    }

    private void triggerClose() {
        Log.d("DualWingCockpit", "triggerClose invoked; listener=" + (listener != null));
        Context ctx = getContext();
        if (ctx != null && AppConfigStore.isHapticsEnabled(ctx)) {
            HapticEngine.getInstance(ctx).tick();
        }
        if (listener != null) {
            listener.onDismissRequested();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h > w) {
            post(this::triggerClose);
        }
    }

    private void buildCockpitUi(Context ctx) {
        // Center tap-to-dismiss backdrop
        View centerDismissBackdrop = new View(ctx);
        centerDismissBackdrop.setBackgroundColor(Color.parseColor("#88000000"));
        centerDismissBackdrop.setClickable(true);
        centerDismissBackdrop.setOnClickListener(v -> triggerClose());
        addView(centerDismissBackdrop, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
        int leftWingW = Math.max(dp(165), Math.min(dp(280), (int) (screenW * 0.31f)));
        int rightWingW = Math.max(dp(170), Math.min(dp(295), (int) (screenW * 0.33f)));

        int resId = ctx.getResources().getIdentifier("status_bar_height", "dimen", "android");
        int statusBarH = (resId > 0) ? ctx.getResources().getDimensionPixelSize(resId) : dp(28);
        int topPadding = statusBarH + dp(8);

        // =====================================================================
        // LEFT WING (Performance + CPU Gauge + Brightness + Plugins)
        // =====================================================================
        leftWing = new SlantedWingContainer(ctx, true);
        leftWing.setOrientation(LinearLayout.VERTICAL);
        leftWing.setPadding(dp(12), topPadding, dp(22), dp(10));
        leftWing.setClickable(true); // Prevent clicks from passing to dismissLayer

        // Top Mini Utility Row
        LinearLayout leftTopBar = new LinearLayout(ctx);
        leftTopBar.setOrientation(LinearLayout.HORIZONTAL);
        leftTopBar.setGravity(Gravity.CENTER_VERTICAL);
        leftTopBar.addView(buildCircleIconBtn(ctx, "H", () -> { if (listener != null) listener.onOpenHome(); }), circleBtnLp(ctx, 6));
        leftTopBar.addView(buildCircleIconBtn(ctx, "P", () -> { if (listener != null) listener.onOpenPlugins(); }), circleBtnLp(ctx, 6));
        leftTopBar.addView(buildCircleIconBtn(ctx, "S", () -> { if (listener != null) listener.onOpenSettings(); }), circleBtnLp(ctx, 0));
        leftWing.addView(leftTopBar);

        // Middle Split: Plugin Cards (Left) + CPU Disc Gauge & Brightness Slider (Right inner edge)
        LinearLayout leftBody = new LinearLayout(ctx);
        leftBody.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams leftBodyLp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, 0, 1f);
        leftBodyLp.topMargin = dp(8);

        // Quick Plugins Column
        LinearLayout pluginsCol = new LinearLayout(ctx);
        pluginsCol.setOrientation(LinearLayout.VERTICAL);
        pluginsCol.setGravity(Gravity.CENTER_VERTICAL);

        tileCrosshair = buildPluginTile(ctx, "⊕ Crosshair", () -> { if (listener != null) listener.onToggleCrosshair(); });
        tileCrosshair.setOnLongClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(ctx)) HapticEngine.getInstance(ctx).click();
            if (listener != null) listener.onEditCrosshair();
            return true;
        });
        tileAudioEq = buildPluginTile(ctx, "ılı Audio EQ", () -> { if (listener != null) listener.onOpenAudioEq(); });
        tileDpi = buildPluginTile(ctx, "▣ Gaming DPI", () -> { if (listener != null) listener.onOpenGamingDpi(); });

        pluginsCol.addView(tileCrosshair, tileLp(ctx, 6));
        pluginsCol.addView(tileAudioEq, tileLp(ctx, 6));
        pluginsCol.addView(tileDpi, tileLp(ctx, 0));
        leftBody.addView(pluginsCol, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 0.52f));

        // Inner Edge: CPU GHz Gauge + Mode Pill + Brightness Slider
        LinearLayout leftInnerCol = new LinearLayout(ctx);
        leftInnerCol.setOrientation(LinearLayout.VERTICAL);
        leftInnerCol.setGravity(Gravity.CENTER_HORIZONTAL);
        leftInnerCol.setPadding(dp(6), 0, 0, 0);

        cpuGauge = new CockpitDiscGauge(ctx, "CPU", "-- GHz");
        leftInnerCol.addView(cpuGauge, new LinearLayout.LayoutParams(dp(86), dp(66)));

        btnPerfMode = buildModePill(ctx, "BALANCED", () -> { if (listener != null) listener.onCyclePerformanceMode(); });
        LinearLayout.LayoutParams pmLp = new LinearLayout.LayoutParams(dp(84), dp(26));
        pmLp.topMargin = dp(4);
        pmLp.bottomMargin = dp(6);
        leftInnerCol.addView(btnPerfMode, pmLp);

        brightnessSlider = new SegmentedVerticalSlider(ctx, "BRT", readCurrentBrightnessNorm(ctx), norm -> applyBrightness(ctx, norm));
        leftInnerCol.addView(brightnessSlider, new LinearLayout.LayoutParams(dp(34), 0, 1f));

        leftBody.addView(leftInnerCol, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 0.48f));
        leftWing.addView(leftBody, leftBodyLp);

        addView(leftWing, new LayoutParams(leftWingW, LayoutParams.MATCH_PARENT, Gravity.START));

        // =====================================================================
        // RIGHT WING (Floating Apps + FPS Gauge + Volume + 2-Col Quick Toggles)
        // =====================================================================
        rightWing = new SlantedWingContainer(ctx, false);
        rightWing.setOrientation(LinearLayout.VERTICAL);
        rightWing.setPadding(dp(22), topPadding, dp(12), dp(10));
        rightWing.setClickable(true);

        // Top Floating Apps + Collapse Row
        LinearLayout rightTopBar = new LinearLayout(ctx);
        rightTopBar.setOrientation(LinearLayout.HORIZONTAL);
        rightTopBar.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        rightTopBar.addView(buildCircleIconBtn(ctx, "N", () -> { if (listener != null) listener.onToggleNotes(); }), circleBtnLp(ctx, 6));
        rightTopBar.addView(buildCircleIconBtn(ctx, "W", () -> { if (listener != null) listener.onToggleBrowser(); }), circleBtnLp(ctx, 6));
        TextView btnClose = new TextView(ctx);
        btnClose.setText("✕");
        btnClose.setTextSize(16f);
        btnClose.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        btnClose.setTextColor(ThemeManager.getTextPrimary(ctx));
        btnClose.setGravity(Gravity.CENTER);
        GradientDrawable closeBg = new GradientDrawable();
        closeBg.setShape(GradientDrawable.OVAL);
        closeBg.setColor(ThemeManager.getCardBackgroundColor(ctx));
        closeBg.setStroke(dp(1.5f), ThemeManager.getAccentColor(ctx));
        btnClose.setBackground(closeBg);
        btnClose.setClickable(true);
        btnClose.setFocusable(true);
        btnClose.setOnClickListener(v -> triggerClose());
        btnClose.bringToFront();
        rightTopBar.addView(btnClose, new LinearLayout.LayoutParams(dp(44), dp(44)));
        rightWing.addView(rightTopBar);

        // Middle Split: FPS Gauge & Volume Slider (Left inner edge) + 2-Col Quick Toggle Grid (Right)
        LinearLayout rightBody = new LinearLayout(ctx);
        rightBody.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rightBodyLp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, 0, 1f);
        rightBodyLp.topMargin = dp(8);

        // Inner Edge: FPS Gauge + DND Pill + Media Volume Slider
        LinearLayout rightInnerCol = new LinearLayout(ctx);
        rightInnerCol.setOrientation(LinearLayout.VERTICAL);
        rightInnerCol.setGravity(Gravity.CENTER_HORIZONTAL);
        rightInnerCol.setPadding(0, 0, dp(6), 0);

        fpsGauge = new CockpitDiscGauge(ctx, "FPS", "--");
        rightInnerCol.addView(fpsGauge, new LinearLayout.LayoutParams(dp(86), dp(66)));

        btnDndMode = buildModePill(ctx, "DND: ON", () -> { if (listener != null) listener.onToggleDnd(); });
        LinearLayout.LayoutParams dndLp = new LinearLayout.LayoutParams(dp(84), dp(26));
        dndLp.topMargin = dp(4);
        dndLp.bottomMargin = dp(6);
        rightInnerCol.addView(btnDndMode, dndLp);

        volumeSlider = new SegmentedVerticalSlider(ctx, "VOL", readCurrentVolumeNorm(ctx), norm -> applyVolume(ctx, norm));
        rightInnerCol.addView(volumeSlider, new LinearLayout.LayoutParams(dp(34), 0, 1f));

        rightBody.addView(rightInnerCol, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 0.44f));

        // 2-Column Quick Toggle Grid (10 Full-Feature Controls in ScrollView)
        ScrollView gridScrollView = new ScrollView(ctx);
        gridScrollView.setVerticalScrollBarEnabled(false);
        gridScrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout gridCol = new LinearLayout(ctx);
        gridCol.setOrientation(LinearLayout.VERTICAL);
        gridCol.setGravity(Gravity.CENTER_HORIZONTAL);

        tileNetShield = buildGridToggle(ctx, "NET\nShield", () -> { if (listener != null) listener.onToggleNetShield(); });
        tileAntiDim = buildGridToggle(ctx, "DIM\nAnti-Dim", () -> { if (listener != null) listener.onToggleAntiDim(); });
        tileTouchLock = buildGridToggle(ctx, "LOCK\nTouch", () -> { if (listener != null) listener.onToggleTouchLock(); });
        tileClutchSnap = buildGridToggle(ctx, "SNAP\nCapture", () -> { if (listener != null) listener.onTriggerClutchSnap(); });
        tileMuteCalls = buildGridToggle(ctx, "CALL\nSilence", () -> { if (listener != null) listener.onToggleMuteCalls(); });
        tileRamClean = buildGridToggle(ctx, "RAM\nClean", () -> { if (listener != null) listener.onTriggerRamClean(); });
        tileRenderScale = buildGridToggle(ctx, "RES\nScale", () -> { if (listener != null) listener.onToggleRenderScale(); });
        tileFpsSync = buildGridToggle(ctx, "FPS\nSync", () -> { if (listener != null) listener.onToggleFpsSync(); });
        tileAutoRestore = buildGridToggle(ctx, "EXIT\nRestore", () -> { if (listener != null) listener.onToggleAutoRestore(); });
        tileDndShield = buildGridToggle(ctx, "DND\nShield", () -> { if (listener != null) listener.onToggleDnd(); });
        tileMiniStats = buildGridToggle(ctx, "HUD\nMini Stats", () -> { if (listener != null) listener.onToggleMiniStats(); });
        TextView miniStatsSpacer = new TextView(ctx);
        miniStatsSpacer.setVisibility(INVISIBLE);

        gridCol.addView(buildToggleRow(ctx, tileNetShield, tileAntiDim), tileLp(ctx, 6));
        gridCol.addView(buildToggleRow(ctx, tileTouchLock, tileClutchSnap), tileLp(ctx, 6));
        gridCol.addView(buildToggleRow(ctx, tileMuteCalls, tileRamClean), tileLp(ctx, 6));
        gridCol.addView(buildToggleRow(ctx, tileRenderScale, tileFpsSync), tileLp(ctx, 6));
        gridCol.addView(buildToggleRow(ctx, tileAutoRestore, tileDndShield), tileLp(ctx, 6));
        gridCol.addView(buildToggleRow(ctx, tileMiniStats, miniStatsSpacer), tileLp(ctx, 0));

        gridScrollView.addView(gridCol, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rightBody.addView(gridScrollView, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 0.56f));
        rightWing.addView(rightBody, rightBodyLp);

        addView(rightWing, new LayoutParams(rightWingW, LayoutParams.MATCH_PARENT, Gravity.END));

        // =====================================================================
        // BOTTOM CENTER SPARKLINE + TELEMETRY CAPSULE (Non-Blocking Stack)
        // =====================================================================
        LinearLayout bottomCenterStack = new LinearLayout(ctx);
        bottomCenterStack.setOrientation(LinearLayout.VERTICAL);
        bottomCenterStack.setGravity(Gravity.CENTER_HORIZONTAL);
        bottomCenterStack.setClickable(false);
        bottomCenterStack.setFocusable(false);

        sparklineView = new FrameTimeSparklineView(ctx);
        sparklineView.setClickable(false);
        sparklineView.setFocusable(false);
        sparklineView.setAccentColor(ThemeManager.getAccentColor(ctx));
        LinearLayout.LayoutParams sparkLp = new LinearLayout.LayoutParams(dp(180), dp(38));
        sparkLp.bottomMargin = dp(6);
        bottomCenterStack.addView(sparklineView, sparkLp);

        bottomTelemetryPill = new TextView(ctx);
        bottomTelemetryPill.setClickable(false);
        bottomTelemetryPill.setFocusable(false);
        bottomTelemetryPill.setText("120Hz  •  RAM --  •  TEMP --°C");
        bottomTelemetryPill.setTextSize(10f);
        bottomTelemetryPill.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        bottomTelemetryPill.setTextColor(ThemeManager.isCarbonFibreTheme(ctx)
                ? ThemeManager.getTextSecondary(ctx) : ThemeManager.getTextPrimary(ctx));
        bottomTelemetryPill.setPadding(dp(14), dp(5), dp(14), dp(5));
        bottomTelemetryPill.setGravity(Gravity.CENTER);
        bottomTelemetryPill.setMaxWidth((int) (screenW * 0.66f));
        bottomTelemetryPill.setMaxLines(4);
        UiMotionHelper.applyTabularNumbers(bottomTelemetryPill);

        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(Color.argb(215,
                Color.red(ThemeManager.getSurfaceColor(ctx)),
                Color.green(ThemeManager.getSurfaceColor(ctx)),
                Color.blue(ThemeManager.getSurfaceColor(ctx))));
        pillBg.setCornerRadius(dp(16));
        pillBg.setStroke(dp(1), ThemeManager.getAccentColor(ctx));
        bottomTelemetryPill.setBackground(pillBg);

        bottomCenterStack.addView(bottomTelemetryPill,
                new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        LayoutParams pillLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        pillLp.bottomMargin = dp(10);
        addView(bottomCenterStack, pillLp);
    }

    private boolean isShizukuAvailable = true;
    private int currentRenderScalePct = 0;
    private int currentFpsCap = 0;

    public void setShizukuAvailable(boolean available) {
        this.isShizukuAvailable = available;
        if (sparklineView != null) {
            sparklineView.setShizukuAvailable(available);
        }
        updateShizukuTiles();
    }

    public void updateTuningLabels(int renderScalePct, int fpsCap) {
        this.currentRenderScalePct = renderScalePct;
        this.currentFpsCap = fpsCap;
        updateShizukuTiles();
    }

    private void updateShizukuTiles() {
        String renderLabel = (currentRenderScalePct > 0 && currentRenderScalePct < 100)
                ? ("RES\n" + currentRenderScalePct + "%")
                : "RES\nScale";
        String fpsLabel = currentFpsCap > 0
                ? ("FPS\n" + currentFpsCap + " FPS")
                : "FPS\nSync";

        if (!isShizukuAvailable) {
            if (tileNetShield != null) {
                tileNetShield.setAlpha(0.55f);
                tileNetShield.setText("NET\nShield (SHIZUKU)");
            }
            if (tileClutchSnap != null) {
                tileClutchSnap.setAlpha(0.55f);
                tileClutchSnap.setText("SNAP\nCapture (SHIZUKU)");
            }
            if (tileRenderScale != null) {
                tileRenderScale.setAlpha(0.55f);
                tileRenderScale.setText("RES\nScale (SHIZUKU)");
            }
            if (tileFpsSync != null) {
                tileFpsSync.setAlpha(0.55f);
                tileFpsSync.setText("FPS\nSync (SHIZUKU)");
            }
            if (tileDpi != null) {
                tileDpi.setAlpha(0.55f);
                tileDpi.setText("Gaming DPI (SHIZUKU)");
            }
            if (fpsGauge != null) {
                fpsGauge.setValueText("--");
                fpsGauge.setLabelText("FPS (NEEDS SHIZUKU)");
            }
        } else {
            if (tileNetShield != null) {
                tileNetShield.setAlpha(1.0f);
                tileNetShield.setText("NET\nShield");
            }
            if (tileClutchSnap != null) {
                tileClutchSnap.setAlpha(1.0f);
                tileClutchSnap.setText("SNAP\nCapture");
            }
            if (tileRenderScale != null) {
                tileRenderScale.setAlpha(1.0f);
                tileRenderScale.setText(renderLabel);
            }
            if (tileFpsSync != null) {
                tileFpsSync.setAlpha(1.0f);
                tileFpsSync.setText(fpsLabel);
            }
            if (tileDpi != null) {
                tileDpi.setAlpha(1.0f);
                tileDpi.setText("DPI\nGaming DPI");
            }
            if (fpsGauge != null) {
                fpsGauge.setLabelText("GAME FPS");
            }
        }
    }

    // -------------------------------------------------------------------------
    // Live Telemetry & Toggle State Updates (Called from OverlayService)
    // -------------------------------------------------------------------------

    public void updateFps(int fpsValue) {
        if (fpsGauge != null) {
            fpsGauge.setValueText(isShizukuAvailable ? (fpsValue > 0 ? (fpsValue + " FPS") : "--") : "--");
        }
        if (sparklineView != null) {
            sparklineView.setShizukuAvailable(isShizukuAvailable);
            if (isShizukuAvailable && fpsValue > 0) {
                sparklineView.pushFpsSample(fpsValue);
            }
        }
    }

    public void updateTelemetry(String cpuGhzText, String cpuUsage, String ramUsage,
                                String gpuUsage, String gpuClock, float cpuTempC, float gpuTempC,
                                int fpsValue, int displayHz, int batteryPct,
                                float tempC, String netSpeedText, String perfModeLabel) {
        updateTelemetry(cpuGhzText, cpuUsage, ramUsage, gpuUsage, gpuClock, cpuTempC, gpuTempC,
                fpsValue, displayHz, batteryPct, tempC, netSpeedText, perfModeLabel, "STD");
    }

    public void updateTelemetry(String cpuGhzText, String cpuUsage, String ramUsage,
                                String gpuUsage, String gpuClock, float cpuTempC, float gpuTempC,
                                int fpsValue, int displayHz, int batteryPct,
                                float tempC, String netSpeedText, String perfModeLabel,
                                String adpfLabel) {
        updateTelemetry(cpuGhzText, cpuUsage, ramUsage, gpuUsage, gpuClock, cpuTempC, gpuTempC,
                fpsValue, displayHz, batteryPct, tempC, netSpeedText, perfModeLabel, adpfLabel, -1f, -1f);
    }

    public void updateTelemetry(String cpuGhzText, String cpuUsage, String ramUsage,
                                String gpuUsage, String gpuClock, float cpuTempC, float gpuTempC,
                                int fpsValue, int displayHz, int batteryPct,
                                float tempC, String netSpeedText, String perfModeLabel,
                                String adpfLabel, float bigGhz, float littleGhz) {
        if (cpuGauge != null) {
            String primaryCpu = bigGhz > 0f
                    ? String.format(Locale.US, "%.2f GHz", bigGhz)
                    : (cpuGhzText != null ? cpuGhzText : "-- GHz");
            cpuGauge.setValueText(primaryCpu);
            cpuGauge.setLabelText(littleGhz > 0f
                    ? String.format(Locale.US, "A78/A55 %.1fG", littleGhz)
                    : "CPU");
        }
        if (fpsGauge != null) {
            fpsGauge.setValueText(isShizukuAvailable ? (fpsValue > 0 ? (fpsValue + " FPS") : "--") : "--");
        }
        if (sparklineView != null) {
            sparklineView.setShizukuAvailable(isShizukuAvailable);
            if (isShizukuAvailable && fpsValue > 0) {
                sparklineView.pushFpsSample(fpsValue);
            }
        }
        if (btnPerfMode != null && perfModeLabel != null) btnPerfMode.setText(perfModeLabel);
        if (bottomTelemetryPill != null) {
            String netStr = netSpeedText != null ? netSpeedText : "0 KB/s";
            int hz = displayHz > 0 ? displayHz : 120;
            String adpfStr = (adpfLabel != null && !adpfLabel.isEmpty()) ? adpfLabel : "STD";
            StringBuilder sb = new StringBuilder();
            sb.append("RAM ").append(ramUsage != null ? ramUsage : "--").append("  •  ")
              .append(hz).append("Hz  •  ")
              .append(String.format(Locale.US, "BAT %.1f°C", tempC)).append("  •  ")
              .append("ADPF ").append(adpfStr).append("  •  ")
              .append(netStr);

            Context ctx = getContext();
            boolean isRoot = com.rk.lavadashboard.telemetry.privilege.PrivilegeManager.getInstance(ctx).getCurrentMode()
                    == com.rk.lavadashboard.telemetry.privilege.PrivilegeMode.ROOT
                    && AppConfigStore.isRootFeaturesEnabled(ctx);
            if (isRoot && gpuUsage != null && !"--".equals(gpuUsage) && !"N/A".equals(gpuUsage)) {
                sb.append("\nGPU ").append(gpuUsage);
                if (Float.isFinite(gpuTempC) && gpuTempC > 0f) {
                    sb.append(" • ").append(String.format(Locale.US, "%.1f°C", gpuTempC));
                }
            }

            bottomTelemetryPill.setText(sb.toString());
        }
    }

    private static String formatTemperature(float celsius) {
        return Float.isFinite(celsius) && celsius > 0
                ? String.format(Locale.US, "%.1f \u00B0C", celsius) : "--";
    }

    public void updateToggleStates(boolean crosshair, boolean eqOn, boolean dndOn,
                                   boolean netShield, boolean antiDim, boolean touchLock,
                                   boolean muteCalls, boolean renderScale, boolean fpsSync,
                                   boolean autoRestore, boolean miniStats) {
        styleTile(tileCrosshair, crosshair);
        styleTile(tileAudioEq, eqOn);
        styleTile(tileNetShield, netShield);
        styleTile(tileAntiDim, antiDim);
        styleTile(tileTouchLock, touchLock);
        styleTile(tileMuteCalls, muteCalls);
        styleTile(tileRenderScale, renderScale);
        styleTile(tileFpsSync, fpsSync);
        styleTile(tileAutoRestore, autoRestore);
        styleTile(tileDndShield, dndOn);
        styleTile(tileMiniStats, miniStats);
        if (btnDndMode != null) {
            btnDndMode.setText(dndOn ? "DND: ON" : "NOTIFY: STD");
        }
        if (!isShizukuAvailable) {
            styleTile(tileNetShield, false);
            styleTile(tileRenderScale, false);
            styleTile(tileFpsSync, false);
            updateShizukuTiles();
        }
    }

    // -------------------------------------------------------------------------
    // Gemini-Style Spring Open / Close Animations & RGB Ticker
    // -------------------------------------------------------------------------

    public void animateOpen() {
        post(() -> {
            float lw = leftWing.getWidth() > 0 ? leftWing.getWidth() : dp(260);
            float rw = rightWing.getWidth() > 0 ? rightWing.getWidth() : dp(260);

            leftWing.setTranslationX(-lw);
            rightWing.setTranslationX(rw);
            bottomTelemetryPill.setTranslationY(dp(28));
            bottomTelemetryPill.setAlpha(0f);

            SpringAnimation leftSpring = new SpringAnimation(leftWing, DynamicAnimation.TRANSLATION_X, 0f);
            leftSpring.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY).setStiffness(SpringForce.STIFFNESS_MEDIUM);
            leftSpring.start();

            SpringAnimation rightSpring = new SpringAnimation(rightWing, DynamicAnimation.TRANSLATION_X, 0f);
            rightSpring.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY).setStiffness(SpringForce.STIFFNESS_MEDIUM);
            rightSpring.start();

            bottomTelemetryPill.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(220)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();

            startRgbIfNeeded();
        });
    }

    public void animateClose(Runnable onClosed) {
        stopRgb();
        float lw = leftWing.getWidth() > 0 ? leftWing.getWidth() : dp(260);
        float rw = rightWing.getWidth() > 0 ? rightWing.getWidth() : dp(260);

        leftWing.animate().translationX(-lw).setDuration(160).setInterpolator(new DecelerateInterpolator()).start();
        rightWing.animate().translationX(rw).setDuration(160).setInterpolator(new DecelerateInterpolator()).start();
        bottomTelemetryPill.animate().alpha(0f).translationY(dp(20)).setDuration(140).start();
        animate().alpha(0f).setDuration(165).withEndAction(() -> {
            if (onClosed != null) onClosed.run();
        }).start();
    }

    private void startRgbIfNeeded() {
        stopRgb();
        if (!ThemeManager.isRgbTheme(getContext())) return;
        rgbAnimator = ThemeManager.createRgbHueAnimator(getContext(), a -> {
            rgbHue = (float) a.getAnimatedValue();
            leftWing.setRgbHue(rgbHue);
            rightWing.setRgbHue(rgbHue);
            cpuGauge.setRgbHue(rgbHue);
            fpsGauge.setRgbHue(rgbHue);
            brightnessSlider.setRgbHue(rgbHue);
            volumeSlider.setRgbHue(rgbHue);
            if (sparklineView != null) {
                sparklineView.setAccentColor(ThemeManager.getRgbSpectrumColor(rgbHue));
            }
        });
        rgbAnimator.start();
    }

    private void stopRgb() {
        if (rgbAnimator != null) {
            rgbAnimator.cancel();
            rgbAnimator = null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopRgb();
        super.onDetachedFromWindow();
    }

    // -------------------------------------------------------------------------
    // Real Hardware Sliders (System Brightness & Media Volume)
    // -------------------------------------------------------------------------

    private float readCurrentBrightnessNorm(Context ctx) {
        try {
            int val = Settings.System.getInt(ctx.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
            return Math.max(0.05f, Math.min(1f, val / 255f));
        } catch (Throwable t) {
            return 0.5f;
        }
    }

    private void applyBrightness(Context ctx, float norm) {
        try {
            if (!Settings.System.canWrite(ctx)) {
                Toast.makeText(ctx, "Grant Modify System Settings to adjust brightness", Toast.LENGTH_SHORT).show();
                return;
            }
            int level = Math.max(12, Math.min(255, Math.round(norm * 255f)));
            Settings.System.putInt(ctx.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            Settings.System.putInt(ctx.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, level);
        } catch (Throwable ignored) {}
    }

    private float readCurrentVolumeNorm(Context ctx) {
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return 0.5f;
            int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            return Math.max(0f, Math.min(1f, cur / (float) max));
        } catch (Throwable t) {
            return 0.5f;
        }
    }

    private void applyVolume(Context ctx, float norm) {
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            int target = Math.max(0, Math.min(max, Math.round(norm * max)));
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
        } catch (Throwable ignored) {}
    }

    // -------------------------------------------------------------------------
    // UI Component Builders
    // -------------------------------------------------------------------------

    private View buildCircleIconBtn(Context ctx, String glyph, Runnable onClick) {
        TextView btn = new TextView(ctx);
        btn.setText(glyph);
        btn.setTextSize(14f);
        btn.setTextColor(ThemeManager.getTextPrimary(ctx));
        btn.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(ThemeManager.getCardBackgroundColor(ctx));
        bg.setStroke(dp(1), ThemeManager.getCardBorderColor(ctx));
        btn.setBackground(bg);
        btn.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(ctx)) HapticEngine.getInstance(ctx).click();
            onClick.run();
        });
        return btn;
    }

    private LinearLayout.LayoutParams circleBtnLp(Context ctx, int rightMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(32));
        lp.rightMargin = dp(rightMarginDp);
        return lp;
    }

    private TextView buildPluginTile(Context ctx, String label, Runnable onClick) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextSize(10.5f);
        tv.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        tv.setTextColor(ThemeManager.getTextPrimary(ctx));
        tv.setGravity(Gravity.CENTER_VERTICAL);
        tv.setPadding(dp(10), dp(10), dp(8), dp(10));
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        styleTile(tv, false);
        tv.setOnClickListener(v -> {
            UiMotionHelper.hapticToggle(v);
            if (AppConfigStore.isHapticsEnabled(ctx)) HapticEngine.getInstance(ctx).click();
            onClick.run();
        });
        return tv;
    }

    private TextView buildGridToggle(Context ctx, String label, Runnable onClick) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextSize(9.5f);
        tv.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        tv.setTextColor(ThemeManager.getTextPrimary(ctx));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(4), dp(8), dp(4), dp(8));
        tv.setMaxLines(2);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        styleTile(tv, false);
        tv.setOnClickListener(v -> {
            UiMotionHelper.hapticToggle(v);
            if (AppConfigStore.isHapticsEnabled(ctx)) HapticEngine.getInstance(ctx).click();
            onClick.run();
        });
        return tv;
    }

    private LinearLayout buildToggleRow(Context ctx, View left, View right) {
        int toggleH = Math.max(dp(34), Math.min(dp(48), (int) (ctx.getResources().getDisplayMetrics().heightPixels * 0.13f)));
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(0, toggleH, 1f);
        lLp.rightMargin = dp(5);
        row.addView(left, lLp);
        row.addView(right, new LinearLayout.LayoutParams(0, toggleH, 1f));
        return row;
    }

    private LinearLayout.LayoutParams tileLp(Context ctx, int bottomMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(bottomMarginDp);
        return lp;
    }

    private TextView buildModePill(Context ctx, String label, Runnable onClick) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextSize(9.5f);
        tv.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        tv.setTextColor(ThemeManager.getOnAccentTextColor(ctx));
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ThemeManager.getAccentColor(ctx));
        bg.setCornerRadius(dp(12));
        tv.setBackground(bg);
        tv.setOnClickListener(v -> {
            UiMotionHelper.hapticToggle(v);
            if (AppConfigStore.isHapticsEnabled(ctx)) HapticEngine.getInstance(ctx).click();
            onClick.run();
        });
        return tv;
    }

    private void styleTile(TextView tv, boolean active) {
        if (tv == null) return;
        Context ctx = getContext();
        int accent = ThemeManager.getAccentColor(ctx);
        int cardBg = ThemeManager.getCardBackgroundColor(ctx);
        int border = ThemeManager.getCardBorderColor(ctx);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        if (active) {
            bg.setColor(Color.argb(115, Color.red(accent), Color.green(accent), Color.blue(accent)));
            bg.setStroke(dp(2), accent);
            tv.setTextColor(Color.WHITE);
            tv.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
            tv.setElevation(dp(6));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                tv.setOutlineSpotShadowColor(accent);
            }
        } else {
            bg.setColor(cardBg);
            bg.setStroke(dp(1), border);
            tv.setTextColor(ThemeManager.getTextSecondary(ctx));
            tv.setTypeface(ThemeManager.getTypeface(ctx, Typeface.NORMAL));
            tv.setElevation(0f);
        }
        tv.setBackground(bg);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    // =========================================================================
    // Custom Slanted Cockpit Wing Backdrop (Canvas Chamfered Rail)
    // =========================================================================
    private static final class SlantedWingContainer extends LinearLayout {
        private final boolean isLeftWing;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint railPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path wingPath = new Path();
        private float rgbHue = 0f;

        SlantedWingContainer(Context context, boolean isLeftWing) {
            super(context);
            this.isLeftWing = isLeftWing;
            setWillNotDraw(false);
            fillPaint.setStyle(Paint.Style.FILL);
            railPaint.setStyle(Paint.Style.STROKE);
            railPaint.setStrokeWidth(2.4f * context.getResources().getDisplayMetrics().density);
        }

        void setRgbHue(float hue) {
            this.rgbHue = hue;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            Context ctx = getContext();
            int surf = ThemeManager.getSurfaceColor(ctx);
            int accent = ThemeManager.getDynamicThemeAccent(ctx, rgbHue);
            float slant = w * 0.08f;

            wingPath.reset();
            if (isLeftWing) {
                wingPath.moveTo(0, 0);
                wingPath.lineTo(w - slant, 0);
                wingPath.lineTo(w, h * 0.42f);
                wingPath.lineTo(w - slant * 1.4f, h);
                wingPath.lineTo(0, h);
                wingPath.close();
            } else {
                wingPath.moveTo(slant, 0);
                wingPath.lineTo(w, 0);
                wingPath.lineTo(w, h);
                wingPath.lineTo(slant * 1.4f, h);
                wingPath.lineTo(0, h * 0.42f);
                wingPath.close();
            }

            fillPaint.setColor(Color.argb(228, Color.red(surf), Color.green(surf), Color.blue(surf)));
            canvas.drawPath(wingPath, fillPaint);

            railPaint.setColor(accent);
            canvas.drawPath(wingPath, railPaint);
            super.onDraw(canvas);
        }
    }

    // =========================================================================
    // Custom 3D-Style Glowing Disc Telemetry Gauge (CPU GHz / Live FPS)
    // =========================================================================
    private static final class CockpitDiscGauge extends View {
        private String label;
        private String valueText;
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float rgbHue = 0f;

        CockpitDiscGauge(Context ctx, String label, String initialValue) {
            super(ctx);
            this.label = label;
            this.valueText = initialValue;
            float d = ctx.getResources().getDisplayMetrics().density;

            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(2f * d);

            valuePaint.setTextAlign(Paint.Align.CENTER);
            valuePaint.setTextSize(13.5f * d);
            valuePaint.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
            valuePaint.setFontFeatureSettings("tnum");

            labelPaint.setTextAlign(Paint.Align.CENTER);
            labelPaint.setTextSize(9f * d);
            labelPaint.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        }

        void setValueText(String text) {
            this.valueText = text != null ? text : "--";
            invalidate();
        }

        void setLabelText(String text) {
            this.label = text != null ? text : "";
            invalidate();
        }

        void setRgbHue(float hue) {
            this.rgbHue = hue;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            Context ctx = getContext();
            int accent = ThemeManager.getDynamicThemeAccent(ctx, rgbHue);
            float cx = w * 0.5f;
            float discCy = h * 0.62f;
            float rx = w * 0.42f;
            float ry = h * 0.22f;

            glowPaint.setShader(new RadialGradient(cx, discCy, rx,
                    new int[]{Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)), Color.TRANSPARENT},
                    new float[]{0.2f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawOval(cx - rx, discCy - ry, cx + rx, discCy + ry, glowPaint);

            ringPaint.setColor(accent);
            canvas.drawOval(cx - rx * 0.85f, discCy - ry * 0.80f, cx + rx * 0.85f, discCy + ry * 0.80f, ringPaint);
            ringPaint.setAlpha(120);
            canvas.drawOval(cx - rx * 0.55f, discCy - ry * 0.50f, cx + rx * 0.55f, discCy + ry * 0.50f, ringPaint);

            valuePaint.setColor(ThemeManager.isCarbonFibreTheme(ctx)
                    ? ThemeManager.getTextSecondary(ctx) : ThemeManager.getTextPrimary(ctx));
            canvas.drawText(valueText, cx, h * 0.36f, valuePaint);

            labelPaint.setColor(accent);
            float d = ctx.getResources().getDisplayMetrics().density;
            String drawnLabel = TextUtils.ellipsize(
                    label, new android.text.TextPaint(labelPaint),
                    Math.max(1f, w - 4f * d), TextUtils.TruncateAt.END).toString();
            canvas.drawText(drawnLabel, cx, h * 0.94f, labelPaint);
        }
    }

    // =========================================================================
    // Interactive Vertical Segmented Slider (Brightness & Media Volume)
    // =========================================================================
    private static final class SegmentedVerticalSlider extends View {
        interface OnValueChanged {
            void onChanged(float normalized);
        }

        private final String iconGlyph;
        private final OnValueChanged callback;
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float level;
        private float rgbHue = 0f;

        SegmentedVerticalSlider(Context ctx, String iconGlyph, float initialLevel, OnValueChanged callback) {
            super(ctx);
            this.iconGlyph = iconGlyph;
            this.level = initialLevel;
            this.callback = callback;
            glyphPaint.setTextAlign(Paint.Align.CENTER);
            glyphPaint.setTextSize(12f * ctx.getResources().getDisplayMetrics().density);
        }

        void setRgbHue(float hue) {
            this.rgbHue = hue;
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                float usableH = Math.max(1f, getHeight() - 36f);
                float norm = 1f - Math.max(0f, Math.min(1f, event.getY() / usableH));
                level = norm;
                if (callback != null) callback.onChanged(level);
                invalidate();
                return true;
            }
            return super.onTouchEvent(event);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            Context ctx = getContext();
            int accent = ThemeManager.getDynamicThemeAccent(ctx, rgbHue);
            int inactive = ThemeManager.getCardBorderColor(ctx);
            int segments = 12;
            float topPad = 4f;
            float bottomIconArea = 28f;
            float usableH = Math.max(12f, h - topPad - bottomIconArea);
            float step = usableH / segments;
            float barH = Math.max(2f, step * 0.56f);

            int filled = Math.round(level * segments);
            for (int i = 0; i < segments; i++) {
                int idxFromBottom = (segments - 1) - i;
                float y = topPad + i * step;
                float widthFrac = 0.45f + (0.50f * (idxFromBottom / (float) segments));
                float bw = w * widthFrac;
                float left = (w - bw) * 0.5f;
                barPaint.setColor(idxFromBottom < filled ? accent : inactive);
                canvas.drawRoundRect(left, y, left + bw, y + barH, 3f, 3f, barPaint);
            }

            glyphPaint.setColor(ThemeManager.getTextPrimary(ctx));
            canvas.drawText(iconGlyph, w * 0.5f, h - 6f, glyphPaint);
        }
    }
}
