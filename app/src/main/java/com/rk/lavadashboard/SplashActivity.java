package com.rk.lavadashboard;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import com.rk.lavadashboard.ui.ThemeManager;

/**
 * Landscape-optimized Splash Screen with centered brand lockup,
 * theme-reactive/RGB sweeping reactor ring loader, and Gemini-style spring entrance/exit.
 */
public class SplashActivity extends Activity {

    private static final long SPLASH_DURATION_MS = 1050L;
    private static final PathInterpolator EMPHASIZED_DECEL = new PathInterpolator(0.05f, 0.7f, 0.1f, 1.0f);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private FrameLayout rootContainer;
    private FrameLayout logoCluster;
    private ReactorRingLoaderView ringLoader;
    private TextView brandTitle;
    private TextView brandSubtitle;
    private View progressTrack;
    private View progressFill;
    private ValueAnimator progressAnim;
    private boolean launchedNext = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        requestWindowFeature(Window.FEATURE_NO_TITLE);
        ThemeManager.applySystemBars(this);

        int bgColor = ThemeManager.getBackgroundColor(this);
        int textPrimary = ThemeManager.getTextPrimary(this);
        int textSecondary = ThemeManager.getTextSecondary(this);
        int accent = ThemeManager.getAccentColor(this);

        rootContainer = new FrameLayout(this);
        rootContainer.setBackgroundColor(bgColor);

