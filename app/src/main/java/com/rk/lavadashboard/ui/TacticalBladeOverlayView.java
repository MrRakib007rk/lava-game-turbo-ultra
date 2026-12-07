package com.rk.lavadashboard.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/**
 * Right-anchored frosted-glass Tactical Side-Blade in-game overlay drawer.
 * Occupies at most 44% of screen width (capped at 340dp), leaving 56%+ of the
 * game viewport unobstructed with tap-anywhere scrim dismissal.
 */
public class TacticalBladeOverlayView extends FrameLayout {

    private final DualWingCockpitView.CockpitActionListener listener;
    private final boolean blurEnabled;
    private final View scrimView;
    private final LinearLayout bladePanel;
    private final int bladeWidthPx;

    private TextView btnPerfMode;
    private TextView cardFpsValue;
    private TextView cardFpsSub;
    private TextView cardCpuValue;
    private TextView cardCpuSub;
    private TextView cardRamValue;
    private TextView cardTempValue;
    private TextView cardTempSub;
    private FrameTimeSparklineView sparklineView;

    private SeekBar brightnessSeek;
    private SeekBar volumeSeek;

    private TextView tileCrosshair;
    private TextView tileAudioEq;
    private TextView tileDpi;
    private TextView tileDndShield;
    private TextView tileNetShield;
    private TextView tileAntiDim;
    private TextView tileTouchLock;
    private TextView tileClutchSnap;
    private TextView tileMuteCalls;
    private TextView tileRamClean;
    private TextView tileRenderScale;
    private TextView tileFpsSync;
    private TextView tileAutoRestore;
    private TextView tileMiniStats;

    private ValueAnimator rgbAnimator;
    private float rgbHue = 0f;
    private boolean isShizukuAvailable = false;
    private int currentRenderScalePct = 0;
    private int currentFpsCap = 0;
    private boolean isClosing = false;

    public TacticalBladeOverlayView(Context context, DualWingCockpitView.CockpitActionListener listener) {
        this(context, listener, false);
    }

