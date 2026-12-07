package com.rk.lavadashboard;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.OverScroller;
import android.widget.TextView;

import com.rk.lavadashboard.haptics.HapticEngine;
import com.rk.lavadashboard.ui.AppConfigStore;
import com.rk.lavadashboard.ui.ThemeManager;

import java.util.ArrayList;
import java.util.List;

/**
 * RedMagic-inspired 3D Perspective Tile Carousel:
 * - True 3D cover-flow tiles (cameraDistance + rotationY + Z elevation + depth scale).
 * - VelocityTracker + OverScroller 120Hz fling physics with automatic snap-to-center.
 * - Crisp HapticEngine tick detents as each tile crosses center.
 * - Theme-reactive & live RGB cycling perspective grid backdrop and active tile border.
 */
public class RedMagicCarouselView extends FrameLayout {

    public interface OnCarouselActionListener {
        void onGameLaunch(RedMagicGameModel game);
        void onGameConfigure(RedMagicGameModel game);
        void onAddGameRequested();
    }

    private final List<RedMagicGameModel> games = new ArrayList<>();
    private final List<View> cardViews = new ArrayList<>();
    private OnCarouselActionListener listener;

    private int currentIndex = 0; // Index in cardViews (0 = "+ Add Games", 1..N = games)
    private int lastHapticIndex = -1;
    private float scrollPosition = 1f; // Fractional index (1f = first game if present)

    private int tileWidth;
    private int tileHeight;
    private int tileSpacing;
    private int touchSlop;
    private int minFlingVel;
    private int maxFlingVel;

    private OverScroller scroller;
    private VelocityTracker velocityTracker;
    private ValueAnimator snapAnimator;
    private ValueAnimator rgbAnimator;
    private float currentRgbHue = 0f;

    private float downX;
    private float lastTouchX;
    private boolean isDragging = false;

    private final Paint bgGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Runnable flingRunnable = new Runnable() {
        @Override
        public void run() {
            if (scroller != null && scroller.computeScrollOffset()) {
                float maxPos = Math.max(0f, cardViews.size() - 1f);
                scrollPosition = clamp(scroller.getCurrX() / (float) Math.max(1, tileSpacing), 0f, maxPos);
                updateTileTransforms();
                postOnAnimation(this);
            } else {
                snapToNearest();
            }
        }
    };

    public RedMagicCarouselView(Context context) {
        super(context);
        init(context);
    }

    public RedMagicCarouselView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        setWillNotDraw(false);
        setClipChildren(false);
        setClipToPadding(false);

        ViewConfiguration vc = ViewConfiguration.get(context);
        touchSlop = vc.getScaledTouchSlop();
        minFlingVel = vc.getScaledMinimumFlingVelocity();
        maxFlingVel = vc.getScaledMaximumFlingVelocity();
        scroller = new OverScroller(context, new DecelerateInterpolator(1.6f));

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(dp(1));

