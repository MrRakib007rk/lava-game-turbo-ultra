package com.rk.lavadashboard;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import com.rk.lavadashboard.haptics.HapticEngine;
import com.rk.lavadashboard.ui.ThemeManager;

/**
 * Mode A: RedMagic 3D Parallax Cover Flow Carousel View.
 *
 * Recreates the exact RedMagic Game Space Cover Flow aesthetic:
 *  - Adaptive exact card proportions locking 16:9 / 3:4 geometry.
 *  - Skewed parallelogram cards with metallic diagonal carbon slats / louvers.
 *  - Dynamic theme-adaptive background void fill (Vibrant Red, Green, Cyber RGB spectrum, Purple).
 *  - Ambient radial flare and perspective cybernetic floor grid with parallax shift.
 *  - Battery optimization: Throttles to 60 FPS when idle for > 10 seconds.
 *  - Active center card features elevated Z-depth and vibrant glowing neon perimeter.
 */
public class RedMagicCarouselView extends FrameLayout {

    public interface OnCarouselActionListener {
        void onGameLaunch(RedMagicGameModel game);
        void onGameConfigure(RedMagicGameModel game);
        void onAddGameRequested();
    }

    private final List<RedMagicGameModel> games = new ArrayList<>();
    private final List<View> cardViews = new ArrayList<>();

    private int currentIndex = 0;
    private int lastHapticCardIndex = -1;
    private float currentScrollOffset = 0f;
    private int cardWidth;
    private int cardHeight;
    private int cardSpacing;

    private float lastTouchX;
    private boolean isDragging = false;
    private VelocityTracker velocityTracker;
    private ValueAnimator scrollAnimator;
    private int touchSlop;

    private OnCarouselActionListener listener;

    // Background Void Graphics & Theme Spectrum
    private final Paint bgGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgGridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path gridPath = new Path();
    private float currentRgbHue = 0f;
    private long lastTouchTime = SystemClock.uptimeMillis();
    private ValueAnimator rgbCycleAnimator;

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

        bgGlowPaint.setStyle(Paint.Style.FILL);
        bgGridPaint.setStyle(Paint.Style.STROKE);
        bgGridPaint.setStrokeWidth(dp(1.2f));

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int screenW = dm.widthPixels;
        int screenH = dm.heightPixels;
        computeDimensions(screenW, screenH);

        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();