    public TacticalBladeOverlayView(Context context,
                                    DualWingCockpitView.CockpitActionListener listener,
                                    boolean blurEnabled) {
        super(context);
        this.listener = listener;
        this.blurEnabled = blurEnabled;

        setLayoutParams(new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int screenW = Math.max(dm.widthPixels, dm.heightPixels);
        this.bladeWidthPx = Math.min(dp(340), (int) (screenW * 0.44f));

        // 1. Full-screen dismiss scrim (56%+ open game area)
        scrimView = new View(context);
        scrimView.setBackgroundColor(blurEnabled ? 0x59000000 : 0x88000000);
        scrimView.setOnClickListener(v -> triggerClose());
        addView(scrimView, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 2. Right-anchored frosted-glass blade
        bladePanel = new LinearLayout(context);
        bladePanel.setOrientation(LinearLayout.VERTICAL);
        bladePanel.setClickable(true);
        bladePanel.setFocusable(true);

        int statusBarH = getStatusBarHeightPx(context);
        bladePanel.setPadding(dp(12), statusBarH + dp(8), dp(12), dp(10));
        applyBladeBackground(context);

        LayoutParams bladeLp = new LayoutParams(bladeWidthPx, ViewGroup.LayoutParams.MATCH_PARENT);
        bladeLp.gravity = Gravity.END;
        addView(bladePanel, bladeLp);

        // 3. Header row (non-scrolling)
        bladePanel.addView(buildHeaderRow(context), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 4. Vertical ScrollView body (280-600 DPI safe)
        ScrollView scrollView = new ScrollView(context);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollLp.topMargin = dp(8);
        bladePanel.addView(scrollView, scrollLp);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 4a. 4-Card Live Telemetry Row
        content.addView(buildTelemetryRow(context), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 4b. Live FrameTimeSparklineView
        sparklineView = new FrameTimeSparklineView(context);
        sparklineView.setClickable(false);
        sparklineView.setFocusable(false);
        LinearLayout.LayoutParams sparkLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        sparkLp.topMargin = dp(6);
        content.addView(sparklineView, sparkLp);

        // 4c. Horizontal Brightness & Volume Sliders
        LinearLayout slidersBox = buildSlidersSection(context);
        LinearLayout.LayoutParams slidersLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slidersLp.topMargin = dp(8);
        content.addView(slidersBox, slidersLp);

        // 4d. 2-Column Glowing Feature Grid
        LinearLayout gridBox = buildFeatureGrid(context);
        LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gridLp.topMargin = dp(8);
        content.addView(gridBox, gridLp);

        // 5. Compact Footer Row (non-scrolling)
        LinearLayout footer = buildFooterRow(context);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerLp.topMargin = dp(8);
        bladePanel.addView(footer, footerLp);

        if (ThemeManager.isRgbTheme(context)) {
            startRgbThemeTicker();
        }
    }

    private void applyBladeBackground(Context ctx) {
        int surface = ThemeManager.getSurfaceColor(ctx);
        int glassBg = Color.argb(232, Color.red(surface), Color.green(surface), Color.blue(surface));
        int accent = ThemeManager.isRgbTheme(ctx)
                ? ThemeManager.getDynamicThemeAccent(ctx, rgbHue)
                : ThemeManager.getAccentColor(ctx);
        float r = dp(18);
        float[] bladeRadii = new float[]{r, r, 0f, 0f, 0f, 0f, r, r};
        android.graphics.drawable.Drawable glass = UiMotionHelper.buildGlassCardDrawable(ctx, 18f, 1.5f);
        GradientDrawable base = (glass instanceof android.graphics.drawable.LayerDrawable)
                ? (GradientDrawable) ((android.graphics.drawable.LayerDrawable) glass).getDrawable(0)
                : (GradientDrawable) glass;
        base.setColor(glassBg);
        base.setCornerRadii(bladeRadii);
        base.setStroke(dp(1.5f), accent);
        if (glass instanceof android.graphics.drawable.LayerDrawable) {
            android.graphics.drawable.Drawable topSheen = ((android.graphics.drawable.LayerDrawable) glass).getDrawable(1);
            if (topSheen instanceof GradientDrawable) {
                ((GradientDrawable) topSheen).setCornerRadii(bladeRadii);
            }
        }
        bladePanel.setBackground(glass);
    }

    private LinearLayout buildHeaderRow(Context ctx) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(ctx);
        title.setText("GAME TURBO // BLADE");
        title.setTextColor(ThemeManager.getTextPrimary(ctx));
        title.setTextSize(11.5f);
        title.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnPerfMode = new TextView(ctx);
        btnPerfMode.setText("BALANCED");
        btnPerfMode.setTextSize(10f);
        btnPerfMode.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        btnPerfMode.setTextColor(ThemeManager.getAccentColor(ctx));
        btnPerfMode.setPadding(dp(10), dp(6), dp(10), dp(6));
        btnPerfMode.setGravity(Gravity.CENTER);
        stylePill(btnPerfMode, ctx, true);
        btnPerfMode.setOnClickListener(v -> {
            UiMotionHelper.hapticToggle(v);
            if (listener != null) listener.onCyclePerformanceMode();
        });
        LinearLayout.LayoutParams modeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        modeLp.setMarginEnd(dp(6));
        row.addView(btnPerfMode, modeLp);

        TextView btnClose = new TextView(ctx);
        btnClose.setText("X");
        btnClose.setTextSize(13f);
        btnClose.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        btnClose.setTextColor(ThemeManager.getTextPrimary(ctx));
        btnClose.setGravity(Gravity.CENTER);
        stylePill(btnClose, ctx, false);
        btnClose.setOnClickListener(v -> triggerClose());
        row.addView(btnClose, new LinearLayout.LayoutParams(dp(44), dp(44)));

        return row;
    }

    private LinearLayout buildTelemetryRow(Context ctx) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);

        cardFpsValue = createCardValueText(ctx);
        cardFpsSub = createCardSubText(ctx);
        cardCpuValue = createCardValueText(ctx);
        cardCpuSub = createCardSubText(ctx);
        cardRamValue = createCardValueText(ctx);
        cardTempValue = createCardValueText(ctx);
        cardTempSub = createCardSubText(ctx);
        UiMotionHelper.applyTabularNumbers(
                cardFpsValue, cardFpsSub, cardCpuValue, cardCpuSub,
                cardRamValue, cardTempValue, cardTempSub);

        row.addView(wrapTelemetryCard(ctx, "FPS", cardFpsValue, cardFpsSub), cardLp(0));
        row.addView(wrapTelemetryCard(ctx, "CPU", cardCpuValue, cardCpuSub), cardLp(dp(5)));
        row.addView(wrapTelemetryCard(ctx, "RAM", cardRamValue, null), cardLp(dp(5)));
        row.addView(wrapTelemetryCard(ctx, "TEMP", cardTempValue, cardTempSub), cardLp(dp(5)));

        return row;
    }

    private LinearLayout.LayoutParams cardLp(int startMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        lp.setMarginStart(startMargin);
        return lp;
    }

    private LinearLayout wrapTelemetryCard(Context ctx, String label, TextView valueTv, TextView subTv) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(4), dp(6), dp(4), dp(6));

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(9));
        bg.setColor(ThemeManager.getCardBackgroundColor(ctx));
        bg.setStroke(dp(1), ThemeManager.getCardBorderColor(ctx));
        card.setBackground(bg);

        TextView lbl = new TextView(ctx);
        lbl.setText(label);
        lbl.setTextSize(8.5f);
        lbl.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        lbl.setTextColor(ThemeManager.getTextSecondary(ctx));
        lbl.setGravity(Gravity.CENTER);
        lbl.setSingleLine(true);
        card.addView(lbl);

        card.addView(valueTv);
        if (subTv != null) {
            card.addView(subTv);
        }
        return card;
    }

    private TextView createCardValueText(Context ctx) {
        TextView tv = new TextView(ctx);
        tv.setText("--");
        tv.setTextSize(10.5f);
        tv.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        tv.setTextColor(ThemeManager.getTextPrimary(ctx));
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        return tv;
    }

    private TextView createCardSubText(Context ctx) {
        TextView tv = new TextView(ctx);
        tv.setText("");
        tv.setTextSize(7.5f);
        tv.setTypeface(ThemeManager.getTypeface(ctx, Typeface.NORMAL));
        tv.setTextColor(ThemeManager.getTextSecondary(ctx));
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        return tv;
    }

    private LinearLayout buildSlidersSection(Context ctx) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(6), dp(8), dp(6));

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(ThemeManager.getCardBackgroundColor(ctx));
        bg.setStroke(dp(1), ThemeManager.getCardBorderColor(ctx));
        box.setBackground(bg);

        brightnessSeek = createTintedSeekBar(ctx);
        brightnessSeek.setMax(100);
        brightnessSeek.setProgress(Math.round(readCurrentBrightnessNorm(ctx) * 100));
        brightnessSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) applyBrightness(ctx, progress / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        volumeSeek = createTintedSeekBar(ctx);
        volumeSeek.setMax(100);
        volumeSeek.setProgress(Math.round(readCurrentVolumeNorm(ctx) * 100));
        volumeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) applyVolume(ctx, progress / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        box.addView(buildSliderRow(ctx, "BRT", brightnessSeek));
        LinearLayout.LayoutParams volRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        volRowLp.topMargin = dp(4);
        box.addView(buildSliderRow(ctx, "VOL", volumeSeek), volRowLp);

        return box;
    }

    private SeekBar createTintedSeekBar(Context ctx) {
        SeekBar sb = new SeekBar(ctx);
        int accent = ThemeManager.getAccentColor(ctx);
        ColorStateList csl = ColorStateList.valueOf(accent);
        sb.setProgressTintList(csl);
        sb.setThumbTintList(csl);
        return sb;
    }

    private LinearLayout buildSliderRow(Context ctx, String label, SeekBar sb) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView lbl = new TextView(ctx);
        lbl.setText(label);
        lbl.setTextSize(9.5f);
        lbl.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        lbl.setTextColor(ThemeManager.getTextSecondary(ctx));
        lbl.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(lbl, new LinearLayout.LayoutParams(dp(32), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(sb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private LinearLayout buildFeatureGrid(Context ctx) {
        LinearLayout grid = new LinearLayout(ctx);
        grid.setOrientation(LinearLayout.VERTICAL);

        tileCrosshair = buildGridToggle(ctx, "AIM\nCrosshair", () -> {
            if (listener != null) listener.onToggleCrosshair();
        });
        tileCrosshair.setOnLongClickListener(v -> {
            if (listener != null) listener.onEditCrosshair();
            return true;
        });
        tileAudioEq = buildGridToggle(ctx, "EQ\nAudio EQ", () -> {
            if (listener != null) listener.onOpenAudioEq();
        });
        tileDpi = buildGridToggle(ctx, "DPI\nGaming DPI", () -> {
            if (listener != null) listener.onOpenGamingDpi();
        });
        tileDndShield = buildGridToggle(ctx, "DND\nShield", () -> {
            if (listener != null) listener.onToggleDnd();
        });
        tileNetShield = buildGridToggle(ctx, "NET\nShield", () -> {
            if (listener != null) listener.onToggleNetShield();
        });
        tileAntiDim = buildGridToggle(ctx, "DIM\nAnti-Dim", () -> {
            if (listener != null) listener.onToggleAntiDim();
        });
        tileTouchLock = buildGridToggle(ctx, "LOCK\nTouch", () -> {
            if (listener != null) listener.onToggleTouchLock();
        });
        tileClutchSnap = buildGridToggle(ctx, "SNAP\nCapture", () -> {
            if (listener != null) listener.onTriggerClutchSnap();
        });
        tileMuteCalls = buildGridToggle(ctx, "CALL\nSilence", () -> {
            if (listener != null) listener.onToggleMuteCalls();
        });
        tileRamClean = buildGridToggle(ctx, "RAM\nClean", () -> {
            if (listener != null) listener.onTriggerRamClean();
        });
        tileRenderScale = buildGridToggle(ctx, "RES\nScale", () -> {
            if (listener != null) listener.onToggleRenderScale();
        });
        tileFpsSync = buildGridToggle(ctx, "FPS\nSync", () -> {
            if (listener != null) listener.onToggleFpsSync();
        });
        tileAutoRestore = buildGridToggle(ctx, "EXIT\nRestore", () -> {
            if (listener != null) listener.onToggleAutoRestore();
        });
        tileMiniStats = buildGridToggle(ctx, "HUD\nMini Stats", () -> {
            if (listener != null) listener.onToggleMiniStats();
        });

        grid.addView(buildToggleRow(ctx, tileCrosshair, tileAudioEq), rowMarginLp(0));
        grid.addView(buildToggleRow(ctx, tileDpi, tileDndShield), rowMarginLp(dp(5)));
        grid.addView(buildToggleRow(ctx, tileNetShield, tileAntiDim), rowMarginLp(dp(5)));
        grid.addView(buildToggleRow(ctx, tileTouchLock, tileClutchSnap), rowMarginLp(dp(5)));
        grid.addView(buildToggleRow(ctx, tileMuteCalls, tileRamClean), rowMarginLp(dp(5)));
        grid.addView(buildToggleRow(ctx, tileRenderScale, tileFpsSync), rowMarginLp(dp(5)));
        grid.addView(buildToggleRow(ctx, tileAutoRestore, tileMiniStats), rowMarginLp(dp(5)));

        return grid;
    }

    private LinearLayout.LayoutParams rowMarginLp(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = top;
        return lp;
    }

    private LinearLayout buildToggleRow(Context ctx, TextView left, TextView right) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(0, dp(44), 1f);
        lpL.setMarginEnd(dp(3));
        row.addView(left, lpL);

        LinearLayout.LayoutParams lpR = new LinearLayout.LayoutParams(0, dp(44), 1f);
        lpR.setMarginStart(dp(3));
        if (right != null) {
            row.addView(right, lpR);
        } else {
            View spacer = new View(ctx);
            row.addView(spacer, lpR);
        }
        return row;
    }

    private TextView buildGridToggle(Context ctx, String label, Runnable onClick) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextSize(9.5f);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(4), dp(3), dp(4), dp(3));
        tv.setMaxLines(2);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        styleTile(tv, false);
        tv.setOnClickListener(v -> {
            UiMotionHelper.hapticToggle(v);
            if (onClick != null) onClick.run();
        });
        return tv;
    }

    private LinearLayout buildFooterRow(Context ctx) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);

        row.addView(buildFooterBtn(ctx, "Home", () -> {
            if (listener != null) listener.onOpenHome();
        }), footerBtnLp(0));
        row.addView(buildFooterBtn(ctx, "Plugins", () -> {
            if (listener != null) listener.onOpenPlugins();
        }), footerBtnLp(dp(4)));
        row.addView(buildFooterBtn(ctx, "Settings", () -> {
            if (listener != null) listener.onOpenSettings();
        }), footerBtnLp(dp(4)));
        row.addView(buildFooterBtn(ctx, "Notes", () -> {
            if (listener != null) listener.onToggleNotes();
        }), footerBtnLp(dp(4)));
        row.addView(buildFooterBtn(ctx, "Browser", () -> {
            if (listener != null) listener.onToggleBrowser();
        }), footerBtnLp(dp(4)));

        return row;
    }

    private LinearLayout.LayoutParams footerBtnLp(int startMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(34), 1f);
        lp.setMarginStart(startMargin);
        return lp;
    }

    private TextView buildFooterBtn(Context ctx, String label, Runnable onClick) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextSize(9f);
        tv.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        tv.setTextColor(ThemeManager.getTextPrimary(ctx));
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        stylePill(tv, ctx, false);
        tv.setOnClickListener(v -> {
            UiMotionHelper.hapticToggle(v);
            if (onClick != null) onClick.run();
        });
        return tv;
    }

    private void stylePill(TextView tv, Context ctx, boolean accentBorder) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(9));
        bg.setColor(ThemeManager.getCardBackgroundColor(ctx));
        bg.setStroke(dp(1), accentBorder ? ThemeManager.getAccentColor(ctx) : ThemeManager.getCardBorderColor(ctx));
        tv.setBackground(bg);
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

    // -------------------------------------------------------------------------
    // Public API Parity with DualWingCockpitView
    // -------------------------------------------------------------------------

    public void setShizukuAvailable(boolean available) {
        if (this.isShizukuAvailable == available) return;
        this.isShizukuAvailable = available;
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
                tileNetShield.setText("NET\nNEEDS SHIZUKU");
            }
            if (tileClutchSnap != null) {
                tileClutchSnap.setAlpha(0.55f);
                tileClutchSnap.setText("SNAP\nNEEDS SHIZUKU");
            }
            if (tileRenderScale != null) {
                tileRenderScale.setAlpha(0.55f);
                tileRenderScale.setText("RES\nNEEDS SHIZUKU");
            }
            if (tileFpsSync != null) {
                tileFpsSync.setAlpha(0.55f);
                tileFpsSync.setText("FPS\nNEEDS SHIZUKU");
            }
            if (tileDpi != null) {
                tileDpi.setAlpha(0.55f);
                tileDpi.setText("DPI\nNEEDS SHIZUKU");
            }
            if (cardFpsValue != null) cardFpsValue.setText("--");
            if (cardFpsSub != null) cardFpsSub.setText("SHIZUKU");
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
            if (cardFpsSub != null && "SHIZUKU".equals(cardFpsSub.getText().toString())) {
                cardFpsSub.setText("");
            }
        }
    }

    public void updateFps(int fpsValue) {
        if (cardFpsValue != null) {
            cardFpsValue.setText(isShizukuAvailable && fpsValue > 0 ? String.valueOf(fpsValue) : "--");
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
        if (cardFpsValue != null) {
            cardFpsValue.setText(isShizukuAvailable && fpsValue > 0 ? String.valueOf(fpsValue) : "--");
        }
        if (cardFpsSub != null) {
            cardFpsSub.setText(isShizukuAvailable ? (displayHz > 0 ? (displayHz + "Hz") : "120Hz") : "SHIZUKU");
        }
        if (cardCpuValue != null) {
            if (bigGhz > 0f) {
                cardCpuValue.setText(String.format(Locale.US, "A78 %.2fG", bigGhz));
                boolean bigThermalDrop = bigGhz < 1.80f && tempC >= 40.0f;
                cardCpuValue.setTextColor(bigThermalDrop ? 0xFFFFB300 : ThemeManager.getTextPrimary(getContext()));
                if (cardCpuSub != null) {
                    cardCpuSub.setText(littleGhz > 0f ? String.format(Locale.US, "A55 %.2fG", littleGhz) : "");
                }
            } else if (littleGhz > 0f) {
                cardCpuValue.setText(String.format(Locale.US, "A55 %.2fG", littleGhz));
                cardCpuValue.setTextColor(ThemeManager.getTextPrimary(getContext()));
                if (cardCpuSub != null) cardCpuSub.setText("");
            } else {
                cardCpuValue.setText(cpuGhzText != null && !cpuGhzText.isEmpty() ? cpuGhzText : "-- GHz");
                cardCpuValue.setTextColor(ThemeManager.getTextPrimary(getContext()));
                if (cardCpuSub != null) cardCpuSub.setText("");
            }
        }
        if (cardRamValue != null) {
            String compactRam = (ramUsage != null && !ramUsage.isEmpty())
                    ? ramUsage.replace(" GB", "G").replace(" gb", "G")
                    : "--";
            cardRamValue.setText(compactRam);
        }
        if (cardTempValue != null) {
            cardTempValue.setText(Float.isFinite(tempC) && tempC > 0f
                    ? String.format(Locale.US, "%.1f\u00B0C", tempC)
                    : "--");
        }
        if (cardTempSub != null) {
            String adpfStr = (adpfLabel != null && !adpfLabel.isEmpty()) ? adpfLabel : "STD";
            int hz = displayHz > 0 ? displayHz : 120;
            cardTempSub.setText(adpfStr + " / " + hz + "Hz");
        }
        if (sparklineView != null) {
            sparklineView.setShizukuAvailable(isShizukuAvailable);
            if (isShizukuAvailable && fpsValue > 0) {
                sparklineView.pushFpsSample(fpsValue);
            }
        }
        if (btnPerfMode != null && perfModeLabel != null) {
            btnPerfMode.setText(perfModeLabel);
        }
    }

    public void updateToggleStates(boolean crosshair, boolean eqOn, boolean dndOn,
                                   boolean netShield, boolean antiDim, boolean touchLock,
                                   boolean muteCalls, boolean renderScale, boolean fpsSync,
                                   boolean autoRestore, boolean miniStats) {
        styleTile(tileCrosshair, crosshair);
        styleTile(tileAudioEq, eqOn);
        styleTile(tileDndShield, dndOn);
        styleTile(tileNetShield, netShield);
        styleTile(tileAntiDim, antiDim);
        styleTile(tileTouchLock, touchLock);
        styleTile(tileMuteCalls, muteCalls);
        styleTile(tileRenderScale, renderScale);
        styleTile(tileFpsSync, fpsSync);
        styleTile(tileAutoRestore, autoRestore);
        styleTile(tileMiniStats, miniStats);
        if (!isShizukuAvailable) {
            styleTile(tileNetShield, false);
            styleTile(tileRenderScale, false);
            styleTile(tileFpsSync, false);
            updateShizukuTiles();
        }
    }

    public void animateOpen() {
        scrimView.setAlpha(0f);
        scrimView.animate().alpha(1f).setDuration(180L).start();
        UiMotionHelper.animateSlideInFromRight(bladePanel, 56f);
    }

    private void triggerClose() {
        if (isClosing) return;
        isClosing = true;
        if (listener != null) listener.onDismissRequested();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0 && h > w) {
            post(this::triggerClose);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (rgbAnimator != null) {
            rgbAnimator.cancel();
            rgbAnimator = null;
        }
    }

    private void startRgbThemeTicker() {
        if (rgbAnimator != null) rgbAnimator.cancel();
        Context ctx = getContext();
        rgbAnimator = ThemeManager.createRgbHueAnimator(ctx, anim -> {
            rgbHue = (float) anim.getAnimatedValue();
            applyBladeBackground(ctx);
            if (sparklineView != null) {
                sparklineView.setAccentColor(ThemeManager.getRgbSpectrumColor(rgbHue));
            }
        });
        rgbAnimator.start();
    }

    // -------------------------------------------------------------------------
    // Hardware Brightness & Volume Helpers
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

    private static int getStatusBarHeightPx(Context ctx) {
        int resId = ctx.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resId > 0 ? ctx.getResources().getDimensionPixelSize(resId) : 0;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
