package com.rk.lavadashboard;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import com.rk.lavadashboard.haptics.HapticEngine;
import com.rk.lavadashboard.ui.AppConfigStore;
import com.rk.lavadashboard.ui.ThemeManager;
import com.rk.lavadashboard.ui.UiMotionHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * RedMagic-inspired Reactor Game Space View:
 * - Left: 2-card (or 3-card compact) 3D-tilted vertical scroll list with snap + haptic detents.
 * - Center: Multi-ring spinning Reactor Core displaying the actively focused game's live icon
 *           with a boost/optimize lock-in shockwave pulse on every scroll snap.
 * - Right: Safe-margined Game Title, Genre/Target badge, START GAME, and QUICK SETTINGS controls.
 */
public class RedMagicReactorView extends FrameLayout {

    public interface OnReactorActionListener {
        void onGameLaunch(RedMagicGameModel game);
        void onGameConfigure(RedMagicGameModel game);
    }

    private final List<RedMagicGameModel> games = new ArrayList<>();
    private final List<View> cardViews = new ArrayList<>();
    private OnReactorActionListener listener;
    private int selectedIndex = 0;

    private ScrollView leftScroll;
    private LinearLayout leftGameList;
    private RedMagicReactorDialCore dialCore;
    private ImageView coreGameIcon;
    private TextView coreStatusBadge;

    private TextView rightGameTitle;
    private TextView rightGameMeta;
    private TextView btnLaunch;
    private LinearLayout btnQuickSettings;

    private int cardStepPx = 0;
    private int lastViewportHeight = 0;
    private boolean isUserTouchingList = false;
    private final Runnable snapCheckRunnable = this::snapToNearestCard;

    public RedMagicReactorView(Context context) {
        super(context);
        init(context);
    }

    public RedMagicReactorView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        setClipChildren(false);
        setClipToPadding(false);
        setBackgroundColor(Color.TRANSPARENT);

        int accent = ThemeManager.getAccentColor(context);
        int secondary = ThemeManager.getAccentSecondary(context);
        int textPrimary = ThemeManager.getTextPrimary(context);
        int textSecondary = ThemeManager.getTextSecondary(context);
        int cardBg = ThemeManager.getCardBackgroundColor(context);
        int borderColor = ThemeManager.getCardBorderColor(context);

        LinearLayout mainRow = new LinearLayout(context);
        mainRow.setOrientation(LinearLayout.HORIZONTAL);
        mainRow.setGravity(Gravity.CENTER_VERTICAL);
        mainRow.setPadding(dp(18), dp(6), dp(22), dp(6));
        mainRow.setClipChildren(false);

        // ---------------------------------------------------------------------
        // 1. LEFT COLUMN (~30%): Smooth 3D-Tilted 2-Card Vertical Game Scroller
        // ---------------------------------------------------------------------
        leftScroll = new ScrollView(context);
        leftScroll.setVerticalScrollBarEnabled(false);
        leftScroll.setOverScrollMode(OVER_SCROLL_ALWAYS);
        leftScroll.setClipChildren(false);
        leftScroll.setClipToPadding(false);

