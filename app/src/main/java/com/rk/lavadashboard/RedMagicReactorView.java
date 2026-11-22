package com.rk.lavadashboard;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import com.rk.lavadashboard.haptics.HapticEngine;
import com.rk.lavadashboard.ui.ThemeManager;

/**
 * Mode B: RedMagic Central Reactor Dial HUD View (Image 2).
 *
 * Implements:
 *  - Left column: Vertical game selector list with square rounded icons and red neon selection outline.
 *  - Center: Giant cybernetic turbine reactor dial with concentric metallic rings, horizontal tech rails,
 *    and glowing RedMagic mecha emblem on perforated red mesh.
 *  - Right side: Large clean game title, skewed glowing "» Start Game «" launch button, and options arrow.
 */
public class RedMagicReactorView extends FrameLayout {

    public interface OnReactorActionListener {
        void onGameLaunch(RedMagicGameModel game);
        void onGameConfigure(RedMagicGameModel game);
    }

    private final List<RedMagicGameModel> games = new ArrayList<>();
    private int selectedIndex = 0;
    private OnReactorActionListener listener;

    private LinearLayout leftGameList;
    private TextView tvRightGameTitle;
    private Button btnLaunch;
    private Button btnConfigArrow;
    private RedMagicReactorDialCore dialCoreView;

    public RedMagicReactorView(Context context) {
        super(context);
        init(context);
    }

    public RedMagicReactorView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        LinearLayout mainRow = new LinearLayout(context);
        mainRow.setOrientation(LinearLayout.HORIZONTAL);
        mainRow.setGravity(Gravity.CENTER_VERTICAL);
        mainRow.setPadding(dp(8), dp(6), dp(8), dp(6));

        // ---------------------------------------------------------------------
        // 1. Left Vertical Game List Column (Image 2)
        // ---------------------------------------------------------------------
        ScrollView leftScroll = new ScrollView(context);
        leftScroll.setVerticalScrollBarEnabled(false);
        leftScroll.setOverScrollMode(OVER_SCROLL_NEVER);

        leftGameList = new LinearLayout(context);
        leftGameList.setOrientation(LinearLayout.VERTICAL);
        leftScroll.addView(leftGameList, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(dp(155), LayoutParams.MATCH_PARENT);
        mainRow.addView(leftScroll, leftLp);

        // ---------------------------------------------------------------------
        // 2. Center Cybernetic Reactor Dial with Lava Gaming Crest (Image 2)
        // ---------------------------------------------------------------------
        dialCoreView = new RedMagicReactorDialCore(context);
        LinearLayout.LayoutParams centerLp = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1.0f);
        centerLp.gravity = Gravity.CENTER;
        mainRow.addView(dialCoreView, centerLp);

        // ---------------------------------------------------------------------
        // 3. Right Details & Launch Button Panel (Image 2)
        // ---------------------------------------------------------------------
        LinearLayout rightPanel = new LinearLayout(context);
        rightPanel.setOrientation(LinearLayout.VERTICAL);
        rightPanel.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        rightPanel.setPadding(dp(8), dp(4), dp(12), dp(4));

        tvRightGameTitle = new TextView(context);
        tvRightGameTitle.setText("Game Title");
        tvRightGameTitle.setTextColor(Color.WHITE);
        tvRightGameTitle.setTextSize(16f);
        tvRightGameTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvRightGameTitle.setMaxLines(2);
        tvRightGameTitle.setPadding(0, 0, 0, dp(10));
        rightPanel.addView(tvRightGameTitle);

        // » START GAME « Button
        btnLaunch = new Button(context);
        btnLaunch.setText("» START GAME «");
        btnLaunch.setTextColor(Color.WHITE);
        btnLaunch.setTextSize(11.5f);
        btnLaunch.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        btnLaunch.setLetterSpacing(0.04f);

        int accent = ThemeManager.getAccentColor(context);
        int secondary = ThemeManager.getAccentSecondary(context);

