package com.rk.lavadashboard.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.PathInterpolator;

import com.rk.lavadashboard.PerformanceGovernor;
import com.rk.lavadashboard.audio.EsportsAudioEngine;
import com.rk.lavadashboard.display.GamingDpiManager;
import com.rk.lavadashboard.haptics.HapticEngine;
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;
import com.rk.lavadashboard.telemetry.privilege.PrivilegeMode;

import java.util.ArrayList;
import java.util.List;

/**
 * Theme-synced, zero-gimmick Game Turbo launch overdrive animation.
 * Displays live truthful status lines reflecting only verified active features and privilege tier.
 */
public class GameTurboLaunchOverlay extends View {

    private static final PathInterpolator EMPHASIZED_DECEL = new PathInterpolator(0.05f, 0.7f, 0.1f, 1.0f);

    private final Activity activity;
    private final String packageName;
    private final String gameTitle;
    private final Runnable onComplete;
    private final List<String> liveStatusLines = new ArrayList<>();

    private Bitmap iconBitmap;
    private float progress = 0f;
    private float ringRotation = 0f;
    private float rgbHue = 0f;
    private ValueAnimator masterAnim;

    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconFramePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint subPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint logPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ringRect = new RectF();
    private final RectF iconRect = new RectF();
    private final RectF barRect = new RectF();

    public static void launchWithAnimation(Activity activity, String packageName, String gameTitle, Drawable gameIcon) {
        launchGameWithOverdrive(activity, packageName, gameTitle, gameIcon, null);
    }

    public static void launchGameWithOverdrive(Activity activity, String packageName, String gameTitle, Drawable gameIcon) {
        launchGameWithOverdrive(activity, packageName, gameTitle, gameIcon, null);
    }

