package com.rk.lavadashboard.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Compact MangoHud-style single-line floating telemetry strip.
 * Displays real SurfaceFlinger FPS, CPU clock, Battery Temp, and compact RAM,
 * with bounds-clamped drag persistence and Touch Lock pass-through support.
 */
public class MiniStatsStripView extends LinearLayout {

    private final TextView fpsView;
    private final TextView cpuView;
    private final TextView tempView;
    private final TextView ramView;
    private final TextView div1;
    private final TextView div2;
    private final TextView div3;

    private WindowManager windowManager;
    private WindowManager.LayoutParams layoutParams;
    private ValueAnimator rgbAnimator;
    private float rgbHue = 0f;
    private boolean locked = false;

    private float downRawX;
    private float downRawY;
    private int startX;
    private int startY;
    private boolean moved;

    public MiniStatsStripView(Context context) {
        super(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(10), dp(5), dp(10), dp(5));

        fpsView = createSegmentView(context, "-- FPS");
        div1 = createDividerView(context);
        cpuView = createSegmentView(context, "-- GHz");
        div2 = createDividerView(context);
        tempView = createSegmentView(context, "--\u00B0C");
        div3 = createDividerView(context);
        ramView = createSegmentView(context, "--");
        UiMotionHelper.applyTabularNumbers(fpsView, cpuView, tempView, ramView);

        addView(fpsView);
        addView(div1);
        addView(cpuView);
        addView(div2);
        addView(tempView);
        addView(div3);
        addView(ramView);

        applyTheme();
        setupDragListener();

        if (ThemeManager.isRgbTheme(context)) {
            startRgbTicker();
        }
    }

    public void attachWindow(WindowManager wm, WindowManager.LayoutParams lp) {
        this.windowManager = wm;
        this.layoutParams = lp;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
        setAlpha(locked ? 0.78f : 1.0f);
        if (layoutParams == null) return;
        if (locked) {
            layoutParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        } else {
            layoutParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }
        if (windowManager != null && isAttachedToWindow()) {
            try {
                windowManager.updateViewLayout(this, layoutParams);
            } catch (Exception ignored) {}
        }
    }

    public void updateStats(int fps, boolean hasTrueFps, String cpuGhz, float tempC, String ramCompact) {
        updateStats(fps, hasTrueFps, cpuGhz, tempC, ramCompact, false);
    }

    public void updateStats(int fps, boolean hasTrueFps, String cpuGhz, float tempC,
                            String ramCompact, boolean cpuThermalDrop) {
        Context ctx = getContext();
        int muted = ThemeManager.getTextSecondary(ctx);
        int primary = ThemeManager.getTextPrimary(ctx);

        if (hasTrueFps && fps > 0) {
            fpsView.setText(fps + " FPS");
            if (fps >= 55) {
                fpsView.setTextColor(0xFF00E676);
            } else if (fps >= 35) {
                fpsView.setTextColor(0xFFFFB300);
            } else {
                fpsView.setTextColor(0xFFFF1744);
            }
        } else {
            fpsView.setText("-- FPS");
            fpsView.setTextColor(muted);
        }

        cpuView.setText(cpuGhz != null && !cpuGhz.isEmpty() ? cpuGhz : "-- GHz");
        cpuView.setTextColor(cpuThermalDrop ? 0xFFFFB300 : primary);

        if (Float.isFinite(tempC) && tempC > 0f) {
            tempView.setText(String.format(Locale.US, "%.1f\u00B0C", tempC));
            if (tempC >= 42.0f) {
                tempView.setTextColor(0xFFFF1744);
            } else if (tempC >= 39.0f) {
                tempView.setTextColor(0xFFFFB300);
            } else {
                tempView.setTextColor(primary);
            }
        } else {
            tempView.setText("--\u00B0C");
            tempView.setTextColor(muted);
        }

        String compactRam = (ramCompact != null && !ramCompact.isEmpty())
                ? ramCompact.replace(" GB", "G").replace(" gb", "G")
                : "--";
        ramView.setText(compactRam);
        ramView.setTextColor(primary);
    }

