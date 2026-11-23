package com.rk.lavadashboard.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;

import com.rk.lavadashboard.PerformanceGovernor;
import com.rk.lavadashboard.haptics.HapticEngine;

/**
 * 120Hz High-Octane Cybernetic Reactor Overdrive Game Booster Launching Animation.
 * Landscape-optimized (2400x1080) side-by-side HUD:
 *  - Left: Rotating holographic reactor turbine, glowing game icon, counter-rotating cyber rings.
 *  - Right: Real-time telemetry lock sequence (Dimensity 7300, Mali-G615 GPU, 120Hz, 250Hz touch, HyperEngine).
 *  - Hardware-accelerated dual-tier tactile haptics.
 */
public class GameTurboLaunchOverlay extends View {

    private final Activity activity;
    private final String packageName;
    private final String gameTitle;
    private final Drawable gameIcon;

    private Paint paintGlow;
    private Paint paintRing;
    private Paint paintText;
    private Paint paintSubtext;
    private Paint paintTelemetry;

    private float progress = 0f; // 0.0 -> 1.0 over 1200ms
    private float spinAngle = 0f;
    private int lastHapticStage = -1;
    private ValueAnimator masterAnimator;

    private final String[] boostStages = {
            "[OK] INITIALIZING LAVA GAME TURBO ULTRA...",
            "[OK] CPU CORE LOCK: 2.50 GHz OCTA-CORE TIER",
            "[OK] MALI-G615 MC2 GPU PIPELINE PRIORITIZED",
            "[OK] 250Hz ESPORTS TOUCH SAMPLING ENGAGED",
            "[OK] 120Hz ULTRA-SMOOTH DISPLAY REFRESH SYNC",
            "[OK] MEDIATEK HYPERENGINE & DURASPEED ACTIVE",
            ">> TURBO OVERDRIVE ENGAGED - LAUNCHING <<"
    };

    public static void launchGameWithOverdrive(Activity activity, String packageName, String gameTitle, Drawable gameIcon) {
        launchGameWithOverdrive(activity, packageName, gameTitle, gameIcon, null);
    }

    public static void launchWithAnimation(Activity activity, String packageName, String gameTitle, Drawable gameIcon) {
        launchGameWithOverdrive(activity, packageName, gameTitle, gameIcon, null);
    }