        // Centered vertical brand stack (fixes left-aligned text bug)
        LinearLayout centerStack = new LinearLayout(this);
        centerStack.setOrientation(LinearLayout.VERTICAL);
        centerStack.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams stackLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        );

        // Animated Reactor Ring + App Logo Cluster
        logoCluster = new FrameLayout(this);
        int ringSize = dp(116);
        ringLoader = new ReactorRingLoaderView(this);
        logoCluster.addView(ringLoader, new FrameLayout.LayoutParams(ringSize, ringSize, Gravity.CENTER));

        ImageView iconView = new ImageView(this);
        iconView.setImageResource(R.mipmap.ic_launcher);
        iconView.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        iconView.setClipToOutline(true);
        int iconSize = dp(64);
        logoCluster.addView(iconView, new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));

        LinearLayout.LayoutParams clusterLp = new LinearLayout.LayoutParams(ringSize, ringSize);
        clusterLp.gravity = Gravity.CENTER_HORIZONTAL;
        centerStack.addView(logoCluster, clusterLp);

        // Centered Brand Title
        brandTitle = new TextView(this);
        brandTitle.setText("GAME TURBO ULTRA");
        brandTitle.setTextSize(22);
        brandTitle.setLetterSpacing(0.12f);
        brandTitle.setTypeface(ThemeManager.getTypeface(this, Typeface.BOLD));
        brandTitle.setTextColor(textPrimary);
        brandTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.gravity = Gravity.CENTER_HORIZONTAL;
        titleLp.topMargin = dp(14);
        centerStack.addView(brandTitle, titleLp);

        // Centered Subtitle
        brandSubtitle = new TextView(this);
        brandSubtitle.setText("XTECH TECHNOLOGIES  •  ESPORTS ENGINE");
        brandSubtitle.setTextSize(10.5f);
        brandSubtitle.setLetterSpacing(0.16f);
        brandSubtitle.setTypeface(ThemeManager.getTypeface(this, Typeface.NORMAL));
        brandSubtitle.setTextColor(textSecondary);
        brandSubtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.gravity = Gravity.CENTER_HORIZONTAL;
        subLp.topMargin = dp(4);
        centerStack.addView(brandSubtitle, subLp);

        // Sleek Minimal Loading Bar
        FrameLayout barHolder = new FrameLayout(this);
        int barW = dp(180);
        int barH = dp(3);

        progressTrack = new View(this);
        progressTrack.setBackgroundColor(ThemeManager.getCardBorderColor(this));
        barHolder.addView(progressTrack, new FrameLayout.LayoutParams(barW, barH));

        progressFill = new View(this);
        progressFill.setBackgroundColor(accent);
        progressFill.setPivotX(0f);
        progressFill.setScaleX(0.05f);
        barHolder.addView(progressFill, new FrameLayout.LayoutParams(barW, barH));

        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(barW, barH);
        barLp.gravity = Gravity.CENTER_HORIZONTAL;
        barLp.topMargin = dp(16);
        centerStack.addView(barHolder, barLp);

        rootContainer.addView(centerStack, stackLp);
        setContentView(rootContainer);

        // Prepare initial hidden states for fluid entrance
        logoCluster.setScaleX(0.72f);
        logoCluster.setScaleY(0.72f);
        logoCluster.setAlpha(0f);

        brandTitle.setTranslationY(dp(12));
        brandTitle.setAlpha(0f);

        brandSubtitle.setTranslationY(dp(10));
        brandSubtitle.setAlpha(0f);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (launchedNext) return;

        if (!ValueAnimator.areAnimatorsEnabled()) {
            navigateToMain();
            return;
        }

        ringLoader.start();

        // 1. Logo Cluster spring pop-in
        logoCluster.animate().alpha(1f).setDuration(240).setInterpolator(EMPHASIZED_DECEL).start();
        SpringAnimation sx = new SpringAnimation(logoCluster, DynamicAnimation.SCALE_X, 1f);
        sx.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_LOW_BOUNCY).setStiffness(SpringForce.STIFFNESS_MEDIUM);
        sx.start();
        SpringAnimation sy = new SpringAnimation(logoCluster, DynamicAnimation.SCALE_Y, 1f);
        sy.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_LOW_BOUNCY).setStiffness(SpringForce.STIFFNESS_MEDIUM);
        sy.start();

        // 2. Staggered Title & Subtitle rise
        brandTitle.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(90)
                .setDuration(300)
                .setInterpolator(EMPHASIZED_DECEL)
                .start();

        brandSubtitle.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(160)
                .setDuration(300)
                .setInterpolator(EMPHASIZED_DECEL)
                .start();

        // 3. Smooth loading bar sweep (cycles RGB color if RGB theme active)
        progressAnim = ValueAnimator.ofFloat(0.05f, 1.0f);
        progressAnim.setDuration(SPLASH_DURATION_MS - 180L);
        progressAnim.setInterpolator(EMPHASIZED_DECEL);
        progressAnim.addUpdateListener(a -> {
            float fraction = (float) a.getAnimatedValue();
            progressFill.setScaleX(fraction);
            if (ThemeManager.isRgbTheme(this)) {
                progressFill.setBackgroundColor(ThemeManager.getRgbSpectrumColor(fraction * 300f));
            }
        });
        progressAnim.start();

        // 4. Fluid zoom-fade exit handoff into MainActivity
        handler.postDelayed(this::playExitAndLaunch, SPLASH_DURATION_MS);
    }

    private void playExitAndLaunch() {
        if (launchedNext || isFinishing()) return;
        rootContainer.animate()
                .alpha(0f)
                .scaleX(1.06f)
                .scaleY(1.06f)
                .setDuration(180)
                .setInterpolator(EMPHASIZED_DECEL)
                .withEndAction(this::navigateToMain)
                .start();
    }

    private void navigateToMain() {
        if (launchedNext) return;
        launchedNext = true;
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, android.R.anim.fade_in, android.R.anim.fade_out);
        } else {
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        }
        finish();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacksAndMessages(null);
        if (ringLoader != null) ringLoader.stop();
        if (progressAnim != null) progressAnim.cancel();
        if (logoCluster != null) logoCluster.animate().cancel();
        if (brandTitle != null) brandTitle.animate().cancel();
        if (brandSubtitle != null) brandSubtitle.animate().cancel();
        if (rootContainer != null) rootContainer.animate().cancel();
        super.onPause();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    /**
     * Lightweight Canvas rotating reactor halo (cycles full RGB in RGB theme).
     */
    private static final class ReactorRingLoaderView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sweepPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private ValueAnimator spinAnimator;
        private float angle = 0f;
        private float rgbHue = 0f;

        ReactorRingLoaderView(Context context) {
            super(context);
            float stroke = 3.2f * context.getResources().getDisplayMetrics().density;

            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(stroke * 0.6f);
            trackPaint.setColor(ThemeManager.getCardBorderColor(context));

            sweepPaint.setStyle(Paint.Style.STROKE);
            sweepPaint.setStrokeWidth(stroke);
            sweepPaint.setStrokeCap(Paint.Cap.ROUND);
        }

        void start() {
            stop();
            spinAnimator = ValueAnimator.ofFloat(0f, 360f);
            spinAnimator.setDuration(1400L);
            spinAnimator.setRepeatCount(ValueAnimator.INFINITE);
            spinAnimator.setInterpolator(new LinearInterpolator());
            spinAnimator.addUpdateListener(a -> {
                angle = (float) a.getAnimatedValue();
                rgbHue = (rgbHue + 3.2f) % 360f;
                invalidate();
            });
            spinAnimator.start();
        }

        void stop() {
            if (spinAnimator != null) {
                spinAnimator.cancel();
                spinAnimator = null;
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float pad = sweepPaint.getStrokeWidth() + 4f;
            bounds.set(pad, pad, getWidth() - pad, getHeight() - pad);

            float cx = getWidth() * 0.5f;
            float cy = getHeight() * 0.5f;
            float radius = (Math.min(getWidth(), getHeight()) * 0.5f) - pad;

            canvas.drawCircle(cx, cy, radius, trackPaint);

            int primary = ThemeManager.getDynamicThemeAccent(getContext(), rgbHue);
            int secondary = ThemeManager.getDynamicThemeSecondary(getContext(), rgbHue);
            sweepPaint.setShader(new SweepGradient(cx, cy,
                    new int[]{0x00000000, secondary, primary}, new float[]{0f, 0.55f, 1f}));

            canvas.save();
            canvas.rotate(angle, cx, cy);
            canvas.drawArc(bounds, -90f, 250f, false, sweepPaint);
            canvas.restore();
        }
    }
}
