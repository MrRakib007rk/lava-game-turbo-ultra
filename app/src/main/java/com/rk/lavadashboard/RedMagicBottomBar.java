package com.rk.lavadashboard;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.rk.lavadashboard.haptics.HapticEngine;
import com.rk.lavadashboard.ui.ThemeManager;

/**
 * RedMagic Floating Bottom Action & Navigation Capsule Bar.
 * Features:
 *  - Center Dual-Pill tab switcher: "Game Lobby" vs "Super Base".
 *  - Animated micro-motion graphics icons in action capsules (Turbo Cool fan, Footsteps EQ bars, etc.).
 *  - 120Hz smooth motion throttled to 60 FPS when idle for > 10 seconds.
 *  - View mode switcher ("[::] 3D CAROUSEL" vs "[◎] LAVA REACTOR").
 */
public class RedMagicBottomBar extends FrameLayout {

    public interface OnBottomBarActionListener {
        void onTabSelected(boolean isGameLobby);
        void onToggleCoolingFan();
        void onToggleRainbowRibbon();
        void onToggleShieldNotification();
        void onToggleBlockCalls();
        void onToggleViewMode();
        void onOpenAudioEq();
        void onToggleTabletFov();
        void onOpenThemeSelector();
        void onOpenDisplayColorSelector();
    }

    private OnBottomBarActionListener listener;

    private Button tabLobby;
    private Button tabSuperBase;

    private MotionCapsuleView btnCoolingFan;
    private MotionCapsuleView btnRainbowRibbon;
    private MotionCapsuleView btnShieldNotif;
    private MotionCapsuleView btnBlockCalls;
    private MotionCapsuleView btnTabletFov;
    private MotionCapsuleView btnAudioEq;
    private MotionCapsuleView btnTheme;
    private Button btnViewMode;

    private boolean isCoolingFanActive = true;
    private boolean isShieldActive = false;
    private boolean isBlockCallsActive = false;
    private boolean isCarouselMode = true;

    private static long lastInteractionTime = SystemClock.uptimeMillis();

    public RedMagicBottomBar(Context context) {
        super(context);
        init(context);
    }

    public RedMagicBottomBar(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        setPadding(dp(8), dp(4), dp(8), dp(4));

        GradientDrawable capsuleBg = new GradientDrawable();
        capsuleBg.setColor(0xF00A0D15);
        capsuleBg.setCornerRadius(dp(24));
        capsuleBg.setStroke(dp(1.5f), ThemeManager.getAccentColor(context));
        setBackground(capsuleBg);

        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setGravity(Gravity.CENTER);

        // ---------------------------------------------------------------------
        // Row 1: Center Tab Switcher ("Game Lobby" vs "Super Base") + View Mode
        // ---------------------------------------------------------------------
        LinearLayout topRow = new LinearLayout(context);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER);
        topRow.setPadding(0, 0, 0, dp(4));

        LinearLayout tabPill = new LinearLayout(context);
        tabPill.setOrientation(LinearLayout.HORIZONTAL);
        tabPill.setGravity(Gravity.CENTER);
        tabPill.setPadding(dp(2), dp(2), dp(2), dp(2));

        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(0xFF131826);
        pillBg.setCornerRadius(dp(16));
        pillBg.setStroke(dp(1), 0xFF2A364F);
        tabPill.setBackground(pillBg);

        tabLobby = createTabButton("GAME LOBBY", true);
        tabSuperBase = createTabButton("SUPER BASE", false);

        tabLobby.setOnClickListener(v -> {
            lastInteractionTime = SystemClock.uptimeMillis();
            selectTab(true);
        });
        tabSuperBase.setOnClickListener(v -> {
            lastInteractionTime = SystemClock.uptimeMillis();
            selectTab(false);
        });

        tabPill.addView(tabLobby);
        tabPill.addView(tabSuperBase);
        topRow.addView(tabPill);

        // Mode switch icon button
        btnViewMode = new Button(context);
        btnViewMode.setText(isCarouselMode ? "[::] 3D CAROUSEL" : "[◎] LAVA REACTOR");
        btnViewMode.setTextColor(0xFF00E5FF);
        btnViewMode.setTextSize(10f);
        btnViewMode.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        btnViewMode.setPadding(dp(10), dp(2), dp(10), dp(2));

        GradientDrawable vmBg = new GradientDrawable();
        vmBg.setColor(0xFF172033);
        vmBg.setCornerRadius(dp(14));
        vmBg.setStroke(dp(1), 0xFF00E5FF);
        btnViewMode.setBackground(vmBg);

        btnViewMode.setOnClickListener(v -> {
            lastInteractionTime = SystemClock.uptimeMillis();
            HapticEngine.getInstance(getContext()).click();
            isCarouselMode = !isCarouselMode;
            btnViewMode.setText(isCarouselMode ? "[::] 3D CAROUSEL" : "[◎] LAVA REACTOR");
            if (listener != null) listener.onToggleViewMode();
        });

