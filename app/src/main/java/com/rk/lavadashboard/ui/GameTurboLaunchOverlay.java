package com.rk.lavadashboard.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

import com.rk.lavadashboard.PerformanceGovernor;

/**
 * 120Hz High-Octane Cybernetic Reactor Overdrive Game Booster Launching Animation.
 * Displays accelerating reactor turbine, expanding plasma shockwaves, and real-time
 * CPU/GPU/Touch/120Hz telemetry locking sequence before transitioning into the game.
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

    private float progress = 0f; // 0.0 -> 1.0 over 1200ms
    private float spinAngle = 0f;
    private ValueAnimator masterAnimator;

    private final String[] boostStages = {
            "INITIALIZING LAVA GAME TURBO ULTRA...",
            "LOCKING CPU GOVERNOR: 2.50 GHz PERFORMANCE CORE",
            "PRIORITIZING MALI-G615 GPU PIPELINE",
            "ENGAGING 250Hz ESPORTS TOUCH SAMPLING",
            "SYNCHRONIZING 120Hz ULTRA-SMOOTH REFRESH RATE",
            ">> TURBO OVERDRIVE ACTIVE - LAUNCHING <<"
    };

    public static void launchGameWithOverdrive(Activity activity, String packageName, String gameTitle, Drawable gameIcon) {
        if (activity == null || packageName == null) return;

        final ViewGroup decorView = (ViewGroup) activity.getWindow().getDecorView();
        final GameTurboLaunchOverlay overlay = new GameTurboLaunchOverlay(activity, packageName, gameTitle, gameIcon);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        );
        decorView.addView(overlay, lp);
        overlay.startAnimationSequence(decorView);
    }

    public GameTurboLaunchOverlay(Activity activity, String packageName, String gameTitle, Drawable gameIcon) {
        super(activity);
        this.activity = activity;
        this.packageName = packageName;
        this.gameTitle = (gameTitle != null) ? gameTitle.toUpperCase() : "GAME";
        this.gameIcon = gameIcon;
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
        paintText.setTypeface(Typeface.MONOSPACE);
        paintText.setTextAlign(Paint.Align.CENTER);

        paintSubtext = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintSubtext.setColor(0xFF00E5FF);
        paintSubtext.setTypeface(Typeface.MONOSPACE);
        paintSubtext.setTextAlign(Paint.Align.CENTER);
    }

    public void startAnimationSequence(final ViewGroup parent) {
        // Haptic startup pulse
        try {
            Vibrator v = (Vibrator) activity.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(80);
        } catch (Throwable ignored) {}

        // Master 1200ms Overdrive Animator
        masterAnimator = ValueAnimator.ofFloat(0f, 1f);
        masterAnimator.setDuration(1200);
        masterAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        masterAnimator.addUpdateListener(anim -> {
            progress = (float) anim.getAnimatedValue();
            spinAngle += 18f + (progress * 24f); // accelerating spin
            invalidate();
        });

        masterAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                // Secondary clutch shockwave vibration
                try {
                    Vibrator v = (Vibrator) activity.getSystemService(Context.VIBRATOR_SERVICE);
                    if (v != null) v.vibrate(50);
                } catch (Throwable ignored) {}

                // Launch game intent
                PerformanceGovernor.launchGameWithTurbo(activity, packageName);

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

        float cx = w / 2f;
        float cy = h * 0.42f;
        float maxR = Math.min(w, h) * 0.40f;

        // 1. Deep Obsidian Stealth Backdrop
        canvas.drawColor(0xFA06080D);

        // 2. Radial Speed/Plasma Vortex
        float vortexR = maxR * (1.2f + progress * 0.8f);
        RadialGradient vortex = new RadialGradient(
                cx, cy, vortexR,
                new int[]{0x55FF3D00, 0x22FF6E40, 0x00000000},
                new float[]{0f, 0.4f, 1f},
                Shader.TileMode.CLAMP
        );
        paintGlow.setShader(vortex);
        canvas.drawCircle(cx, cy, vortexR, paintGlow);

        // 3. Dual Accelerating Cybernetic Rings
        // Outer Ring (Counter-clockwise)
        paintRing.setColor(0xFFFF3D00);
        paintRing.setStrokeWidth(dp(4));
        RectF outerRect = new RectF(cx - maxR * 0.90f, cy - maxR * 0.90f, cx + maxR * 0.90f, cy + maxR * 0.90f);
        canvas.drawArc(outerRect, -spinAngle * 0.8f, 75, false, paintRing);
        canvas.drawArc(outerRect, -spinAngle * 0.8f + 120, 75, false, paintRing);
        canvas.drawArc(outerRect, -spinAngle * 0.8f + 240, 75, false, paintRing);

        // Inner Ring (Clockwise, Neon Cyan)
        paintRing.setColor(0xFF00E5FF);
        paintRing.setStrokeWidth(dp(3));
        float innerR = maxR * 0.68f;
        RectF innerRect = new RectF(cx - innerR, cy - innerR, cx + innerR, cy + innerR);
        canvas.drawArc(innerRect, spinAngle * 1.4f, 90, false, paintRing);
        canvas.drawArc(innerRect, spinAngle * 1.4f + 180, 90, false, paintRing);

        // 4. Center Holographic Game Icon
        if (gameIcon != null) {
            float iconSize = maxR * 0.72f;
            int left = (int) (cx - iconSize / 2f);
            int top = (int) (cy - iconSize / 2f);
            int right = (int) (cx + iconSize / 2f);
            int bottom = (int) (cy + iconSize / 2f);

            // Glowing Icon Frame
            RectF iconBgRect = new RectF(left - dp(6), top - dp(6), right + dp(6), bottom + dp(6));
            paintRing.setColor(0xFFFF6E40);
            paintRing.setStrokeWidth(dp(2));
            canvas.drawRoundRect(iconBgRect, dp(16), dp(16), paintRing);

            gameIcon.setBounds(left, top, right, bottom);
            gameIcon.draw(canvas);
        }

        // 5. Game Title Header
        paintText.setTextSize(sp(20));
        paintText.setFakeBoldText(true);
        canvas.drawText(gameTitle, cx, cy + maxR + dp(38), paintText);

        // 6. Real-Time Telemetry Boost Stage Text
        int stageIdx = Math.min((int) (progress * boostStages.length), boostStages.length - 1);
        paintSubtext.setTextSize(sp(12));
        paintSubtext.setFakeBoldText(true);
        canvas.drawText(boostStages[stageIdx], cx, cy + maxR + dp(70), paintSubtext);

        // 7. Dynamic 120Hz Progress Energy Bar
        float barW = w * 0.65f;
        float barH = dp(6);
        float barY = cy + maxR + dp(95);
        float barLeft = cx - (barW / 2f);

        // Track
        paintGlow.setShader(null);
        paintGlow.setColor(0xFF1E2838);
        canvas.drawRoundRect(new RectF(barLeft, barY, barLeft + barW, barY + barH), dp(3), dp(3), paintGlow);

        // Filled Energy
        LinearGradient barGrad = new LinearGradient(
                barLeft, barY, barLeft + (barW * progress), barY,
                new int[]{0xFFFF3D00, 0xFFFF6E40, 0xFF00E5FF},
                null,
                Shader.TileMode.CLAMP
        );
        paintGlow.setShader(barGrad);
        canvas.drawRoundRect(new RectF(barLeft, barY, barLeft + (barW * progress), barY + barH), dp(3), dp(3), paintGlow);
    }

    private float dp(float val) {
        return val * getResources().getDisplayMetrics().density;
    }

    private float sp(float val) {
        return val * getResources().getDisplayMetrics().scaledDensity;
    }
}