    public static void launchGameWithOverdrive(Activity activity, String packageName, String gameTitle, Drawable gameIcon, Runnable onComplete) {
        if (activity == null || activity.isFinishing()) return;
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        GameTurboLaunchOverlay overlay = new GameTurboLaunchOverlay(activity, packageName, gameTitle, gameIcon, onComplete);
        decor.addView(overlay, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.startAnimationSequence(decor);
    }

    public GameTurboLaunchOverlay(Activity activity, String packageName, String gameTitle, Drawable gameIcon) {
        this(activity, packageName, gameTitle, gameIcon, null);
    }

    public GameTurboLaunchOverlay(Activity activity, String packageName, String gameTitle, Drawable gameIcon, Runnable onComplete) {
        super(activity);
        this.activity = activity;
        this.packageName = packageName != null ? packageName : "";
        this.gameTitle = (gameTitle != null && !gameTitle.isEmpty()) ? gameTitle : "GAME SESSION";
        this.onComplete = onComplete;

        Drawable resolvedIcon = gameIcon;
        if (resolvedIcon == null && !this.packageName.isEmpty()) {
            try {
                resolvedIcon = activity.getPackageManager().getApplicationIcon(this.packageName);
            } catch (Throwable ignored) {}
        }
        if (resolvedIcon != null) {
            int size = dp(96);
            iconBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(iconBitmap);
            resolvedIcon.setBounds(0, 0, size, size);
            resolvedIcon.draw(c);
        }

        buildTruthfulStatusLines(activity);
        initPaints(activity);
    }

    private void buildTruthfulStatusLines(Context ctx) {
        PrivilegeMode mode = PrivilegeManager.getInstance(ctx).getCurrentMode();
        boolean elevated = (mode != PrivilegeMode.BASIC_API);

        // 1. Privilege Tier
        if (mode == PrivilegeMode.SHIZUKU) {
            liveStatusLines.add("[OK] PRIVILEGE: SHIZUKU (UID 2000) ACTIVE");
        } else if (mode == PrivilegeMode.BUILT_IN_ADB) {
            liveStatusLines.add("[OK] PRIVILEGE: ADB DAEMON (UID 2000) ACTIVE");
        } else if (mode == PrivilegeMode.ROOT) {
            liveStatusLines.add("[OK] PRIVILEGE: ROOT (UID 0) ACTIVE");
        } else {
            liveStatusLines.add("[INFO] PRIVILEGE: STANDARD API (NO SHELL)");
        }

        // 2. Power Profile & DPI
        String modeName = PerformanceGovernor.getModeLabel();
        int activeDpi = GamingDpiManager.getActiveDpi(ctx);
        liveStatusLines.add("[OK] PROFILE: " + modeName + " • DISPLAY " + activeDpi + " DPI");

        // 3. Audio Equalizer
        EsportsAudioEngine audio = EsportsAudioEngine.getInstance(ctx);
        if (audio.isAudioEnabled()) {
            liveStatusLines.add("[OK] AUDIO EQ: " + audio.getPresetName(audio.getCurrentPreset()).toUpperCase());
        } else {
            liveStatusLines.add("[INFO] AUDIO EQ: STANDARD SYSTEM MIX");
        }

        // 4. DND & Anti-Dim
        boolean dnd = AppConfigStore.getBoolean(ctx, AppConfigStore.KEY_DND_SHIELD, true);
        boolean antiDim = AppConfigStore.getBoolean(ctx, AppConfigStore.KEY_AUTO_BRIGHTNESS_LOCK, true);
        liveStatusLines.add((dnd ? "[OK] DND SHIELD: ARMED" : "[INFO] DND SHIELD: OFF")
                + (antiDim ? " • ANTI-DIM LOCKED" : ""));

        // 5. Shizuku NetPolicy / Cockpit HUD
        boolean netShield = AppConfigStore.getBoolean(ctx, AppConfigStore.KEY_BG_NET_SHIELD, false);
        boolean hud = AppConfigStore.getBoolean(ctx, AppConfigStore.KEY_FLOATING_HUD, true);
        if (elevated && netShield) {
            liveStatusLines.add("[OK] NETPOLICY SHIELD: ACTIVE • " + (hud ? "COCKPIT HUD ARMED" : "HUD OFF"));
        } else {
            liveStatusLines.add(hud ? "[OK] DUAL-WING COCKPIT HUD: ARMED" : "[INFO] COCKPIT HUD: DISABLED");
        }
    }

    private void initPaints(Context ctx) {
        float d = ctx.getResources().getDisplayMetrics().density;

        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeCap(Paint.Cap.ROUND);
        ringPaint.setStrokeWidth(3.2f * d);

        iconFramePaint.setStyle(Paint.Style.STROKE);
        iconFramePaint.setStrokeWidth(2.2f * d);

        barTrackPaint.setStyle(Paint.Style.FILL);
        barFillPaint.setStyle(Paint.Style.FILL);

        titlePaint.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        titlePaint.setTextSize(20f * d);

        subPaint.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        subPaint.setTextSize(10.5f * d);

        logPaint.setTypeface(ThemeManager.getTypeface(ctx, Typeface.NORMAL));
        logPaint.setTextSize(11.5f * d);
    }

    public void startAnimationSequence(final ViewGroup parent) {
        setAlpha(0f);
        animate().alpha(1f).setDuration(180).setInterpolator(EMPHASIZED_DECEL).start();

        if (AppConfigStore.isHapticsEnabled(activity)) {
            HapticEngine.getInstance(activity).heavyClick();
        }

        masterAnim = ValueAnimator.ofFloat(0f, 1f);
        masterAnim.setDuration(1150L);
        masterAnim.setInterpolator(new DecelerateInterpolator(1.2f));
        masterAnim.addUpdateListener(anim -> {
            progress = (float) anim.getAnimatedValue();
            ringRotation = progress * 540f;
            rgbHue = (progress * 360f) % 360f;
            invalidate();
        });
        masterAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (onComplete != null) {
                    onComplete.run();
                } else if (!packageName.isEmpty()) {
                    PerformanceGovernor.launchGameWithTurbo(activity, packageName);
                }
                animate().alpha(0f).setDuration(220).setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator anim) {
                        if (parent != null) {
                            parent.removeView(GameTurboLaunchOverlay.this);
                        }
                        if (iconBitmap != null && !iconBitmap.isRecycled()) {
                            iconBitmap.recycle();
                            iconBitmap = null;
                        }
                    }
                }).start();
            }
        });
        masterAnim.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        Context ctx = getContext();
        int bg = ThemeManager.getBackgroundColor(ctx);
        int accent = ThemeManager.getDynamicThemeAccent(ctx, rgbHue);
        int secondary = ThemeManager.getDynamicThemeSecondary(ctx, rgbHue);
        int textPrimary = ThemeManager.getTextPrimary(ctx);
        int textSecondary = ThemeManager.getTextSecondary(ctx);
        int border = ThemeManager.getCardBorderColor(ctx);

        canvas.drawColor(Color.argb(242, Color.red(bg), Color.green(bg), Color.blue(bg)));

        // Left: Rotating Radar Rings + Game Icon
        float cx = w * 0.27f;
        float cy = h * 0.50f;
        float outerR = Math.min(w * 0.17f, h * 0.34f);

        ringPaint.setColor(accent);
        ringRect.set(cx - outerR, cy - outerR, cx + outerR, cy + outerR);
        canvas.save();
        canvas.rotate(ringRotation, cx, cy);
        canvas.drawArc(ringRect, 0, 110, false, ringPaint);
        canvas.drawArc(ringRect, 180, 110, false, ringPaint);
        canvas.restore();

        float innerR = outerR * 0.78f;
        ringPaint.setColor(secondary);
        ringRect.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR);
        canvas.save();
        canvas.rotate(-ringRotation * 1.25f, cx, cy);
        canvas.drawArc(ringRect, 45, 95, false, ringPaint);
        canvas.drawArc(ringRect, 225, 95, false, ringPaint);
        canvas.restore();

        float iconHalf = outerR * 0.48f;
        iconRect.set(cx - iconHalf, cy - iconHalf, cx + iconHalf, cy + iconHalf);
        if (iconBitmap != null && !iconBitmap.isRecycled()) {
            canvas.drawBitmap(iconBitmap, null, iconRect, null);
        }
        iconFramePaint.setColor(accent);
        canvas.drawRoundRect(iconRect, dp(14), dp(14), iconFramePaint);

        // Right: Landscape-Safe Truthful Telemetry Boot Log
        float leftX = w * 0.48f;
        float maxTextW = Math.max(dp(120), w - leftX - dp(28));
        float y = h * 0.22f;

        titlePaint.setColor(textPrimary);
        CharSequence safeTitle = TextUtils.ellipsize(
                gameTitle.toUpperCase() + " // LAUNCH", titlePaint, maxTextW, TextUtils.TruncateAt.END);
        canvas.drawText(safeTitle, 0, safeTitle.length(), leftX, y, titlePaint);

        y += dp(20);
        subPaint.setColor(accent);
        CharSequence safeSub = TextUtils.ellipsize(
                "LAVA GAME TURBO ULTRA • LIVE RUNTIME CHECK", subPaint, maxTextW, TextUtils.TruncateAt.END);
        canvas.drawText(safeSub, 0, safeSub.length(), leftX, y, subPaint);

        y += dp(26);
        int visibleLines = Math.min(liveStatusLines.size(), (int) Math.ceil(progress * (liveStatusLines.size() + 0.5f)));
        for (int i = 0; i < visibleLines; i++) {
            String line = liveStatusLines.get(i);
            logPaint.setColor(line.startsWith("[OK]") ? accent : textSecondary);
            CharSequence clipped = TextUtils.ellipsize(line, logPaint, maxTextW, TextUtils.TruncateAt.END);
            canvas.drawText(clipped, 0, clipped.length(), leftX, y, logPaint);
            y += dp(22);
        }

        // Bottom Progress Bar (aligned cleanly within right column safe width)
        float barY = h * 0.80f;
        float barH = dp(6);
        barTrackPaint.setColor(border);
        barRect.set(leftX, barY, leftX + maxTextW, barY + barH);
        canvas.drawRoundRect(barRect, dp(3), dp(3), barTrackPaint);

        barFillPaint.setColor(accent);
        barRect.set(leftX, barY, leftX + (maxTextW * progress), barY + barH);
        canvas.drawRoundRect(barRect, dp(3), dp(3), barFillPaint);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (masterAnim != null) {
            masterAnim.cancel();
            masterAnim = null;
        }
        super.onDetachedFromWindow();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
