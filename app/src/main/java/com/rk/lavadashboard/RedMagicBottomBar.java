package com.rk.lavadashboard;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.rk.lavadashboard.haptics.HapticEngine;
import com.rk.lavadashboard.ui.AppConfigStore;
import com.rk.lavadashboard.ui.ThemeManager;

/**
 * Simplified Single-Row RedMagic Floating Bottom Dock:
 * - Preserves exact original OnBottomBarActionListener signatures for 100% MainActivity compatibility.
 * - Zero duplicate mode button (top bar [::] handles Reactor <-> 3D Carousel switching).
 * - Centered HorizontalScrollView for clean rendering across 280–600 DPI.
 * - 100% synced with ThemeManager (Esports Red, System Light, System Dark, RGB).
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
    private TextView btnLobby;
    private TextView btnSuperBase;
    private TextView pillDnd;
    private TextView pillEq;
    private TextView pillDpi;

    private boolean isLobbySelected = true;
    private boolean isCarouselMode = false;
    private boolean isShieldActive = true;

    public RedMagicBottomBar(Context context) {
        super(context);
        init(context);
    }

    public RedMagicBottomBar(Context context, AttributeSet attrs) {
        super(context);
        init(context);
    }

    private void init(Context context) {
        int surface = ThemeManager.getSurfaceColor(context);
        int cardBg = ThemeManager.getCardBackgroundColor(context);
        int border = ThemeManager.getCardBorderColor(context);
        int accent = ThemeManager.getAccentColor(context);
        int textPrimary = ThemeManager.getTextPrimary(context);

        isShieldActive = AppConfigStore.getBoolean(context, AppConfigStore.KEY_DND_SHIELD, true);

        HorizontalScrollView hsv = new HorizontalScrollView(context);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setHorizontalFadingEdgeEnabled(true);
        hsv.setFadingEdgeLength(dp(18));
        hsv.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);

        LinearLayout dock = new LinearLayout(context);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setPadding(dp(10), dp(6), dp(10), dp(6));

        GradientDrawable dockBg = new GradientDrawable();
        dockBg.setColor(Color.argb(242, Color.red(surface), Color.green(surface), Color.blue(surface)));
        dockBg.setCornerRadius(dp(22));
        dockBg.setStroke(dp(1.2f), accent);
        dock.setBackground(dockBg);
        dock.setElevation(dp(8));

        // 1. Segmented Primary Mode Switcher (GAME LOBBY | SUPER BASE)
        LinearLayout pillTabs = new LinearLayout(context);
        pillTabs.setOrientation(LinearLayout.HORIZONTAL);
        pillTabs.setPadding(dp(3), dp(3), dp(3), dp(3));
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(cardBg);
        pillBg.setCornerRadius(dp(14));
        pillBg.setStroke(dp(1), border);
        pillTabs.setBackground(pillBg);

        btnLobby = new TextView(context);
        btnLobby.setText("GAME LOBBY");
        btnLobby.setTextSize(10.5f);
        btnLobby.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        btnLobby.setPadding(dp(14), dp(6), dp(14), dp(6));
        btnLobby.setGravity(Gravity.CENTER);
        btnLobby.setSingleLine(true);
        btnLobby.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click();
            selectTab(true);
        });
        pillTabs.addView(btnLobby);

        btnSuperBase = new TextView(context);
        btnSuperBase.setText("SUPER BASE");
        btnSuperBase.setTextSize(10.5f);
        btnSuperBase.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        btnSuperBase.setPadding(dp(14), dp(6), dp(14), dp(6));
        btnSuperBase.setGravity(Gravity.CENTER);
        btnSuperBase.setSingleLine(true);
        btnSuperBase.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click();
            selectTab(false);
        });
        pillTabs.addView(btnSuperBase);
        dock.addView(pillTabs);

        // Divider
        View div = new View(context);
        div.setBackgroundColor(border);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(dp(1), dp(20));
        divLp.leftMargin = dp(10);
        divLp.rightMargin = dp(10);
        dock.addView(div, divLp);

        // 2. Three Essential One-Tap Quick Pills (DND, EQ, DPI)
        pillDnd = buildQuickPill(context, "⊘ DND", isShieldActive);
        pillDnd.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click();
            isShieldActive = !isShieldActive;
            styleQuickPill(pillDnd, isShieldActive);
            if (listener != null) listener.onToggleShieldNotification();
        });
        dock.addView(pillDnd, quickPillLp(6));

        pillEq = buildQuickPill(context, "ılı EQ", false);
        pillEq.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click();
            if (listener != null) listener.onOpenAudioEq();
        });
        dock.addView(pillEq, quickPillLp(6));

        pillDpi = buildQuickPill(context, "▣ DPI", false);
        pillDpi.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click();
            if (listener != null) listener.onToggleTabletFov();
        });
        dock.addView(pillDpi, quickPillLp(0));

        updateTabStyles();

        hsv.addView(dock, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams hsvLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL);
        addView(hsv, hsvLp);
    }

    private TextView buildQuickPill(Context ctx, String text, boolean active) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(10f);
        tv.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        tv.setPadding(dp(10), dp(6), dp(10), dp(6));
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        styleQuickPill(tv, active);
        return tv;
    }

    private void styleQuickPill(TextView tv, boolean active) {
        if (tv == null) return;
        Context ctx = getContext();
        int accent = ThemeManager.getAccentColor(ctx);
        int cardBg = ThemeManager.getCardBackgroundColor(ctx);
        int border = ThemeManager.getCardBorderColor(ctx);
        int textPrimary = ThemeManager.getTextPrimary(ctx);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        if (active) {
            bg.setColor(Color.argb(46, Color.red(accent), Color.green(accent), Color.blue(accent)));
            bg.setStroke(dp(1.2f), accent);
            tv.setTextColor(accent);
        } else {
            bg.setColor(cardBg);
            bg.setStroke(dp(1), border);
            tv.setTextColor(textPrimary);
        }
        tv.setBackground(bg);
    }

    private LinearLayout.LayoutParams quickPillLp(int rightMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(rightMarginDp);
        return lp;
    }

    public void setViewMode(boolean isCarousel) {
        this.isCarouselMode = isCarousel;
    }

    public void setOnActionListener(OnBottomBarActionListener listener) {
        this.listener = listener;
    }

    public void selectTab(boolean isLobby) {
        if (isLobbySelected == isLobby) return;
        isLobbySelected = isLobby;
        updateTabStyles();
        if (listener != null) {
            listener.onTabSelected(isLobbySelected);
        }
    }

    public void setCoolingFanActive(boolean active) {
        // Preserved for API compatibility
    }

    public void setShieldActive(boolean active) {
        this.isShieldActive = active;
        styleQuickPill(pillDnd, active);
    }

    private void updateTabStyles() {
        styleTabButton(btnLobby, isLobbySelected);
        styleTabButton(btnSuperBase, !isLobbySelected);
    }

    private void styleTabButton(TextView btn, boolean active) {
        if (btn == null) return;
        Context ctx = getContext();
        int accent = ThemeManager.getAccentColor(ctx);
        int onAccent = ThemeManager.getOnAccentTextColor(ctx);
        int textSecondary = ThemeManager.getTextSecondary(ctx);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(11));
        if (active) {
            bg.setColor(accent);
            btn.setTextColor(onAccent);
        } else {
            bg.setColor(Color.TRANSPARENT);
            btn.setTextColor(textSecondary);
        }
        btn.setBackground(bg);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