        GradientDrawable launchBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{accent, secondary}
        );
        launchBg.setCornerRadius(dp(10));
        launchBg.setStroke(dp(1.5f), accent);
        btnLaunch.setBackground(launchBg);

        btnLaunch.setOnClickListener(v -> {
            HapticEngine.getInstance(getContext()).heavyClick();
            RedMagicGameModel sel = getSelectedGame();
            if (sel != null && listener != null) {
                listener.onGameLaunch(sel);
            }
        });

        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(dp(168), dp(42));
        rightPanel.addView(btnLaunch, btnLp);

        // Quick Game Settings Button placed directly beneath Start Game
        LinearLayout btnQuickSettings = new LinearLayout(context);
        btnQuickSettings.setOrientation(LinearLayout.HORIZONTAL);
        btnQuickSettings.setGravity(Gravity.CENTER_VERTICAL | Gravity.CENTER_HORIZONTAL);
        btnQuickSettings.setPadding(dp(10), dp(6), dp(10), dp(6));

        GradientDrawable qsBg = new GradientDrawable();
        qsBg.setColor(ThemeManager.getCardBackgroundColor(context));
        qsBg.setCornerRadius(dp(10));
        qsBg.setStroke(dp(1.2f), (accent & 0x00FFFFFF) | 0x99000000);
        btnQuickSettings.setBackground(qsBg);

        // Small Setting Gear Logo
        ReactorSettingGearIcon gearIcon = new ReactorSettingGearIcon(context);
        LinearLayout.LayoutParams gearLp = new LinearLayout.LayoutParams(dp(15), dp(15));
        gearLp.setMargins(0, 0, dp(8), 0);
        btnQuickSettings.addView(gearIcon, gearLp);

        TextView qsTv = new TextView(context);
        qsTv.setText("QUICK SETTINGS");
        qsTv.setTextColor(0xFFFFCDD2);
        qsTv.setTextSize(10f);
        qsTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        btnQuickSettings.addView(qsTv);

        btnQuickSettings.setOnClickListener(v -> {
            HapticEngine.getInstance(getContext()).click();
            RedMagicGameModel sel = getSelectedGame();
            if (sel != null && listener != null) {
                listener.onGameConfigure(sel);
            }
        });

        LinearLayout.LayoutParams qsLp = new LinearLayout.LayoutParams(dp(168), dp(36));
        qsLp.setMargins(0, dp(8), 0, 0);
        rightPanel.addView(btnQuickSettings, qsLp);

        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(dp(195), LayoutParams.WRAP_CONTENT);
        mainRow.addView(rightPanel, rightLp);

        addView(mainRow, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public void setOnReactorActionListener(OnReactorActionListener listener) {
        this.listener = listener;
    }

    public void setGames(List<RedMagicGameModel> newGames) {
        this.games.clear();
        if (newGames != null) {
            this.games.addAll(newGames);
        }
        selectedIndex = Math.max(0, Math.min(games.size() - 1, selectedIndex));
        rebuildLeftGameList();
        updateDisplay();
    }

    public RedMagicGameModel getSelectedGame() {
        if (games.isEmpty()) return null;
        int idx = Math.max(0, Math.min(games.size() - 1, selectedIndex));
        return games.get(idx);
    }

    private void rebuildLeftGameList() {
        if (leftGameList == null) return;
        leftGameList.removeAllViews();

        for (int i = 0; i < games.size(); i++) {
            final int index = i;
            RedMagicGameModel game = games.get(i);
            boolean isSelected = (index == selectedIndex);

            LinearLayout item = new LinearLayout(getContext());
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(dp(8), dp(6), dp(8), dp(6));

            int accent = ThemeManager.getAccentColor(getContext());
            int secondary = ThemeManager.getAccentSecondary(getContext());
            int cardBg = ThemeManager.getCardBackgroundColor(getContext());

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(10));
            if (isSelected) {
                bg.setColor((accent & 0x00FFFFFF) | 0x33000000);
                bg.setStroke(dp(1.6f), accent);
            } else {
                bg.setColor(cardBg);
                bg.setStroke(dp(1), 0x33263238);
            }
            item.setBackground(bg);

            ImageView icon = new ImageView(getContext());
            if (game.icon != null) {
                icon.setImageDrawable(game.icon);
            } else {
                icon.setImageResource(R.mipmap.ic_launcher);
            }
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            item.addView(icon, new LinearLayout.LayoutParams(dp(32), dp(32)));

            LinearLayout textCol = new LinearLayout(getContext());
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setPadding(dp(8), 0, 0, 0);

            TextView title = new TextView(getContext());
            title.setText(game.title);
            title.setTextColor(Color.WHITE);
            title.setTextSize(10.5f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setSingleLine(true);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            textCol.addView(title);

            TextView sub = new TextView(getContext());
            sub.setText(isSelected ? "+120Hz // Turbo" : "Game Profile");
            sub.setTextColor(isSelected ? 0xFFFF5252 : 0xFF78909C);
            sub.setTextSize(8.5f);
            sub.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            textCol.addView(sub);

            item.addView(textCol, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.0f));

            item.setOnClickListener(v -> {
                HapticEngine.getInstance(getContext()).tick();
                selectedIndex = index;
                rebuildLeftGameList();
                updateDisplay();
            });

            // Height calibrated so exactly 3 cards fit with smooth vertical scrolling
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, dp(54)
            );
            lp.setMargins(0, dp(2), 0, dp(4));
            leftGameList.addView(item, lp);
        }
    }

    private void updateDisplay() {
        RedMagicGameModel sel = getSelectedGame();
        if (sel != null) {
            if (tvRightGameTitle != null) tvRightGameTitle.setText(sel.title);
        } else {
            if (tvRightGameTitle != null) tvRightGameTitle.setText("Game Lobby");
        }
    }

    private int dp(float val) {
        return (int) (val * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (dialCoreView != null) dialCoreView.startAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (dialCoreView != null) dialCoreView.stopAnimation();
    }

    // -------------------------------------------------------------------------
    // Center Cybernetic Glowing Reactor Dial with Mecha Emblem (Image 2)
    // -------------------------------------------------------------------------

    private static class RedMagicReactorDialCore extends View {
        private final Paint metallicRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint crimsonGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint meshPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint emblemPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint techRailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private float rotationAngle = 0f;
        private ValueAnimator pulseAnim;

        public RedMagicReactorDialCore(Context context) {
            super(context);
            init();
        }

        private void init() {
            metallicRingPaint.setStyle(Paint.Style.STROKE);
            metallicRingPaint.setStrokeWidth(6f);
            metallicRingPaint.setColor(0xFF263238);

            crimsonGlowPaint.setStyle(Paint.Style.STROKE);
            crimsonGlowPaint.setStrokeWidth(4f);
            crimsonGlowPaint.setColor(0xFFFF1744);

            meshPaint.setStyle(Paint.Style.FILL);
            meshPaint.setColor(0xFF1A0A0E); // Deep Crimson Carbon

            emblemPaint.setStyle(Paint.Style.FILL);
            emblemPaint.setColor(0xFFFF1744);

            techRailPaint.setStyle(Paint.Style.STROKE);
            techRailPaint.setStrokeWidth(2.5f);
            techRailPaint.setColor(0x88FF1744);
        }

        public void startAnimation() {
            if (pulseAnim == null) {
                pulseAnim = ValueAnimator.ofFloat(0f, 360f);
                pulseAnim.setDuration(16000);
                pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
                pulseAnim.setInterpolator(new LinearInterpolator());
                pulseAnim.addUpdateListener(animation -> {
                    rotationAngle = (float) animation.getAnimatedValue();
                    invalidate();
                });
            }
            if (!pulseAnim.isRunning()) {
                pulseAnim.start();
            }
        }

        public void stopAnimation() {
            if (pulseAnim != null) pulseAnim.cancel();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int cx = getWidth() / 2;
            int cy = getHeight() / 2;
            float maxR = Math.min(cx, cy) - 10f;
            if (maxR <= 0) return;

            int accent = ThemeManager.getAccentColor(getContext());
            int secondary = ThemeManager.getAccentSecondary(getContext());

            techRailPaint.setColor((accent & 0x00FFFFFF) | 0x44000000);
            // 1. Horizontal Tech Rail Conduits extending left & right (Image 2)
            canvas.drawLine(0, cy, cx - maxR * 0.9f, cy, techRailPaint);
            canvas.drawLine(cx + maxR * 0.9f, cy, getWidth(), cy, techRailPaint);

            // 2. Outer Brushed Metallic Ring with segmented cutouts
            RectF outerRect = new RectF(cx - maxR, cy - maxR, cx + maxR, cy + maxR);
            metallicRingPaint.setStrokeWidth(8f);
            metallicRingPaint.setColor(0xFF1E2633);
            canvas.drawArc(outerRect, 0, 360, false, metallicRingPaint);

            // Rotating tech notches on outer ring
            canvas.save();
            canvas.rotate(rotationAngle, cx, cy);
            Paint notchPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            notchPaint.setColor(accent);
            notchPaint.setStrokeWidth(3f);
            for (int deg = 0; deg < 360; deg += 30) {
                float rad = (float) Math.toRadians(deg);
                float x1 = cx + (float) Math.cos(rad) * (maxR - 6f);
                float y1 = cy + (float) Math.sin(rad) * (maxR - 6f);
                float x2 = cx + (float) Math.cos(rad) * maxR;
                float y2 = cy + (float) Math.sin(rad) * maxR;
                canvas.drawLine(x1, y1, x2, y2, notchPaint);
            }
            canvas.restore();

            // 3. Middle Concentric Crimson Glow Ring
            RectF midRect = new RectF(cx - maxR * 0.82f, cy - maxR * 0.82f, cx + maxR * 0.82f, cy + maxR * 0.82f);
            crimsonGlowPaint.setStrokeWidth(5f);
            crimsonGlowPaint.setColor(accent);
            canvas.drawArc(midRect, 0, 360, false, crimsonGlowPaint);

            // 4. Inner Red Perforated Mesh Core
            float coreRadius = maxR * 0.58f;
            meshPaint.setShader(new LinearGradient(
                    cx - coreRadius, cy - coreRadius, cx + coreRadius, cy + coreRadius,
                    new int[]{0xFF240A0F, 0xFF0D0406},
                    null, Shader.TileMode.CLAMP
            ));
            canvas.drawCircle(cx, cy, coreRadius, meshPaint);

            // Honeycomb / Mesh dot grid
            Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            dotPaint.setColor((accent & 0x00FFFFFF) | 0x33000000);
            int step = 8;
            for (float x = cx - coreRadius + 6; x < cx + coreRadius - 6; x += step) {
                for (float y = cy - coreRadius + 6; y < cy + coreRadius - 6; y += step) {
                    if (Math.hypot(x - cx, y - cy) < coreRadius - 8) {
                        canvas.drawCircle(x, y, 1.2f, dotPaint);
                    }
                }
            }

            // 5. Lava Glowing Mecha Flame Crest Emblem
            drawLavaGamingCrest(canvas, cx, cy, coreRadius * 0.54f);
        }

        /**
         * Draws the cybernetic Lava Game Turbo Flame Crest:
         * Layered geometric fire blades and mecha wings in neon molten orange and crimson.
         */
        private void drawLavaGamingCrest(Canvas canvas, float cx, float cy, float size) {
            float halfW = size * 0.48f;
            float halfH = size * 0.70f;

            // 1. Center Tall Cyber Flame Blade
            Path centerFlame = new Path();
            centerFlame.moveTo(cx, cy - halfH * 1.15f);
            centerFlame.lineTo(cx + halfW * 0.28f, cy - halfH * 0.2f);
            centerFlame.lineTo(cx + halfW * 0.20f, cy + halfH * 0.85f);
            centerFlame.lineTo(cx, cy + halfH);
            centerFlame.lineTo(cx - halfW * 0.20f, cy + halfH * 0.85f);
            centerFlame.lineTo(cx - halfW * 0.28f, cy - halfH * 0.2f);
            centerFlame.close();

            // 2. Left Cyber Mecha Flame Claw
            Path leftClaw = new Path();
            leftClaw.moveTo(cx - halfW * 0.38f, cy - halfH * 0.65f);
            leftClaw.lineTo(cx - halfW * 1.05f, cy - halfH * 0.05f);
            leftClaw.lineTo(cx - halfW * 0.88f, cy + halfH * 0.65f);
            leftClaw.lineTo(cx - halfW * 0.48f, cy + halfH * 0.30f);
            leftClaw.close();

            // 3. Right Cyber Mecha Flame Claw
            Path rightClaw = new Path();
            rightClaw.moveTo(cx + halfW * 0.38f, cy - halfH * 0.65f);
            rightClaw.lineTo(cx + halfW * 1.05f, cy - halfH * 0.05f);
            rightClaw.lineTo(cx + halfW * 0.88f, cy + halfH * 0.65f);
            rightClaw.lineTo(cx + halfW * 0.48f, cy + halfH * 0.30f);
            rightClaw.close();

            // Draw outer wings in glowing Lava Crimson
            emblemPaint.setColor(0xFFFF1744);
            canvas.drawPath(leftClaw, emblemPaint);
            canvas.drawPath(rightClaw, emblemPaint);

            // Draw center flame blade in Neon Flame Orange
            emblemPaint.setColor(0xFFFF3D00);
            canvas.drawPath(centerFlame, emblemPaint);

            // 4. Inner molten core diamond
            Path innerCore = new Path();
            innerCore.moveTo(cx, cy - halfH * 0.45f);
            innerCore.lineTo(cx + halfW * 0.14f, cy);
            innerCore.lineTo(cx, cy + halfH * 0.45f);
            innerCore.lineTo(cx - halfW * 0.14f, cy);
            innerCore.close();

            Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            corePaint.setStyle(Paint.Style.FILL);
            corePaint.setColor(0xFFFFD600); // Molten gold core
            canvas.drawPath(innerCore, corePaint);
        }
    }

    /**
     * Vector cybernetic gear icon matching the reactor theme palette.
     */
    public static class ReactorSettingGearIcon extends View {
        private final Paint gearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public ReactorSettingGearIcon(Context context) {
            super(context);
            gearPaint.setColor(0xFFFF1744);
            gearPaint.setStyle(Paint.Style.STROKE);
            gearPaint.setStrokeWidth(2.2f);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            gearPaint.setColor(ThemeManager.getAccentColor(getContext()));
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float outerR = Math.min(cx, cy) - 2f;
            float innerR = outerR * 0.60f;
            float centerHoleR = outerR * 0.28f;

            canvas.drawCircle(cx, cy, innerR, gearPaint);
            canvas.drawCircle(cx, cy, centerHoleR, gearPaint);

            for (int i = 0; i < 6; i++) {
                float angle = (float) (i * Math.PI / 3.0);
                float x1 = cx + (float) Math.cos(angle) * (innerR - 1f);
                float y1 = cy + (float) Math.sin(angle) * (innerR - 1f);
                float x2 = cx + (float) Math.cos(angle) * outerR;
                float y2 = cy + (float) Math.sin(angle) * outerR;
                canvas.drawLine(x1, y1, x2, y2, gearPaint);
            }
        }
    }
}