    public static void launchGameWithOverdrive(Activity activity, String packageName, String gameTitle, Drawable gameIcon, Runnable onComplete) {
        if (activity == null || packageName == null) return;

        final ViewGroup decorView = (ViewGroup) activity.getWindow().getDecorView();
        final GameTurboLaunchOverlay overlay = new GameTurboLaunchOverlay(activity, packageName, gameTitle, gameIcon, onComplete);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        );
        decorView.addView(overlay, lp);
        overlay.startAnimationSequence(decorView);
    }

    private final Runnable onCompleteCallback;

    public GameTurboLaunchOverlay(Activity activity, String packageName, String gameTitle, Drawable gameIcon) {
        this(activity, packageName, gameTitle, gameIcon, null);
    }

    public GameTurboLaunchOverlay(Activity activity, String packageName, String gameTitle, Drawable gameIcon, Runnable onComplete) {
        super(activity);
        this.activity = activity;
        this.packageName = packageName;
        this.gameTitle = (gameTitle != null) ? gameTitle.toUpperCase() : "GAME";
        this.gameIcon = gameIcon;
        this.onCompleteCallback = onComplete;
        init();
    }

    private void init() {
        setClickable(true);
        setFocusable(true);

        paintGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintGlow.setStyle(Paint.Style.FILL);

        paintRing = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintRing.setStyle(Paint.Style.STROKE);
        paintRing.setStrokeCap(Paint.Cap.ROUND);

        paintText = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintText.setColor(Color.WHITE);
        paintText.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));

        paintSubtext = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintSubtext.setColor(0xFF00E5FF);
        paintSubtext.setTypeface(Typeface.MONOSPACE);

        paintTelemetry = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintTelemetry.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
    }

    public void startAnimationSequence(final ViewGroup parent) {
        HapticEngine.getInstance(activity).click();

        masterAnimator = ValueAnimator.ofFloat(0f, 1f);
        masterAnimator.setDuration(1200); // 1.2 sec cinematic boost sequence
        masterAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        masterAnimator.addUpdateListener(anim -> {
            progress = (float) anim.getAnimatedValue();
            spinAngle += 16f + (progress * 28f);

            int currentStage = Math.min((int) (progress * boostStages.length), boostStages.length - 1);
            if (currentStage != lastHapticStage) {
                lastHapticStage = currentStage;
                HapticEngine.getInstance(activity).tick();
            }
            invalidate();
        });

        masterAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                HapticEngine.getInstance(activity).heavyClick();

                // Launch game intent
                PerformanceGovernor.launchGameWithTurbo(activity, packageName);
                if (onCompleteCallback != null) {
                    try {
                        onCompleteCallback.run();
                    } catch (Throwable ignored) {}
                }

                // Smooth fade out & cleanup
                animate().alpha(0f).setDuration(220).setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator anim) {
                        try {
                            parent.removeView(GameTurboLaunchOverlay.this);
                        } catch (Throwable ignored) {}
                    }
                }).start();
            }
        });

        masterAnimator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        Context context = getContext();
        int accent = ThemeManager.getAccentColor(context);
        int secondary = ThemeManager.getAccentSecondary(context);

        // 1. Deep Obsidian Stealth Glass Backdrop
        canvas.drawColor(0xFA080A10);

        boolean isLandscape = w > h;

        if (isLandscape) {
            drawLandscapeOverdrive(canvas, w, h, accent, secondary);
        } else {
            drawPortraitOverdrive(canvas, w, h, accent, secondary);
        }
    }

    private void drawLandscapeOverdrive(Canvas canvas, int w, int h, int accent, int secondary) {
        float cx = w * 0.28f;
        float cy = h * 0.50f;
        float maxR = h * 0.34f;

        // --- LEFT COLUMN: Reactor Turbine & Holographic Game Icon ---

        // Ambient Plasma Vortex
        float vortexR = maxR * (1.1f + progress * 0.5f);
        int glowCore = (accent & 0x00FFFFFF) | 0x55000000;
        int glowMid = (secondary & 0x00FFFFFF) | 0x22000000;
        RadialGradient vortex = new RadialGradient(
                cx, cy, vortexR,
                new int[]{glowCore, glowMid, 0x00000000},
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP
        );
        paintGlow.setShader(vortex);
        canvas.drawCircle(cx, cy, vortexR, paintGlow);

        // Outer Counter-Rotating Ring (Accent Color)
        paintRing.setColor(accent);
        paintRing.setStrokeWidth(dp(3.5f));
        RectF outerRect = new RectF(cx - maxR * 0.95f, cy - maxR * 0.95f, cx + maxR * 0.95f, cy + maxR * 0.95f);
        canvas.drawArc(outerRect, -spinAngle * 0.8f, 75, false, paintRing);
        canvas.drawArc(outerRect, -spinAngle * 0.8f + 120, 75, false, paintRing);
        canvas.drawArc(outerRect, -spinAngle * 0.8f + 240, 75, false, paintRing);

        // Inner Rotating Ring (Secondary Neon)
        paintRing.setColor(secondary);
        paintRing.setStrokeWidth(dp(2.5f));
        float innerR = maxR * 0.72f;
        RectF innerRect = new RectF(cx - innerR, cy - innerR, cx + innerR, cy + innerR);
        canvas.drawArc(innerRect, spinAngle * 1.3f, 90, false, paintRing);
        canvas.drawArc(innerRect, spinAngle * 1.3f + 180, 90, false, paintRing);

        // Center Game Icon Capsule
        if (gameIcon != null) {
            float iconSize = maxR * 0.70f;
            int left = (int) (cx - iconSize / 2f);
            int top = (int) (cy - iconSize / 2f);
            int right = (int) (cx + iconSize / 2f);
            int bottom = (int) (cy + iconSize / 2f);

            // Icon Background
            RectF iconBgRect = new RectF(left - dp(6), top - dp(6), right + dp(6), bottom + dp(6));
            paintGlow.setShader(null);
            paintGlow.setColor(0xEE141824);
            canvas.drawRoundRect(iconBgRect, dp(14), dp(14), paintGlow);

            paintRing.setColor(accent);
            paintRing.setStrokeWidth(dp(2f));
            canvas.drawRoundRect(iconBgRect, dp(14), dp(14), paintRing);

            gameIcon.setBounds(left, top, right, bottom);
            gameIcon.draw(canvas);
        }

        // --- RIGHT COLUMN: Telemetry Readout & Progress Feed ---
        float rightX = w * 0.48f;
        float startY = cy - maxR * 0.85f;

        // Game Title
        paintText.setTextAlign(Paint.Align.LEFT);
        paintText.setTextSize(sp(20));
        paintText.setColor(Color.WHITE);
        canvas.drawText(gameTitle + " // TURBO OVERDRIVE", rightX, startY, paintText);

        // Hardware Subtitle
        paintSubtext.setTextAlign(Paint.Align.LEFT);
        paintSubtext.setTextSize(sp(11.5f));
        paintSubtext.setColor(secondary);
        canvas.drawText("LAVA // DIMENSITY 7300 MEDIATEK OPTIMIZATION ACTIVE", rightX, startY + dp(22), paintSubtext);

        // Telemetry Stages (Line by Line)
        float telemetryStartY = startY + dp(48);
        int activeStage = Math.min((int) (progress * boostStages.length), boostStages.length - 1);

        for (int i = 0; i < boostStages.length; i++) {
            float lineY = telemetryStartY + (i * dp(22));
            if (i < activeStage) {
                // Completed stage: Laser Green
                paintTelemetry.setColor(0xFF00E676);
                paintTelemetry.setTextSize(sp(11));
                canvas.drawText(boostStages[i], rightX, lineY, paintTelemetry);
            } else if (i == activeStage) {
                // Currently engaging stage: Neon Yellow/White pulsating
                paintTelemetry.setColor(0xFFFFD600);
                paintTelemetry.setTextSize(sp(11.5f));
                canvas.drawText(boostStages[i], rightX, lineY, paintTelemetry);
            } else {
                // Upcoming stage: Dim slate
                paintTelemetry.setColor(0x5590A4AE);
                paintTelemetry.setTextSize(sp(10.5f));
                canvas.drawText(boostStages[i].replace("[OK]", "[..]"), rightX, lineY, paintTelemetry);
            }
        }

        // Horizontal Progress Bar
        float barY = telemetryStartY + (boostStages.length * dp(22)) + dp(12);
        float barW = w * 0.44f;
        float barH = dp(8);

        // Bar Track
        paintGlow.setShader(null);
        paintGlow.setColor(0xFF1B2332);
        canvas.drawRoundRect(new RectF(rightX, barY, rightX + barW, barY + barH), dp(4), dp(4), paintGlow);

        // Bar Fill
        float fillW = barW * Math.min(1.0f, progress);
        if (fillW > 0) {
            LinearGradient barGrad = new LinearGradient(
                    rightX, barY, rightX + fillW, barY,
                    new int[]{accent, secondary, 0xFF00E5FF},
                    null,
                    Shader.TileMode.CLAMP
            );
            paintGlow.setShader(barGrad);
            canvas.drawRoundRect(new RectF(rightX, barY, rightX + fillW, barY + barH), dp(4), dp(4), paintGlow);
        }

        // Percentage Text
        int pct = Math.min(100, (int) (progress * 100));
        paintText.setTextSize(sp(11));
        paintText.setColor(secondary);
        canvas.drawText(pct + "% COMPLETED", rightX + barW - dp(100), barY + dp(22), paintText);
    }

    private void drawPortraitOverdrive(Canvas canvas, int w, int h, int accent, int secondary) {
        float cx = w / 2f;
        float cy = h * 0.40f;
        float maxR = Math.min(w, h) * 0.35f;

        paintText.setTextAlign(Paint.Align.CENTER);
        paintText.setTextSize(sp(18));
        canvas.drawText(gameTitle, cx, cy + maxR + dp(34), paintText);

        int stageIdx = Math.min((int) (progress * boostStages.length), boostStages.length - 1);
        paintSubtext.setTextAlign(Paint.Align.CENTER);
        paintSubtext.setTextSize(sp(11.5f));
        canvas.drawText(boostStages[stageIdx], cx, cy + maxR + dp(62), paintSubtext);
    }

    private float dp(float val) {
        return val * getResources().getDisplayMetrics().density;
    }

    private float sp(float val) {
        return val * getResources().getDisplayMetrics().scaledDensity;
    }
}