        // Slow spectrum cycling animator (12s full loop)
        rgbCycleAnimator = ValueAnimator.ofFloat(0f, 360f);
        rgbCycleAnimator.setDuration(12000);
        rgbCycleAnimator.setRepeatCount(ValueAnimator.INFINITE);
        rgbCycleAnimator.setInterpolator(new LinearInterpolator());
        rgbCycleAnimator.addUpdateListener(anim -> {
            currentRgbHue = (float) anim.getAnimatedValue();
            long now = SystemClock.uptimeMillis();
            boolean isIdle = (now - lastTouchTime > 10000);
            if (isIdle) {
                // Throttle to 60 FPS when idle to conserve battery
                if ((System.nanoTime() / 16_000_000) % 2 == 0) {
                    invalidate();
                }
            } else {
                invalidate();
            }
        });
        rgbCycleAnimator.start();
    }

    private void computeDimensions(int w, int h) {
        boolean isLandscape = w > h;
        if (isLandscape) {
            // Proportional card dimensions locked to screen height
            cardHeight = (int) (h * 0.58f);
            cardWidth = (int) (cardHeight * 0.72f);
        } else {
            cardWidth = (int) (w * 0.65f);
            cardHeight = dp(270);
        }
        cardWidth = Math.max(dp(200), Math.min(dp(360), cardWidth));
        cardSpacing = (int) (cardWidth * 0.80f);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            computeDimensions(w, h);
            for (View card : cardViews) {
                ViewGroup.LayoutParams lp = card.getLayoutParams();
                if (lp != null) {
                    lp.width = cardWidth;
                    lp.height = cardHeight;
                    card.setLayoutParams(lp);
                }
            }
            updateCardTransforms();
        }
    }

    public void setOnCarouselActionListener(OnCarouselActionListener listener) {
        this.listener = listener;
    }

    public void setGames(List<RedMagicGameModel> newGames) {
        this.games.clear();
        if (newGames != null) {
            this.games.addAll(newGames);
        }
        rebuildCards();
    }

    public RedMagicGameModel getSelectedGame() {
        if (games.isEmpty()) return null;
        int gameIdx = currentIndex - 1;
        if (gameIdx >= 0 && gameIdx < games.size()) {
            return games.get(gameIdx);
        }
        return games.get(0);
    }

    private void rebuildCards() {
        removeAllViews();
        cardViews.clear();

        // Card 0: "+ Add Games" card
        View addCard = createAddGamesCard();
        LayoutParams lpAdd = new LayoutParams(cardWidth, cardHeight, Gravity.CENTER);
        addView(addCard, lpAdd);
        cardViews.add(addCard);

        // Cards 1..N: Installed game cards
        for (int i = 0; i < games.size(); i++) {
            final int cardIndex = i + 1;
            RedMagicGameModel game = games.get(i);
            View card = createRedMagicCard(game, cardIndex);
            LayoutParams lp = new LayoutParams(cardWidth, cardHeight, Gravity.CENTER);
            addView(card, lp);
            cardViews.add(card);
        }

        // Start focused on the first game
        currentIndex = games.isEmpty() ? 0 : 1;
        currentScrollOffset = currentIndex;
        post(this::updateCardTransforms);
    }

    private View createAddGamesCard() {
        FrameLayout cardRoot = new FrameLayout(getContext());

        RedMagicSlattedCardBg bg = new RedMagicSlattedCardBg(getContext(), false);
        cardRoot.addView(bg, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        LinearLayout content = new LinearLayout(getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);

        TextView plusBox = new TextView(getContext());
        plusBox.setText("+");
        plusBox.setTextColor(0xFF90A4AE);
        plusBox.setTextSize(36f);
        plusBox.setTypeface(Typeface.DEFAULT);
        plusBox.setGravity(Gravity.CENTER);

        GradientDrawable pbBg = new GradientDrawable();
        pbBg.setColor(0xDD17202C);
        pbBg.setCornerRadius(dp(12));
        pbBg.setStroke(dp(1.5f), 0xFF37474F);
        plusBox.setBackground(pbBg);

        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(dp(64), dp(64));
        pbLp.setMargins(0, 0, 0, dp(16));
        content.addView(plusBox, pbLp);

        TextView addTv = new TextView(getContext());
        addTv.setText("Add Games");
        addTv.setTextColor(0xFFCFD8DC);
        addTv.setTextSize(12f);
        addTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        content.addView(addTv);

        cardRoot.addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        cardRoot.setOnClickListener(v -> {
            lastTouchTime = SystemClock.uptimeMillis();
            if (currentIndex != 0) {
                smoothScrollToIndex(0);
            } else if (listener != null) {
                listener.onAddGameRequested();
            }
        });
        return cardRoot;
    }

    private View createRedMagicCard(RedMagicGameModel game, int cardIndex) {
        FrameLayout cardRoot = new FrameLayout(getContext());

        // 1. Slatted Metallic Carbon Background with Neon Glow
        RedMagicSlattedCardBg bg = new RedMagicSlattedCardBg(getContext(), true);
        cardRoot.addView(bg, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // 2. Options dots "•••" at top right
        TextView dotsBtn = new TextView(getContext());
        dotsBtn.setText("•••");
        dotsBtn.setTextColor(0xFFCFD8DC);
        dotsBtn.setTextSize(14f);
        dotsBtn.setTypeface(Typeface.DEFAULT_BOLD);
        dotsBtn.setGravity(Gravity.CENTER);
        dotsBtn.setPadding(dp(16), dp(12), dp(20), dp(14));
        LayoutParams dotsLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        cardRoot.addView(dotsBtn, dotsLp);
        dotsBtn.setOnClickListener(v -> {
            lastTouchTime = SystemClock.uptimeMillis();
            HapticEngine.getInstance(getContext()).click();
            if (listener != null) listener.onGameConfigure(game);
        });

        // 3. Center Game Icon in rounded capsule
        FrameLayout iconHolder = new FrameLayout(getContext());
        GradientDrawable iconBg = new GradientDrawable();
        iconBg.setColor(0xEE1A2233);
        iconBg.setCornerRadius(dp(16));
        iconBg.setStroke(dp(1.5f), 0xFF546E7A);
        iconHolder.setBackground(iconBg);

        ImageView iconImg = new ImageView(getContext());
        if (game.icon != null) {
            iconImg.setImageDrawable(game.icon);
        } else {
            iconImg.setImageResource(R.mipmap.ic_launcher);
        }
        iconImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LayoutParams imgLp = new LayoutParams(dp(54), dp(54), Gravity.CENTER);
        iconHolder.addView(iconImg, imgLp);

        LayoutParams holderLp = new LayoutParams(dp(72), dp(72), Gravity.CENTER);
        cardRoot.addView(iconHolder, holderLp);

        // 4. Bottom Nameplate: Mini square icon + Game Title
        LinearLayout nameplate = new LinearLayout(getContext());
        nameplate.setOrientation(LinearLayout.HORIZONTAL);
        nameplate.setGravity(Gravity.CENTER_VERTICAL);
        nameplate.setPadding(dp(10), dp(6), dp(12), dp(6));

        GradientDrawable npBg = new GradientDrawable();
        npBg.setColor(0xDD0C0F17);
        npBg.setCornerRadius(dp(8));
        npBg.setStroke(dp(1), 0x44FF1744);
        nameplate.setBackground(npBg);

        ImageView miniIcon = new ImageView(getContext());
        if (game.icon != null) miniIcon.setImageDrawable(game.icon);
        miniIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams miniLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        miniLp.setMargins(0, 0, dp(6), 0);
        nameplate.addView(miniIcon, miniLp);

        TextView titleTv = new TextView(getContext());
        titleTv.setText(game.title);
        titleTv.setTextColor(Color.WHITE);
        titleTv.setTextSize(11.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setSingleLine(true);
        nameplate.addView(titleTv);

        LayoutParams npLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        npLp.setMargins(dp(12), 0, dp(12), dp(16));
        cardRoot.addView(nameplate, npLp);

        cardRoot.setOnClickListener(v -> {
            lastTouchTime = SystemClock.uptimeMillis();
            if (cardIndex != currentIndex) {
                smoothScrollToIndex(cardIndex);
            } else if (listener != null) {
                HapticEngine.getInstance(getContext()).click();
                listener.onGameLaunch(game);
            }
        });

        return cardRoot;
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        updateCardTransforms();
    }

    private void updateCardTransforms() {
        checkHapticTrigger();
        for (int i = 0; i < cardViews.size(); i++) {
            View card = cardViews.get(i);
            float offsetFromCenter = (i - currentScrollOffset);

            float transX = offsetFromCenter * cardSpacing;
            card.setTranslationX(transX);
            card.setTranslationY(-dp(14));

            float rotY = -offsetFromCenter * 24f;
            rotY = Math.max(-36f, Math.min(36f, rotY));
            card.setRotationY(rotY);

            float dist = Math.abs(offsetFromCenter);
            float scale = 1.05f - Math.min(1.0f, dist * 0.20f);
            card.setScaleX(scale);
            card.setScaleY(scale);

            float alpha = 1.0f - Math.min(1.0f, dist * 0.35f);
            card.setAlpha(Math.max(0.40f, alpha));

            card.setTranslationZ((1.0f - Math.min(1.0f, dist)) * 32f);

            View bg = card instanceof FrameLayout && ((FrameLayout) card).getChildCount() > 0
                    ? ((FrameLayout) card).getChildAt(0) : null;
            if (bg instanceof RedMagicSlattedCardBg) {
                ((RedMagicSlattedCardBg) bg).setActive(dist < 0.4f);
            }
        }
    }

    private void checkHapticTrigger() {
        int rounded = Math.round(currentScrollOffset);
        if (rounded != lastHapticCardIndex && rounded >= 0 && rounded < cardViews.size()) {
            lastHapticCardIndex = rounded;
            HapticEngine.getInstance(getContext()).tick();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cx = w / 2f;
        float cy = h * 0.44f;

        Context context = getContext();
        int accentColor = ThemeManager.getDynamicThemeAccent(context, currentRgbHue);
        int baseBgColor = ThemeManager.getBackgroundColor(context);

        // 1. Base theme ambient backdrop
        canvas.drawColor(baseBgColor);

        // 2. Focused Card Dynamic Ambient Radial Flare (fills bare black void)
        float activeCardOffset = (currentIndex - currentScrollOffset) * cardSpacing;
        float flareCx = cx + activeCardOffset;
        float flareRadius = Math.max(w, h) * 0.55f;

        int flareCore = (accentColor & 0x00FFFFFF) | 0x44000000;
        int flareMid = (accentColor & 0x00FFFFFF) | 0x18000000;
        RadialGradient flareShader = new RadialGradient(
                flareCx, cy, flareRadius,
                new int[]{flareCore, flareMid, 0x00000000},
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP
        );
        bgGlowPaint.setShader(flareShader);
        canvas.drawCircle(flareCx, cy, flareRadius, bgGlowPaint);

        // 3. Cybernetic Perspective Floor Grid
        float floorY = h * 0.60f;
        int gridColor = (accentColor & 0x00FFFFFF) | 0x22000000;
        bgGridPaint.setColor(gridColor);

        // Horizontal perspective rungs
        for (int i = 0; i < 7; i++) {
            float prog = (float) Math.pow(i / 6.0f, 1.8f);
            float y = floorY + prog * (h - floorY);
            canvas.drawLine(0, y, w, y, bgGridPaint);
        }

        // Radiating perspective lines with parallax scroll drift
        float parallaxShift = (currentScrollOffset % 1.0f) * dp(32);
        for (float x = -w * 0.2f; x <= w * 1.2f; x += dp(56)) {
            gridPath.reset();
            gridPath.moveTo(cx + (x - cx) * 0.25f, floorY);
            gridPath.lineTo(x + parallaxShift, h);
            canvas.drawPath(gridPath, bgGridPaint);
        }

        // 4. Subtle Top Cyber Perimeter Scanline
        int topEdgeColor = (accentColor & 0x00FFFFFF) | 0x28000000;
        bgGridPaint.setColor(topEdgeColor);
        canvas.drawLine(0, dp(2), w, dp(2), bgGridPaint);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        lastTouchTime = SystemClock.uptimeMillis();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastTouchX = ev.getX();
                isDragging = false;
                if (velocityTracker == null) {
                    velocityTracker = VelocityTracker.obtain();
                } else {
                    velocityTracker.clear();
                }
                velocityTracker.addMovement(ev);
                if (scrollAnimator != null && scrollAnimator.isRunning()) {
                    scrollAnimator.cancel();
                    isDragging = true;
                }
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = ev.getX() - lastTouchX;
                if (Math.abs(dx) > touchSlop) {
                    isDragging = true;
                    lastTouchX = ev.getX();
                    return true;
                }
                break;
        }
        return isDragging;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        lastTouchTime = SystemClock.uptimeMillis();
        if (velocityTracker == null) {
            velocityTracker = VelocityTracker.obtain();
        }
        velocityTracker.addMovement(ev);

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastTouchX = ev.getX();
                if (scrollAnimator != null && scrollAnimator.isRunning()) {
                    scrollAnimator.cancel();
                }
                return true;

            case MotionEvent.ACTION_MOVE:
                float dx = ev.getX() - lastTouchX;
                lastTouchX = ev.getX();
                float offsetDelta = -dx / (float) cardSpacing;
                currentScrollOffset += offsetDelta;

                float minOffset = -0.3f;
                float maxOffset = Math.max(0, cardViews.size() - 1) + 0.3f;
                currentScrollOffset = Math.max(minOffset, Math.min(maxOffset, currentScrollOffset));

                updateCardTransforms();
                invalidate();
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                velocityTracker.computeCurrentVelocity(1000);
                float xVel = velocityTracker.getXVelocity();

                int targetIndex = Math.round(currentScrollOffset);
                if (Math.abs(xVel) > 400) {
                    if (xVel < 0) {
                        targetIndex = (int) Math.floor(currentScrollOffset + 0.8f);
                    } else {
                        targetIndex = (int) Math.ceil(currentScrollOffset - 0.8f);
                    }
                }
                targetIndex = Math.max(0, Math.min(cardViews.size() - 1, targetIndex));
                smoothScrollToIndex(targetIndex);

                velocityTracker.recycle();
                velocityTracker = null;
                return true;
        }
        return super.onTouchEvent(ev);
    }

    public void smoothScrollToIndex(int targetIndex) {
        if (cardViews.isEmpty()) return;
        targetIndex = Math.max(0, Math.min(cardViews.size() - 1, targetIndex));
        currentIndex = targetIndex;

        if (scrollAnimator != null && scrollAnimator.isRunning()) {
            scrollAnimator.cancel();
        }

        scrollAnimator = ValueAnimator.ofFloat(currentScrollOffset, targetIndex);
        scrollAnimator.setDuration(260);
        scrollAnimator.setInterpolator(new DecelerateInterpolator(1.8f));
        scrollAnimator.addUpdateListener(animation -> {
            currentScrollOffset = (float) animation.getAnimatedValue();
            updateCardTransforms();
            invalidate();
        });
        scrollAnimator.start();
    }

    private int dp(float val) {
        return (int) (val * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static class RedMagicSlattedCardBg extends View {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint slatPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint slatShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path cardPath = new Path();

        private boolean isActive = false;
        private final boolean isGameCard;

        public RedMagicSlattedCardBg(Context context, boolean isGameCard) {
            super(context);
            this.isGameCard = isGameCard;
            init();
        }

        private void init() {
            fillPaint.setStyle(Paint.Style.FILL);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(3.5f);

            slatPaint.setStyle(Paint.Style.STROKE);
            slatPaint.setStrokeWidth(12f);
            slatPaint.setColor(0xFF263238);

            slatShadowPaint.setStyle(Paint.Style.STROKE);
            slatShadowPaint.setStrokeWidth(3f);
            slatShadowPaint.setColor(0x88000000);
        }

        public void setActive(boolean active) {
            if (this.isActive != active) {
                this.isActive = active;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float slant = w * 0.12f;

            cardPath.reset();
            cardPath.moveTo(slant, 0);
            cardPath.lineTo(w, 0);
            cardPath.lineTo(w - slant, h);
            cardPath.lineTo(0, h);
            cardPath.close();

            // Card Base Fill
            fillPaint.setShader(new LinearGradient(
                    0, 0, w, h,
                    new int[]{0xFF1C2230, 0xFF10141E, 0xFF0B0E16},
                    null, Shader.TileMode.CLAMP
            ));
            canvas.drawPath(cardPath, fillPaint);

            // Diagonal Metallic Slats
            canvas.save();
            canvas.clipPath(cardPath);

            int slatSpacing = 32;
            for (int x = -h; x < w + h; x += slatSpacing) {
                canvas.drawLine(x, 0, x + h * 0.6f, h, slatPaint);
                canvas.drawLine(x + 6f, 0, x + h * 0.6f + 6f, h, slatShadowPaint);
            }
            canvas.restore();

            Context ctx = getContext();
            int accent = ThemeManager.getAccentColor(ctx);
            int secondary = ThemeManager.getAccentSecondary(ctx);

            if (isActive && isGameCard) {
                borderPaint.setStrokeWidth(4.5f);
                borderPaint.setShader(new LinearGradient(
                        0, 0, w, h,
                        new int[]{secondary, accent, secondary, accent},
                        null, Shader.TileMode.CLAMP
                ));
            } else {
                borderPaint.setStrokeWidth(2f);
                borderPaint.setShader(new LinearGradient(
                        0, 0, 0, h,
                        new int[]{(accent & 0x00FFFFFF) | 0x88000000, 0x44263238, 0x2210141E},
                        null, Shader.TileMode.CLAMP
                ));
            }
            canvas.drawPath(cardPath, borderPaint);
        }
    }
}