        tileWidth = dp(176);
        tileHeight = dp(188);
        tileSpacing = dp(164);
    }

    public void setOnCarouselActionListener(OnCarouselActionListener listener) {
        this.listener = listener;
    }

    public void setGames(List<RedMagicGameModel> newGames) {
        games.clear();
        if (newGames != null) {
            games.addAll(newGames);
        }
        rebuildCards();
    }

    public RedMagicGameModel getSelectedGame() {
        int gameIdx = currentIndex - 1;
        if (gameIdx >= 0 && gameIdx < games.size()) {
            return games.get(gameIdx);
        }
        return games.isEmpty() ? null : games.get(0);
    }

    public void pauseAnimations() {
        if (rgbAnimator != null) {
            rgbAnimator.cancel();
            rgbAnimator = null;
        }
    }

    public void resumeAnimations() {
        if (ThemeManager.isRgbTheme(getContext()) && rgbAnimator == null) {
            rgbAnimator = ThemeManager.createRgbHueAnimator(getContext(), a -> {
                currentRgbHue = (float) a.getAnimatedValue();
                refreshActiveCardBorder();
                invalidate();
            });
            rgbAnimator.start();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h > 0 && w > 0) {
            tileHeight = Math.max(dp(118), Math.min(dp(224), (int) (h * 0.86f)));
            tileWidth = Math.max(dp(132), Math.min(dp(224), (int) (tileHeight * 1.02f)));
            tileSpacing = (int) (tileWidth * 0.92f);
            rebuildCards();
        }
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (!cardViews.isEmpty()) {
            for (View v : cardViews) {
                if (v.getWidth() == 0 && tileWidth > 0 && tileHeight > 0) {
                    v.measure(
                        MeasureSpec.makeMeasureSpec(tileWidth, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(tileHeight, MeasureSpec.EXACTLY)
                    );
                    int cl = (getWidth() - tileWidth) / 2;
                    int ct = (getHeight() - tileHeight) / 2;
                    v.layout(cl, ct, cl + tileWidth, ct + tileHeight);
                }
            }
            updateTileTransforms();
        }
    }

    @Override
    public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        if (visibility == View.VISIBLE) {
            if (cardViews.isEmpty() && getWidth() > 0 && getHeight() > 0) {
                rebuildCards();
            }
            requestLayout();
            post(this::updateTileTransforms);
        }
    }

    private void rebuildCards() {
        removeAllViews();
        cardViews.clear();

        Context ctx = getContext();

        // Index 0: Cleanly Centered "+ Add Games" 3D Tile
        View addTile = buildAddGamesTile(ctx);
        addTile.setOnClickListener(v -> {
            if (Math.round(scrollPosition) != 0) {
                smoothScrollToIndex(0);
            } else {
                if (AppConfigStore.isHapticsEnabled(ctx)) HapticEngine.getInstance(ctx).click();
                if (listener != null) listener.onAddGameRequested();
            }
        });
        addTileToContainer(addTile);

        // Index 1..N: Game 3D Tiles
        for (int i = 0; i < games.size(); i++) {
            final int cardIdx = i + 1;
            final RedMagicGameModel game = games.get(i);
            View gameTile = buildGameTile(ctx, game, cardIdx);
            addTileToContainer(gameTile);
        }

        int initialIdx = games.isEmpty() ? 0 : 1;
        currentIndex = Math.min(currentIndex == 0 ? initialIdx : currentIndex, cardViews.size() - 1);
        scrollPosition = currentIndex;
        lastHapticIndex = currentIndex;
        post(this::updateTileTransforms);
    }

    private void addTileToContainer(View tile) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(tileWidth, tileHeight, Gravity.CENTER);
        tile.setCameraDistance(10000f * getResources().getDisplayMetrics().density);
        addView(tile, lp);
        cardViews.add(tile);
    }

    private View buildAddGamesTile(Context ctx) {
        int cardBg = ThemeManager.getCardBackgroundColor(ctx);
        int border = ThemeManager.getCardBorderColor(ctx);
        int accent = ThemeManager.getAccentColor(ctx);
        int textPrimary = ThemeManager.getTextPrimary(ctx);
        int textSecondary = ThemeManager.getTextSecondary(ctx);

        LinearLayout tile = new LinearLayout(ctx);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(14), dp(14), dp(14), dp(14));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cardBg);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1.4f), border);
        tile.setBackground(bg);

        TextView plusCircle = new TextView(ctx);
        plusCircle.setText("+");
        plusCircle.setTextSize(28);
        plusCircle.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        plusCircle.setTextColor(accent);
        plusCircle.setGravity(Gravity.CENTER);
        GradientDrawable circleBg = new GradientDrawable();
        circleBg.setShape(GradientDrawable.OVAL);
        circleBg.setColor(ThemeManager.getSurfaceColor(ctx));
        circleBg.setStroke(dp(1.5f), accent);
        plusCircle.setBackground(circleBg);
        tile.addView(plusCircle, new LinearLayout.LayoutParams(dp(54), dp(54)));

        TextView label = new TextView(ctx);
        label.setText("Add Games");
        label.setTextSize(13.5f);
        label.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        label.setTextColor(textPrimary);
        label.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = dp(12);
        tile.addView(label, labelLp);

        TextView sub = new TextView(ctx);
        sub.setText("Import installed titles");
        sub.setTextSize(10f);
        sub.setTypeface(ThemeManager.getTypeface(ctx, Typeface.NORMAL));
        sub.setTextColor(textSecondary);
        sub.setGravity(Gravity.CENTER);
        tile.addView(sub);

        return tile;
    }

    private View buildGameTile(Context ctx, RedMagicGameModel game, int cardIdx) {
        int cardBg = ThemeManager.getCardBackgroundColor(ctx);
        int surface = ThemeManager.getSurfaceColor(ctx);
        int border = ThemeManager.getCardBorderColor(ctx);
        int accent = ThemeManager.getAccentColor(ctx);
        int textPrimary = ThemeManager.getTextPrimary(ctx);
        int textSecondary = ThemeManager.getTextSecondary(ctx);

        int pad = Math.max(dp(6), Math.min(dp(12), (int) (tileHeight * 0.06f)));
        int iconSize = Math.max(dp(34), Math.min(dp(56), (int) (tileHeight * 0.28f)));
        int btnH = Math.max(dp(26), Math.min(dp(36), (int) (tileHeight * 0.19f)));

        LinearLayout tile = new LinearLayout(ctx);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(pad, pad, pad, pad);

        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{cardBg, surface}
        );
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1.5f), border);
        tile.setBackground(bg);

        // Rounded App Icon
        ImageView icon = new ImageView(ctx);
        if (game.icon != null) {
            icon.setImageDrawable(game.icon);
        } else {
            icon.setImageResource(R.mipmap.ic_launcher);
        }
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        icon.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(16));
            }
        });
        icon.setClipToOutline(true);
        icon.setElevation(dp(4));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.bottomMargin = Math.max(dp(4), (int) (tileHeight * 0.04f));
        tile.addView(icon, iconLp);

        // Game Title
        TextView title = new TextView(ctx);
        title.setText(game.title);
        title.setTextSize(13.5f);
        title.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        title.setTextColor(textPrimary);
        title.setGravity(Gravity.CENTER);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        tile.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Genre Subtitle
        TextView genre = new TextView(ctx);
        genre.setText(game.genre);
        genre.setTextSize(9.5f);
        genre.setLetterSpacing(0.08f);
        genre.setTypeface(ThemeManager.getTypeface(ctx, Typeface.NORMAL));
        genre.setTextColor(textSecondary);
        genre.setGravity(Gravity.CENTER);
        genre.setSingleLine(true);
        LinearLayout.LayoutParams genreLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        genreLp.bottomMargin = dp(4);
        tile.addView(genre, genreLp);

        // Flex spacer to push action row cleanly to bottom
        View flexSpacer = new View(ctx);
        tile.addView(flexSpacer, new LinearLayout.LayoutParams(1, 0, 1f));

        // Action Row (PLAY + Gear)
        LinearLayout actionRow = new LinearLayout(ctx);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER);

        TextView btnPlay = new TextView(ctx);
        btnPlay.setText("▶ PLAY");
        btnPlay.setIncludeFontPadding(false);
        btnPlay.setTextSize(11.5f);
        btnPlay.setSingleLine(true);
        btnPlay.setEllipsize(TextUtils.TruncateAt.END);
        btnPlay.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        btnPlay.setTextColor(ThemeManager.getOnAccentTextColor(ctx));
        btnPlay.setGravity(Gravity.CENTER);
        GradientDrawable playBg = new GradientDrawable();
        playBg.setColor(accent);
        playBg.setCornerRadius(dp(9));
        btnPlay.setBackground(playBg);
        com.rk.lavadashboard.ui.UiMotionHelper.attachPressSpring(btnPlay);
        btnPlay.setOnClickListener(v -> {
            if (Math.round(scrollPosition) != cardIdx) {
                smoothScrollToIndex(cardIdx);
                return;
            }
            com.rk.lavadashboard.ui.UiMotionHelper.hapticConfirm(v);
            if (AppConfigStore.isHapticsEnabled(ctx)) HapticEngine.getInstance(ctx).heavyClick();
            if (listener != null) listener.onGameLaunch(game);
        });
        LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(0, btnH, 1f);
        playLp.rightMargin = dp(6);
        actionRow.addView(btnPlay, playLp);

        TextView btnCfg = new TextView(ctx);
        btnCfg.setText("⚙");
        btnCfg.setIncludeFontPadding(false);
        btnCfg.setTextSize(14.5f);
        btnCfg.setTextColor(textPrimary);
        btnCfg.setGravity(Gravity.CENTER);
        GradientDrawable cfgBg = new GradientDrawable();
        cfgBg.setColor(surface);
        cfgBg.setCornerRadius(dp(9));
        cfgBg.setStroke(dp(1), border);
        btnCfg.setBackground(cfgBg);
        com.rk.lavadashboard.ui.UiMotionHelper.attachPressSpring(btnCfg);
        btnCfg.setOnClickListener(v -> {
            if (Math.round(scrollPosition) != cardIdx) {
                smoothScrollToIndex(cardIdx);
                return;
            }
            if (AppConfigStore.isHapticsEnabled(ctx)) HapticEngine.getInstance(ctx).click();
            if (listener != null) listener.onGameConfigure(game);
        });
        int cfgW = Math.max(dp(32), btnH);
        actionRow.addView(btnCfg, new LinearLayout.LayoutParams(cfgW, btnH));

        tile.addView(actionRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        tile.setOnClickListener(v -> {
            if (Math.round(scrollPosition) != cardIdx) {
                smoothScrollToIndex(cardIdx);
            } else {
                if (AppConfigStore.isHapticsEnabled(ctx)) HapticEngine.getInstance(ctx).heavyClick();
                if (listener != null) listener.onGameLaunch(game);
            }
        });

        return tile;
    }

    private void updateTileTransforms() {
        if (cardViews.isEmpty()) return;

        int nearest = Math.round(scrollPosition);
        nearest = Math.max(0, Math.min(cardViews.size() - 1, nearest));

        if (nearest != lastHapticIndex) {
            lastHapticIndex = nearest;
            currentIndex = nearest;
            com.rk.lavadashboard.ui.UiMotionHelper.hapticTick(this);
            if (AppConfigStore.isHapticsEnabled(getContext())) {
                HapticEngine.getInstance(getContext()).tick();
            }
        }

        Context ctx = getContext();
        int activeAccent = ThemeManager.getDynamicThemeAccent(ctx, currentRgbHue);
        int border = ThemeManager.getCardBorderColor(ctx);
        int cardBg = ThemeManager.getCardBackgroundColor(ctx);
        int surface = ThemeManager.getSurfaceColor(ctx);

        for (int i = 0; i < cardViews.size(); i++) {
            View card = cardViews.get(i);
            float offset = i - scrollPosition; // 0 = center, -1 = left, +1 = right
            float absOff = Math.abs(offset);

            // True 3D Cover-Flow Perspective Transform
            float tx = offset * tileSpacing;
            float scale = Math.max(0.76f, 1.0f - (absOff * 0.14f));
            float rotY = clamp(-offset * 24f, -42f, 42f);
            float alpha = Math.max(0.35f, 1.0f - (absOff * 0.30f));
            float zDepth = dp(Math.max(1f, 14f - (absOff * 6f)));

            card.setTranslationX(tx);
            card.setScaleX(scale);
            card.setScaleY(scale);
            card.setRotationY(rotY);
            card.setAlpha(alpha);
            card.setTranslationZ(zDepth);

            boolean isCenter = (i == nearest && absOff < 0.45f);
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{cardBg, surface}
            );
            bg.setCornerRadius(dp(18));
            bg.setStroke(dp(isCenter ? 2.0f : 1.0f), isCenter ? activeAccent : border);
            card.setBackground(bg);
        }
        invalidate();
    }

    private void refreshActiveCardBorder() {
        if (currentIndex < 0 || currentIndex >= cardViews.size()) return;
        Context ctx = getContext();
        View card = cardViews.get(currentIndex);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{ThemeManager.getCardBackgroundColor(ctx), ThemeManager.getSurfaceColor(ctx)}
        );
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(2.0f), ThemeManager.getDynamicThemeAccent(ctx, currentRgbHue));
        card.setBackground(bg);
    }

    public void smoothScrollToIndex(int targetIndex) {
        if (cardViews.isEmpty()) return;
        int clamped = Math.max(0, Math.min(cardViews.size() - 1, targetIndex));
        cancelActiveMotion();

        snapAnimator = ValueAnimator.ofFloat(scrollPosition, (float) clamped);
        snapAnimator.setDuration(260L);
        snapAnimator.setInterpolator(new DecelerateInterpolator(2.0f));
        snapAnimator.addUpdateListener(a -> {
            scrollPosition = (float) a.getAnimatedValue();
            updateTileTransforms();
        });
        snapAnimator.start();
    }

    private void snapToNearest() {
        int target = Math.round(scrollPosition);
        smoothScrollToIndex(target);
    }

    private void cancelActiveMotion() {
        removeCallbacks(flingRunnable);
        if (scroller != null && !scroller.isFinished()) scroller.abortAnimation();
        if (snapAnimator != null) {
            snapAnimator.cancel();
            snapAnimator = null;
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            cancelActiveMotion();
            downX = ev.getX();
            lastTouchX = downX;
            isDragging = false;
            if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
            velocityTracker.clear();
            velocityTracker.addMovement(ev);
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (Math.abs(ev.getX() - downX) > touchSlop) {
                isDragging = true;
                return true;
            }
        }
        return super.onInterceptTouchEvent(ev);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
        velocityTracker.addMovement(ev);

        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                cancelActiveMotion();
                downX = ev.getX();
                lastTouchX = downX;
                return true;

            case MotionEvent.ACTION_MOVE:
                float dx = ev.getX() - lastTouchX;
                lastTouchX = ev.getX();
                float maxPos = Math.max(0f, cardViews.size() - 1f);
                scrollPosition = clamp(scrollPosition - (dx / Math.max(1f, tileSpacing)), -0.25f, maxPos + 0.25f);
                updateTileTransforms();
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                velocityTracker.computeCurrentVelocity(1000, maxFlingVel);
                float vx = velocityTracker.getXVelocity();
                velocityTracker.recycle();
                velocityTracker = null;
                isDragging = false;

                if (Math.abs(vx) > minFlingVel && !cardViews.isEmpty()) {
                    int startX = (int) (scrollPosition * tileSpacing);
                    int maxX = Math.max(0, (cardViews.size() - 1) * tileSpacing);
                    scroller.fling(startX, 0, (int) -vx, 0, 0, maxX, 0, 0, dp(24), 0);
                    postOnAnimation(flingRunnable);
                } else {
                    snapToNearest();
                }
                return true;
        }
        return super.onTouchEvent(ev);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        Context ctx = getContext();
        int accent = ThemeManager.getDynamicThemeAccent(ctx, currentRgbHue);
        int baseBg = ThemeManager.getBackgroundColor(ctx);
        canvas.drawColor(baseBg);

        // Ambient center glow behind active 3D tile
        float cx = w * 0.5f;
        float cy = h * 0.55f;
        bgGlowPaint.setShader(new RadialGradient(cx, cy, Math.max(w, h) * 0.42f,
                new int[]{Color.argb(50, Color.red(accent), Color.green(accent), Color.blue(accent)), Color.TRANSPARENT},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, bgGlowPaint);

        // Optional cybernetic perspective floor grid
        if (AppConfigStore.getBoolean(ctx, AppConfigStore.KEY_BG_GRID_ENABLED, true)) {
            float horizonY = h * 0.56f;
            gridPaint.setShader(new LinearGradient(0, horizonY, 0, h,
                    Color.argb(65, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    Color.argb(12, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    Shader.TileMode.CLAMP));

            for (int i = 0; i <= 5; i++) {
                float t = (i / 5f);
                float y = horizonY + (t * t) * (h - horizonY);
                canvas.drawLine(0, y, w, y, gridPaint);
            }
            for (int col = -6; col <= 6; col++) {
                float topX = cx + col * (w * 0.08f);
                float botX = cx + col * (w * 0.24f);
                canvas.drawLine(topX, horizonY, botX, h, gridPaint);
            }
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        resumeAnimations();
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelActiveMotion();
        pauseAnimations();
        super.onDetachedFromWindow();
    }

    private static float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