        leftGameList = new LinearLayout(context);
        leftGameList.setOrientation(LinearLayout.VERTICAL);
        leftGameList.setClipChildren(false);
        leftScroll.addView(leftGameList, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        leftScroll.getViewTreeObserver().addOnScrollChangedListener(this::handleScroll3DEffects);
        leftScroll.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                isUserTouchingList = true;
                removeCallbacks(snapCheckRunnable);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                isUserTouchingList = false;
                removeCallbacks(snapCheckRunnable);
                postDelayed(snapCheckRunnable, 110L);
            }
            return false;
        });

        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 0.30f);
        leftLp.rightMargin = dp(8);
        mainRow.addView(leftScroll, leftLp);

        // ---------------------------------------------------------------------
        // 2. CENTER COLUMN (~40%): Spinning Reactor Core + Live Game Icon Lock-In
        // ---------------------------------------------------------------------
        FrameLayout centerContainer = new FrameLayout(context);
        centerContainer.setClipChildren(false);

        dialCore = new RedMagicReactorDialCore(context);
        centerContainer.addView(dialCore, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER));

        // Circular clipped live game icon centered directly inside the Reactor Core
        int coreIconSize = dp(66);
        coreGameIcon = new ImageView(context);
        coreGameIcon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        coreGameIcon.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        coreGameIcon.setClipToOutline(true);
        coreGameIcon.setElevation(dp(6));
        centerContainer.addView(coreGameIcon, new FrameLayout.LayoutParams(
                coreIconSize, coreIconSize, Gravity.CENTER));

        // Optimized lock-in status pill below core
        coreStatusBadge = new TextView(context);
        coreStatusBadge.setText("REACTOR PRIMED");
        coreStatusBadge.setTextSize(9.5f);
        coreStatusBadge.setLetterSpacing(0.14f);
        coreStatusBadge.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        coreStatusBadge.setTextColor(accent);
        coreStatusBadge.setPadding(dp(10), dp(3), dp(10), dp(3));
        android.graphics.drawable.Drawable badgeGlass = UiMotionHelper.buildGlassCardDrawable(context, 12f, 1f);
        GradientDrawable badgeBg = (badgeGlass instanceof android.graphics.drawable.LayerDrawable)
                ? (GradientDrawable) ((android.graphics.drawable.LayerDrawable) badgeGlass).getDrawable(0)
                : (GradientDrawable) badgeGlass;
        badgeBg.setColor(ThemeManager.getSurfaceColor(context));
        badgeBg.setCornerRadius(dp(12));
        badgeBg.setStroke(dp(1), accent);
        coreStatusBadge.setBackground(badgeGlass);
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        badgeLp.bottomMargin = dp(4);
        centerContainer.addView(coreStatusBadge, badgeLp);

        LinearLayout.LayoutParams centerLp = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 0.40f);
        mainRow.addView(centerContainer, centerLp);

        // ---------------------------------------------------------------------
        // 3. RIGHT COLUMN (~30%): Title, Profile Meta, START GAME & QUICK SETTINGS
        // ---------------------------------------------------------------------
        LinearLayout rightCol = new LinearLayout(context);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        rightCol.setGravity(Gravity.CENTER_VERTICAL);
        rightCol.setPadding(dp(10), 0, dp(4), 0);

        rightGameTitle = new TextView(context);
        rightGameTitle.setText("Select a Game");
        rightGameTitle.setTextSize(19);
        rightGameTitle.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        rightGameTitle.setTextColor(textPrimary);
        rightGameTitle.setMaxLines(2);
        rightGameTitle.setEllipsize(TextUtils.TruncateAt.END);
        rightCol.addView(rightGameTitle);

        rightGameMeta = new TextView(context);
        rightGameMeta.setText("ESPORTS PROFILE READY");
        rightGameMeta.setTextSize(10.5f);
        rightGameMeta.setLetterSpacing(0.08f);
        rightGameMeta.setTypeface(ThemeManager.getTypeface(context, Typeface.NORMAL));
        rightGameMeta.setTextColor(textSecondary);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        metaLp.topMargin = dp(2);
        metaLp.bottomMargin = dp(12);
        rightCol.addView(rightGameMeta, metaLp);

        // Primary START GAME CTA
        btnLaunch = new TextView(context);
        btnLaunch.setText("▶  START GAME");
        btnLaunch.setTextSize(13.5f);
        btnLaunch.setLetterSpacing(0.10f);
        btnLaunch.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        btnLaunch.setTextColor(ThemeManager.getOnAccentTextColor(context));
        btnLaunch.setGravity(Gravity.CENTER);
        btnLaunch.setSingleLine(true);

        GradientDrawable launchBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{accent, secondary}
        );
        launchBg.setCornerRadius(dp(12));
        btnLaunch.setBackground(launchBg);
        btnLaunch.setElevation(dp(4));
        UiMotionHelper.attachPressSpring(btnLaunch);
        btnLaunch.setOnClickListener(v -> {
            UiMotionHelper.hapticConfirm(v);
            if (AppConfigStore.isHapticsEnabled(getContext())) {
                HapticEngine.getInstance(getContext()).heavyClick();
            }
            RedMagicGameModel current = getSelectedGame();
            if (current != null && listener != null) {
                listener.onGameLaunch(current);
            }
        });
        LinearLayout.LayoutParams launchLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(42));
        launchLp.bottomMargin = dp(10);
        rightCol.addView(btnLaunch, launchLp);

        // Secondary QUICK SETTINGS CTA
        btnQuickSettings = new LinearLayout(context);
        btnQuickSettings.setOrientation(LinearLayout.HORIZONTAL);
        btnQuickSettings.setGravity(Gravity.CENTER);
        btnQuickSettings.setPadding(dp(10), 0, dp(10), 0);

        android.graphics.drawable.Drawable qsGlass = UiMotionHelper.buildGlassCardDrawable(context, 12f, 1.2f);
        btnQuickSettings.setBackground(qsGlass);

        ReactorSettingGearIcon gearIcon = new ReactorSettingGearIcon(context);
        LinearLayout.LayoutParams gearLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        gearLp.rightMargin = dp(8);
        btnQuickSettings.addView(gearIcon, gearLp);

        TextView qsText = new TextView(context);
        qsText.setText("QUICK SETTINGS");
        qsText.setTextSize(11.5f);
        qsText.setLetterSpacing(0.08f);
        qsText.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        qsText.setTextColor(textPrimary);
        qsText.setSingleLine(true);
        qsText.setEllipsize(TextUtils.TruncateAt.END);
        btnQuickSettings.addView(qsText);

        UiMotionHelper.attachPressSpring(btnQuickSettings);
        btnQuickSettings.setOnClickListener(v -> {
            UiMotionHelper.hapticTick(v);
            if (AppConfigStore.isHapticsEnabled(getContext())) {
                HapticEngine.getInstance(getContext()).click();
            }
            RedMagicGameModel current = getSelectedGame();
            if (current != null && listener != null) {
                listener.onGameConfigure(current);
            }
        });

        LinearLayout.LayoutParams qsLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(38));
        rightCol.addView(btnQuickSettings, qsLp);

        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 0.30f);
        rightLp.leftMargin = dp(6);
        mainRow.addView(rightCol, rightLp);

        addView(mainRow, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h > 0 && Math.abs(h - lastViewportHeight) > dp(4)) {
            lastViewportHeight = h;
            post(this::rebuildLeftGameList);
        }
        if (coreGameIcon != null && h > 0) {
            int iconSize = Math.max(dp(40), Math.min(dp(66), (int) (h * 0.30f)));
            ViewGroup.LayoutParams lp = coreGameIcon.getLayoutParams();
            if (lp != null) {
                lp.width = iconSize;
                lp.height = iconSize;
                coreGameIcon.setLayoutParams(lp);
            }
        }
        if (coreStatusBadge != null && w > 0) {
            coreStatusBadge.setMaxWidth(Math.max(dp(120), (int) (w * 0.36f)));
            coreStatusBadge.setSingleLine(true);
            coreStatusBadge.setEllipsize(android.text.TextUtils.TruncateAt.END);
        }
    }

    public void setOnReactorActionListener(OnReactorActionListener listener) {
        this.listener = listener;
    }

    public void setGames(List<RedMagicGameModel> newGames) {
        games.clear();
        if (newGames != null) {
            games.addAll(newGames);
        }
        if (selectedIndex >= games.size()) {
            selectedIndex = 0;
        }
        rebuildLeftGameList();
        bindActiveGame(false);
    }

    public RedMagicGameModel getSelectedGame() {
        if (games.isEmpty() || selectedIndex < 0 || selectedIndex >= games.size()) {
            return null;
        }
        return games.get(selectedIndex);
    }

    public void pauseAnimations() {
        if (dialCore != null) dialCore.stopAnimation();
    }

    public void resumeAnimations() {
        if (dialCore != null) dialCore.startAnimation();
    }

    private void rebuildLeftGameList() {
        if (leftGameList == null) return;
        leftGameList.removeAllViews();
        cardViews.clear();

        if (games.isEmpty()) return;

        Context ctx = getContext();
        int visibleCount = AppConfigStore.getReactorVisibleCardCount(ctx); // Default: 2
        int viewportH = (leftScroll.getHeight() > 0) ? leftScroll.getHeight() : (lastViewportHeight > 0 ? lastViewportHeight - dp(12) : dp(210));
        int gapPx = dp(10);
        int cardHeight = Math.max(dp(44), (viewportH - (gapPx * (visibleCount + 1))) / visibleCount);
        cardStepPx = cardHeight + gapPx;

        // Top & bottom padding so first and last cards scroll cleanly into focus without clipping
        leftGameList.setPadding(dp(2), gapPx / 2, dp(2), gapPx / 2);

        for (int i = 0; i < games.size(); i++) {
            final int index = i;
            RedMagicGameModel game = games.get(i);
            View card = build3DGameTile(ctx, game, index == selectedIndex);
            card.setOnClickListener(v -> {
                if (selectedIndex != index) {
                    selectGameIndex(index, true);
                } else {
                    if (AppConfigStore.isHapticsEnabled(ctx)) {
                        HapticEngine.getInstance(ctx).tick();
                    }
                    dialCore.triggerBoostLockPulse();
                }
                leftScroll.smoothScrollTo(0, Math.max(0, index * cardStepPx));
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, cardHeight);
            lp.bottomMargin = gapPx;
            leftGameList.addView(card, lp);
            cardViews.add(card);
        }

        post(this::handleScroll3DEffects);
    }

    private View build3DGameTile(Context ctx, RedMagicGameModel game, boolean isSelected) {
        int accent = ThemeManager.getAccentColor(ctx);
        int cardBg = ThemeManager.getCardBackgroundColor(ctx);
        int border = ThemeManager.getCardBorderColor(ctx);
        int textPrimary = ThemeManager.getTextPrimary(ctx);
        int textSecondary = ThemeManager.getTextSecondary(ctx);

        LinearLayout tile = new LinearLayout(ctx);
        tile.setOrientation(LinearLayout.HORIZONTAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(dp(12), dp(8), dp(12), dp(8));
        tile.setCameraDistance(8000f * ctx.getResources().getDisplayMetrics().density);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(cardBg);
        bg.setStroke(dp(isSelected ? 1.8f : 1f), isSelected ? accent : border);
        tile.setBackground(bg);
        tile.setElevation(dp(isSelected ? 6 : 2));

        ImageView iconView = new ImageView(ctx);
        if (game.icon != null) {
            iconView.setImageDrawable(game.icon);
        } else {
            iconView.setImageResource(R.mipmap.ic_launcher);
        }
        iconView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iconView.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(10));
            }
        });
        iconView.setClipToOutline(true);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(42), dp(42));
        iconLp.rightMargin = dp(10);
        tile.addView(iconView, iconLp);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(ctx);
        title.setText(game.title);
        title.setTextSize(13);
        title.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        title.setTextColor(isSelected ? accent : textPrimary);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(title);

        TextView sub = new TextView(ctx);
        sub.setText(isSelected ? ("● " + game.genre + " • BOOSTED") : game.genre);
        sub.setTextSize(9.5f);
        sub.setTypeface(ThemeManager.getTypeface(ctx, Typeface.NORMAL));
        sub.setTextColor(isSelected ? accent : textSecondary);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(sub);

        tile.addView(textCol, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        return tile;
    }

    /**
     * Applies 3D perspective tilt, depth scale, and auto-locks focused game into Reactor Core as you scroll.
     */
    private void handleScroll3DEffects() {
        if (cardViews.isEmpty() || leftScroll.getHeight() <= 0) return;

        int scrollY = leftScroll.getScrollY();
        float focusY = scrollY + (leftScroll.getHeight() * 0.34f);

        int closestIndex = selectedIndex;
        float closestDist = Float.MAX_VALUE;

        for (int i = 0; i < cardViews.size(); i++) {
            View card = cardViews.get(i);
            float cardCenterY = card.getTop() + (card.getHeight() * 0.5f);
            float delta = cardCenterY - focusY;
            float norm = Math.max(-1f, Math.min(1f, delta / Math.max(1f, leftScroll.getHeight() * 0.65f)));

            // 3D tile perspective tilt & depth scaling
            card.setRotationX(-norm * 10f);
            float scale = 1.0f - (Math.abs(norm) * 0.06f);
            card.setScaleX(scale);
            card.setScaleY(scale);
            card.setAlpha(1.0f - (Math.abs(norm) * 0.25f));

            float absDist = Math.abs(delta);
            if (absDist < closestDist) {
                closestDist = absDist;
                closestIndex = i;
            }
        }

        if (closestIndex != selectedIndex && closestIndex >= 0 && closestIndex < games.size()) {
            selectGameIndex(closestIndex, true);
        }
    }

    private void snapToNearestCard() {
        if (isUserTouchingList || cardStepPx <= 0 || cardViews.isEmpty()) return;
        int targetY = Math.max(0, selectedIndex * cardStepPx);
        leftScroll.smoothScrollTo(0, targetY);
    }

    private void selectGameIndex(int newIndex, boolean animateCoreLock) {
        selectedIndex = newIndex;
        UiMotionHelper.hapticTick(this);
        if (AppConfigStore.isHapticsEnabled(getContext())) {
            HapticEngine.getInstance(getContext()).tick();
        }
        updateCardSelectionStyles();
        bindActiveGame(animateCoreLock);
    }

    private void updateCardSelectionStyles() {
        Context ctx = getContext();
        int accent = ThemeManager.getAccentColor(ctx);
        int border = ThemeManager.getCardBorderColor(ctx);
        int cardBg = ThemeManager.getCardBackgroundColor(ctx);
        int textPrimary = ThemeManager.getTextPrimary(ctx);
        int textSecondary = ThemeManager.getTextSecondary(ctx);

        for (int i = 0; i < cardViews.size() && i < games.size(); i++) {
            boolean sel = (i == selectedIndex);
            View card = cardViews.get(i);
            android.graphics.drawable.Drawable glass = UiMotionHelper.buildGlassCardDrawable(ctx, 14f, sel ? 1.8f : 1f);
            GradientDrawable bg = (glass instanceof android.graphics.drawable.LayerDrawable)
                    ? (GradientDrawable) ((android.graphics.drawable.LayerDrawable) glass).getDrawable(0)
                    : (GradientDrawable) glass;
            bg.setCornerRadius(dp(14));
            bg.setColor(cardBg);
            bg.setStroke(dp(sel ? 1.8f : 1f), sel ? accent : border);
            card.setBackground(glass);
            card.setElevation(dp(sel ? 6 : 2));

            if (card instanceof LinearLayout) {
                LinearLayout ll = (LinearLayout) card;
                if (ll.getChildCount() >= 2 && ll.getChildAt(1) instanceof LinearLayout) {
                    LinearLayout textCol = (LinearLayout) ll.getChildAt(1);
                    if (textCol.getChildCount() >= 2) {
                        TextView t = (TextView) textCol.getChildAt(0);
                        TextView s = (TextView) textCol.getChildAt(1);
                        t.setTextColor(sel ? accent : textPrimary);
                        s.setTextColor(sel ? accent : textSecondary);
                        s.setText(sel ? ("● " + games.get(i).genre + " • BOOSTED") : games.get(i).genre);
                    }
                }
            }
        }
    }

    private void bindActiveGame(boolean animateCoreLock) {
        RedMagicGameModel game = getSelectedGame();
        if (game == null) {
            rightGameTitle.setText("No Games Added");
            rightGameMeta.setText("ADD A GAME TO OPTIMIZE");
            coreGameIcon.setImageResource(R.mipmap.ic_launcher);
            coreStatusBadge.setText("REACTOR IDLE");
            return;
        }

        rightGameTitle.setText(game.title);
        rightGameMeta.setText(game.genre + "  •  " + game.estimatedFps + "Hz READY");
        coreStatusBadge.setText("OPTIMIZED  •  " + game.title.toUpperCase());

        if (game.icon != null) {
            coreGameIcon.setImageDrawable(game.icon);
        } else {
            coreGameIcon.setImageResource(R.mipmap.ic_launcher);
        }

        if (animateCoreLock) {
            coreGameIcon.setScaleX(0.68f);
            coreGameIcon.setScaleY(0.68f);
            coreGameIcon.setAlpha(0.35f);
            coreGameIcon.animate().alpha(1f).setDuration(180).start();

            SpringAnimation sx = new SpringAnimation(coreGameIcon, DynamicAnimation.SCALE_X, 1f);
            sx.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_LOW_BOUNCY).setStiffness(SpringForce.STIFFNESS_MEDIUM);
            sx.start();

            SpringAnimation sy = new SpringAnimation(coreGameIcon, DynamicAnimation.SCALE_Y, 1f);
            sy.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_LOW_BOUNCY).setStiffness(SpringForce.STIFFNESS_MEDIUM);
            sy.start();

            dialCore.triggerBoostLockPulse();
        }
    }

    private void animateButtonPress(View v) {
        v.setScaleX(0.95f);
        v.setScaleY(0.95f);
        SpringAnimation sx = new SpringAnimation(v, DynamicAnimation.SCALE_X, 1f);
        sx.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY).setStiffness(SpringForce.STIFFNESS_MEDIUM);
        sx.start();
        SpringAnimation sy = new SpringAnimation(v, DynamicAnimation.SCALE_Y, 1f);
        sy.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY).setStiffness(SpringForce.STIFFNESS_MEDIUM);
        sy.start();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (dialCore != null) dialCore.startAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(snapCheckRunnable);
        if (dialCore != null) dialCore.stopAnimation();
        super.onDetachedFromWindow();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    /**
     * Multi-ring spinning Reactor Core with live RGB spectrum support and boost lock-in shockwave.
     */
    private static class RedMagicReactorDialCore extends View {
        private final Paint railPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint outerRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint notchPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pulseRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF outerRect = new RectF();
        private final RectF midRect = new RectF();

        private ValueAnimator spinAnim;
        private ValueAnimator lockPulseAnim;
        private float spinAngle = 0f;
        private float rgbHue = 0f;
        private float lockPulseProgress = 0f;

        public RedMagicReactorDialCore(Context context) {
            super(context);
            float d = context.getResources().getDisplayMetrics().density;

            railPaint.setStyle(Paint.Style.STROKE);
            railPaint.setStrokeWidth(1.5f * d);

            outerRingPaint.setStyle(Paint.Style.STROKE);
            outerRingPaint.setStrokeWidth(2.2f * d);

            arcPaint.setStyle(Paint.Style.STROKE);
            arcPaint.setStrokeWidth(3.5f * d);
            arcPaint.setStrokeCap(Paint.Cap.ROUND);

            notchPaint.setStyle(Paint.Style.STROKE);
            notchPaint.setStrokeWidth(1.4f * d);

            pulseRingPaint.setStyle(Paint.Style.STROKE);
            pulseRingPaint.setStrokeWidth(2.5f * d);
        }

        public void startAnimation() {
            stopAnimation();
            spinAnim = ValueAnimator.ofFloat(0f, 360f);
            spinAnim.setDuration(4200L);
            spinAnim.setRepeatCount(ValueAnimator.INFINITE);
            spinAnim.setInterpolator(new LinearInterpolator());
            spinAnim.addUpdateListener(a -> {
                spinAngle = (float) a.getAnimatedValue();
                rgbHue = (rgbHue + 1.4f) % 360f;
                invalidate();
            });
            spinAnim.start();
        }

        public void stopAnimation() {
            if (spinAnim != null) {
                spinAnim.cancel();
                spinAnim = null;
            }
            if (lockPulseAnim != null) {
                lockPulseAnim.cancel();
                lockPulseAnim = null;
            }
        }

        public void triggerBoostLockPulse() {
            if (lockPulseAnim != null) lockPulseAnim.cancel();
            lockPulseAnim = ValueAnimator.ofFloat(0f, 1f);
            lockPulseAnim.setDuration(480L);
            lockPulseAnim.setInterpolator(new DecelerateInterpolator());
            lockPulseAnim.addUpdateListener(a -> {
                lockPulseProgress = (float) a.getAnimatedValue();
                invalidate();
            });
            lockPulseAnim.start();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float maxR = Math.min(w, h) * 0.44f;

            Context ctx = getContext();
            int accent = ThemeManager.getDynamicThemeAccent(ctx, rgbHue);
            int secondary = ThemeManager.getDynamicThemeSecondary(ctx, rgbHue);
            int border = ThemeManager.getCardBorderColor(ctx);

            // Side mechanical chassis rails
            railPaint.setShader(new LinearGradient(0, cy, w, cy,
                    new int[]{Color.TRANSPARENT, accent, Color.TRANSPARENT},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            railPaint.setAlpha(110);
            canvas.drawLine(0, cy, cx - maxR * 0.96f, cy, railPaint);
            canvas.drawLine(cx + maxR * 0.96f, cy, w, cy, railPaint);

            // Soft radial core aura
            glowPaint.setShader(new RadialGradient(cx, cy, maxR * 1.05f,
                    new int[]{Color.argb(72, Color.red(accent), Color.green(accent), Color.blue(accent)), Color.TRANSPARENT},
                    new float[]{0.25f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, maxR * 1.05f, glowPaint);

            // Outer mechanical bezel + precision degree ticks
            outerRingPaint.setColor(border);
            outerRect.set(cx - maxR, cy - maxR, cx + maxR, cy + maxR);
            canvas.drawArc(outerRect, 0, 360, false, outerRingPaint);

            notchPaint.setColor(accent);
            notchPaint.setAlpha(135);
            for (int deg = 0; deg < 360; deg += 15) {
                double rad = Math.toRadians(deg);
                float inner = (deg % 45 == 0) ? maxR * 0.87f : maxR * 0.92f;
                canvas.drawLine(
                        cx + (float) (Math.cos(rad) * inner),
                        cy + (float) (Math.sin(rad) * inner),
                        cx + (float) (Math.cos(rad) * maxR),
                        cy + (float) (Math.sin(rad) * maxR),
                        notchPaint
                );
            }

            // Counter-rotating sweeping energy arcs
            float midR = maxR * 0.78f;
            midRect.set(cx - midR, cy - midR, cx + midR, cy + midR);
            arcPaint.setShader(new SweepGradient(cx, cy,
                    new int[]{Color.TRANSPARENT, secondary, accent, Color.TRANSPARENT},
                    new float[]{0f, 0.35f, 0.72f, 1f}));

            canvas.save();
            canvas.rotate(spinAngle, cx, cy);
            canvas.drawArc(midRect, 0, 140, false, arcPaint);
            canvas.drawArc(midRect, 180, 140, false, arcPaint);
            canvas.restore();

            // Boost lock-in expanding shockwave ring on scroll/tap selection
            if (lockPulseProgress > 0f && lockPulseProgress < 1f) {
                float pulseR = (maxR * 0.45f) + (maxR * 0.60f * lockPulseProgress);
                int alpha = (int) (220 * (1f - lockPulseProgress));
                pulseRingPaint.setColor(accent);
                pulseRingPaint.setAlpha(alpha);
                canvas.drawCircle(cx, cy, pulseR, pulseRingPaint);
            }
        }
    }

    /**
     * Preserved public gear icon component used by Quick Settings button.
     */
    public static class ReactorSettingGearIcon extends View {
        private final Paint gearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public ReactorSettingGearIcon(Context context) {
            super(context);
            gearPaint.setStyle(Paint.Style.STROKE);
            gearPaint.setStrokeWidth(1.8f * context.getResources().getDisplayMetrics().density);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() * 0.5f;
            float cy = getHeight() * 0.5f;
            float r = Math.min(cx, cy) * 0.55f;
            gearPaint.setColor(ThemeManager.getAccentColor(getContext()));
            canvas.drawCircle(cx, cy, r, gearPaint);
            canvas.drawCircle(cx, cy, r * 0.35f, gearPaint);
            for (int i = 0; i < 6; i++) {
                double rad = Math.toRadians(i * 60);
                canvas.drawLine(
                        cx + (float) (Math.cos(rad) * r),
                        cy + (float) (Math.sin(rad) * r),
                        cx + (float) (Math.cos(rad) * (r * 1.45f)),
                        cy + (float) (Math.sin(rad) * (r * 1.45f)),
                        gearPaint
                );
            }
        }
    }
}