    public void applyTheme() {
        Context ctx = getContext();
        int surface = ThemeManager.getSurfaceColor(ctx);
        int pillBg = Color.argb(209, Color.red(surface), Color.green(surface), Color.blue(surface));
        int accent = ThemeManager.isRgbTheme(ctx)
                ? ThemeManager.getDynamicThemeAccent(ctx, rgbHue)
                : ThemeManager.getAccentColor(ctx);

        android.graphics.drawable.Drawable glass = UiMotionHelper.buildGlassCardDrawable(ctx, 14f, 1f);
        GradientDrawable bg = (glass instanceof android.graphics.drawable.LayerDrawable)
                ? (GradientDrawable) ((android.graphics.drawable.LayerDrawable) glass).getDrawable(0)
                : (GradientDrawable) glass;
        bg.setCornerRadius(dp(14));
        bg.setColor(pillBg);
        bg.setStroke(dp(1), accent);
        setBackground(glass);

        int divColor = ThemeManager.getTextSecondary(ctx);
        int subtleDiv = Color.argb(120, Color.red(divColor), Color.green(divColor), Color.blue(divColor));
        div1.setTextColor(subtleDiv);
        div2.setTextColor(subtleDiv);
        div3.setTextColor(subtleDiv);
    }

    private TextView createSegmentView(Context ctx, String initialText) {
        TextView tv = new TextView(ctx);
        tv.setText(initialText);
        tv.setTextSize(11f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setFontFeatureSettings("tnum");
        tv.setSingleLine(true);
        tv.setTextColor(ThemeManager.getTextPrimary(ctx));
        return tv;
    }

    private TextView createDividerView(Context ctx) {
        TextView tv = new TextView(ctx);
        tv.setText(" | ");
        tv.setTextSize(10.5f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL);
        tv.setSingleLine(true);
        return tv;
    }

    private void setupDragListener() {
        setOnTouchListener((v, event) -> {
            if (locked || layoutParams == null || windowManager == null) return false;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downRawX = event.getRawX();
                    downRawY = event.getRawY();
                    startX = layoutParams.x;
                    startY = layoutParams.y;
                    moved = false;
                    return true;

                case MotionEvent.ACTION_MOVE:
                    float dx = event.getRawX() - downRawX;
                    float dy = event.getRawY() - downRawY;
                    if (!moved && (Math.abs(dx) > dp(4) || Math.abs(dy) > dp(4))) {
                        moved = true;
                    }
                    if (moved) {
                        DisplayMetrics dm = getResources().getDisplayMetrics();
                        int maxX = Math.max(0, dm.widthPixels - Math.max(getWidth(), dp(120)));
                        int maxY = Math.max(0, dm.heightPixels - Math.max(getHeight(), dp(28)));
                        layoutParams.x = Math.max(0, Math.min(maxX, startX + Math.round(dx)));
                        layoutParams.y = Math.max(0, Math.min(maxY, startY + Math.round(dy)));
                        try {
                            windowManager.updateViewLayout(MiniStatsStripView.this, layoutParams);
                        } catch (Exception ignored) {}
                    }
                    return true;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (moved) {
                        AppConfigStore.setInt(getContext(), AppConfigStore.KEY_MINI_STATS_X, layoutParams.x);
                        AppConfigStore.setInt(getContext(), AppConfigStore.KEY_MINI_STATS_Y, layoutParams.y);
                    }
                    return true;
            }
            return false;
        });
    }

    private void startRgbTicker() {
        if (rgbAnimator != null) rgbAnimator.cancel();
        Context ctx = getContext();
        rgbAnimator = ThemeManager.createRgbHueAnimator(ctx, anim -> {
            rgbHue = (float) anim.getAnimatedValue();
            applyTheme();
        });
        rgbAnimator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (rgbAnimator != null) {
            rgbAnimator.cancel();
            rgbAnimator = null;
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