        LinearLayout.LayoutParams vmParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(32)
        );
        vmParams.setMargins(dp(10), 0, 0, 0);
        topRow.addView(btnViewMode, vmParams);

        mainLayout.addView(topRow);

        // ---------------------------------------------------------------------
        // Row 2: Horizontally Scrollable Animated Action Capsules
        // ---------------------------------------------------------------------
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);

        LinearLayout actionsRow = new LinearLayout(context);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionsRow.setGravity(Gravity.CENTER_VERTICAL);

        btnCoolingFan = new MotionCapsuleView(context, "Turbo Cool", MicroMotionIconView.TYPE_FAN, isCoolingFanActive, 0xFFFF3D00);
        btnCoolingFan.setOnClickListener(v -> {
            lastInteractionTime = SystemClock.uptimeMillis();
            HapticEngine.getInstance(getContext()).heavyClick();
            isCoolingFanActive = !isCoolingFanActive;
            btnCoolingFan.setActive(isCoolingFanActive);
            if (listener != null) listener.onToggleCoolingFan();
        });

        btnRainbowRibbon = new MotionCapsuleView(context, "Display Color", MicroMotionIconView.TYPE_COLOR, false, 0xFF00E5FF);
        btnRainbowRibbon.setOnClickListener(v -> {
            lastInteractionTime = SystemClock.uptimeMillis();
            HapticEngine.getInstance(getContext()).click();
            if (listener != null) listener.onOpenDisplayColorSelector();
        });

        btnShieldNotif = new MotionCapsuleView(context, "Game DND", MicroMotionIconView.TYPE_SHIELD, isShieldActive, 0xFF00E676);
        btnShieldNotif.setOnClickListener(v -> {
            lastInteractionTime = SystemClock.uptimeMillis();
            HapticEngine.getInstance(getContext()).click();
            isShieldActive = !isShieldActive;
            btnShieldNotif.setActive(isShieldActive);
            if (listener != null) listener.onToggleShieldNotification();
        });

        btnBlockCalls = new MotionCapsuleView(context, "Mute Calls", MicroMotionIconView.TYPE_PHONE, isBlockCallsActive, 0xFFFFB800);
        btnBlockCalls.setOnClickListener(v -> {
            lastInteractionTime = SystemClock.uptimeMillis();
            HapticEngine.getInstance(getContext()).click();
            isBlockCallsActive = !isBlockCallsActive;
            btnBlockCalls.setActive(isBlockCallsActive);
            if (listener != null) listener.onToggleBlockCalls();
        });

        btnTabletFov = new MotionCapsuleView(context, "Gaming DPI", MicroMotionIconView.TYPE_DPI, false, 0xFF80CBC4);
        btnTabletFov.setOnClickListener(v -> {
            lastInteractionTime = SystemClock.uptimeMillis();
            HapticEngine.getInstance(getContext()).click();
            if (listener != null) listener.onToggleTabletFov();
        });

        btnAudioEq = new MotionCapsuleView(context, "Footsteps EQ", MicroMotionIconView.TYPE_EQUALIZER, false, 0xFFCE93D8);
        btnAudioEq.setOnClickListener(v -> {
            lastInteractionTime = SystemClock.uptimeMillis();
            HapticEngine.getInstance(getContext()).click();
            if (listener != null) listener.onOpenAudioEq();
        });

        btnTheme = new MotionCapsuleView(context, "App Theme", MicroMotionIconView.TYPE_THEME, false, 0xFFFF8A80);
        btnTheme.setOnClickListener(v -> {
            lastInteractionTime = SystemClock.uptimeMillis();
            HapticEngine.getInstance(getContext()).click();
            if (listener != null) listener.onOpenThemeSelector();
        });

        actionsRow.addView(btnCoolingFan);
        actionsRow.addView(btnRainbowRibbon);
        actionsRow.addView(btnShieldNotif);
        actionsRow.addView(btnBlockCalls);
        actionsRow.addView(btnTabletFov);
        actionsRow.addView(btnAudioEq);
        actionsRow.addView(btnTheme);

        scroll.addView(actionsRow);
        mainLayout.addView(scroll);

        addView(mainLayout, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void setViewMode(boolean isCarousel) {
        this.isCarouselMode = isCarousel;
        if (btnViewMode != null) {
            btnViewMode.setText(isCarouselMode ? "[::] 3D CAROUSEL" : "[◎] LAVA REACTOR");
        }
    }

    public void setOnActionListener(OnBottomBarActionListener listener) {
        this.listener = listener;
    }

    public void selectTab(boolean isLobby) {
        HapticEngine.getInstance(getContext()).click();
        styleTabButton(tabLobby, isLobby);
        styleTabButton(tabSuperBase, !isLobby);
        btnViewMode.setVisibility(isLobby ? View.VISIBLE : View.GONE);
        if (listener != null) {
            listener.onTabSelected(isLobby);
        }
    }

    public void setCoolingFanActive(boolean active) {
        this.isCoolingFanActive = active;
        if (btnCoolingFan != null) btnCoolingFan.setActive(active);
    }

    public void setShieldActive(boolean active) {
        this.isShieldActive = active;
        if (btnShieldNotif != null) btnShieldNotif.setActive(active);
    }

    private Button createTabButton(String text, boolean active) {
        Button btn = new Button(getContext());
        btn.setText(text);
        btn.setTextSize(11f);
        btn.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        btn.setPadding(dp(14), dp(4), dp(14), dp(4));
        styleTabButton(btn, active);
        return btn;
    }

    private void styleTabButton(Button btn, boolean active) {
        btn.setTextColor(active ? Color.WHITE : 0xFF90A4AE);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        if (active) {
            bg.setColor(ThemeManager.getAccentColor(getContext()));
        } else {
            bg.setColor(Color.TRANSPARENT);
        }
        btn.setBackground(bg);
    }

    private int dp(float val) {
        return (int) (val * getResources().getDisplayMetrics().density + 0.5f);
    }

    // -------------------------------------------------------------------------
    // Animated Motion Capsule Component
    // -------------------------------------------------------------------------

    public static class MotionCapsuleView extends LinearLayout {
        private final MicroMotionIconView iconView;
        private final TextView tvLabel;
        private boolean isActive;
        private final int activeColor;

        public MotionCapsuleView(Context context, String label, int iconType, boolean active, int activeColor) {
            super(context);
            this.isActive = active;
            this.activeColor = activeColor;

            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(8), dp(4), dp(10), dp(4));

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT
            );
            lp.setMargins(dp(3), 0, dp(3), 0);
            setLayoutParams(lp);

            iconView = new MicroMotionIconView(context, iconType, activeColor);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(14), dp(14));
            iconLp.setMargins(0, 0, dp(6), 0);
            addView(iconView, iconLp);

            tvLabel = new TextView(context);
            tvLabel.setText(label);
            tvLabel.setTextSize(10f);
            tvLabel.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            addView(tvLabel);

            updateStyle();
        }

        public void setActive(boolean active) {
            this.isActive = active;
            iconView.setActive(active);
            updateStyle();
        }

        private void updateStyle() {
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(12));
            if (isActive) {
                bg.setColor(0x33000000 | (activeColor & 0x00FFFFFF));
                bg.setStroke(dp(1.5f), activeColor);
                tvLabel.setTextColor(activeColor);
            } else {
                bg.setColor(0xDD121624);
                bg.setStroke(dp(1), 0xFF2A364F);
                tvLabel.setTextColor(0xFF90A4AE);
            }
            setBackground(bg);
        }

        private int dp(float val) {
            return (int) (val * getResources().getDisplayMetrics().density + 0.5f);
        }
    }

    // -------------------------------------------------------------------------
    // Micro Motion Vector Icon View (Turbine, EQ Bars, Shield, Crosshair)
    // -------------------------------------------------------------------------

    public static class MicroMotionIconView extends View {
        public static final int TYPE_FAN = 0;
        public static final int TYPE_COLOR = 1;
        public static final int TYPE_SHIELD = 2;
        public static final int TYPE_PHONE = 3;
        public static final int TYPE_DPI = 4;
        public static final int TYPE_EQUALIZER = 5;
        public static final int TYPE_THEME = 6;

        private final int iconType;
        private final int activeColor;
        private boolean isActive;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private float animPhase = 0f;
        private ValueAnimator animator;

        public MicroMotionIconView(Context context, int iconType, int activeColor) {
            super(context);
            this.iconType = iconType;
            this.activeColor = activeColor;
            init();
        }

        private void init() {
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);

            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(iconType == TYPE_FAN ? 1200 : 1600);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(anim -> {
                animPhase = (float) anim.getAnimatedValue();
                long now = SystemClock.uptimeMillis();
                boolean isIdle = (now - lastInteractionTime > 10000);
                if (isIdle) {
                    if ((System.nanoTime() / 16_000_000) % 2 == 0) {
                        invalidate();
                    }
                } else {
                    invalidate();
                }
            });
            animator.start();
        }

        public void setActive(boolean active) {
            this.isActive = active;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float cx = w / 2f;
            float cy = h / 2f;
            int drawColor = isActive ? activeColor : 0xFF90A4AE;

            switch (iconType) {
                case TYPE_FAN:
                    drawSpinningFan(canvas, cx, cy, drawColor);
                    break;
                case TYPE_EQUALIZER:
                    drawEqualizerBars(canvas, w, h, drawColor);
                    break;
                case TYPE_SHIELD:
                    drawShield(canvas, cx, cy, drawColor);
                    break;
                case TYPE_COLOR:
                    drawColorPrism(canvas, cx, cy, drawColor);
                    break;
                case TYPE_PHONE:
                    drawPhoneSlash(canvas, cx, cy, drawColor);
                    break;
                case TYPE_DPI:
                    drawCrosshair(canvas, cx, cy, drawColor);
                    break;
                case TYPE_THEME:
                default:
                    drawThemeSwatches(canvas, cx, cy, drawColor);
                    break;
            }
        }

        private void drawSpinningFan(Canvas canvas, float cx, float cy, int color) {
            float rot = isActive ? animPhase * 360f : 0f;
            canvas.save();
            canvas.rotate(rot, cx, cy);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            canvas.drawCircle(cx, cy, 2.5f, paint);

            for (int i = 0; i < 4; i++) {
                canvas.save();
                canvas.rotate(i * 90f, cx, cy);
                path.reset();
                path.moveTo(cx, cy - 2f);
                path.quadTo(cx + 4f, cy - 5f, cx + 1f, cy - 7f);
                path.lineTo(cx, cy);
                path.close();
                canvas.drawPath(path, paint);
                canvas.restore();
            }
            canvas.restore();
        }

        private void drawEqualizerBars(Canvas canvas, int w, int h, int color) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);

            float b1 = isActive ? 0.3f + 0.6f * (float) Math.abs(Math.sin((animPhase + 0.1f) * Math.PI)) : 0.4f;
            float b2 = isActive ? 0.2f + 0.8f * (float) Math.abs(Math.sin((animPhase + 0.5f) * Math.PI)) : 0.7f;
            float b3 = isActive ? 0.3f + 0.5f * (float) Math.abs(Math.sin((animPhase + 0.9f) * Math.PI)) : 0.5f;

            float barW = 2.5f;
            float gap = 2.0f;
            float startX = (w - (3 * barW + 2 * gap)) / 2f;

            canvas.drawRoundRect(new RectF(startX, h * (1f - b1), startX + barW, h - 1), 1f, 1f, paint);
            canvas.drawRoundRect(new RectF(startX + barW + gap, h * (1f - b2), startX + 2 * barW + gap, h - 1), 1f, 1f, paint);
            canvas.drawRoundRect(new RectF(startX + 2 * (barW + gap), h * (1f - b3), startX + 3 * barW + 2 * gap, h - 1), 1f, 1f, paint);
        }

        private void drawShield(Canvas canvas, float cx, float cy, int color) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f);
            paint.setColor(color);

            path.reset();
            path.moveTo(cx - 5f, cy - 6f);
            path.lineTo(cx + 5f, cy - 6f);
            path.lineTo(cx + 5f, cy - 1f);
            path.quadTo(cx + 4f, cy + 5f, cx, cy + 7f);
            path.quadTo(cx - 4f, cy + 5f, cx - 5f, cy - 1f);
            path.close();
            canvas.drawPath(path, paint);

            if (isActive) {
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, 1.5f, paint);
            }
        }

        private void drawColorPrism(Canvas canvas, float cx, float cy, int color) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f);
            paint.setColor(color);
            canvas.drawCircle(cx, cy, 5.5f, paint);

            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx - 1.5f, cy - 1.5f, 1.5f, paint);
            canvas.drawCircle(cx + 1.5f, cy + 1.5f, 1.5f, paint);
        }

        private void drawPhoneSlash(Canvas canvas, float cx, float cy, int color) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.4f);
            paint.setColor(color);

            canvas.drawRoundRect(new RectF(cx - 4f, cy - 6f, cx + 4f, cy + 6f), 1.5f, 1.5f, paint);
            if (isActive) {
                canvas.drawLine(cx - 5f, cy + 5f, cx + 5f, cy - 5f, paint);
            }
        }

        private void drawCrosshair(Canvas canvas, float cx, float cy, int color) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.2f);
            paint.setColor(color);

            canvas.drawCircle(cx, cy, 4.5f, paint);
            canvas.drawLine(cx - 6f, cy, cx - 2f, cy, paint);
            canvas.drawLine(cx + 2f, cy, cx + 6f, cy, paint);
            canvas.drawLine(cx, cy - 6f, cx, cy - 2f, paint);
            canvas.drawLine(cx, cy + 2f, cx, cy + 6f, paint);
        }

        private void drawThemeSwatches(Canvas canvas, float cx, float cy, int color) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            canvas.drawCircle(cx - 3.5f, cy, 2f, paint);
            canvas.drawCircle(cx, cy - 3f, 2f, paint);
            canvas.drawCircle(cx + 3.5f, cy, 2f, paint);
        }
    }
}
