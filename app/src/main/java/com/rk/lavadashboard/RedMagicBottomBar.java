package com.rk.lavadashboard;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.rk.lavadashboard.haptics.HapticEngine;

/**
 * RedMagic Floating Bottom Action & Navigation Capsule Bar (Images 1 & 2).
 *
 * Provides:
 *  - Left action capsules: "Cooling fan" (Turbo), "Rainbow ribbon" (Esports Color Boost).
 *  - Center Dual-Pill tab switcher: "Game Lobby" vs "Super Base".
 *  - Right action capsules: "Shield Notification", "Block calls", "3D/Dial View", "Audio EQ".
 */
public class RedMagicBottomBar extends FrameLayout {

    public interface OnBottomBarActionListener {
        void onTabSelected(boolean isGameLobby); // true = Game Lobby, false = Super Base
        void onToggleCoolingFan();
        void onToggleRainbowRibbon();
        void onToggleShieldNotification();
        void onToggleBlockCalls();
        void onToggleViewMode(); // 3D Carousel vs Central Reactor Dial
        void onOpenAudioEq();
        void onToggleTabletFov();
        void onOpenThemeSelector();
        void onOpenDisplayColorSelector();
    }

    private OnBottomBarActionListener listener;

    private Button tabLobby;
    private Button tabSuperBase;

    private TextView btnCoolingFan;
    private TextView btnRainbowRibbon;
    private TextView btnShieldNotif;
    private TextView btnBlockCalls;
    private Button btnViewMode;

    private boolean isCoolingFanActive = true;
    private boolean isRainbowActive = false;
    private boolean isShieldActive = false;
    private boolean isBlockCallsActive = false;
    private boolean isCarouselMode = true;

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

        // Floating Capsule Background
        GradientDrawable capsuleBg = new GradientDrawable();
        capsuleBg.setColor(0xF00A0D15); // Stealth Obsidian Glass
        capsuleBg.setCornerRadius(dp(24));
        capsuleBg.setStroke(dp(1.5f), 0xFFFF3D00); // Lava Neon Flame Border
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

        tabLobby.setOnClickListener(v -> selectTab(true));
        tabSuperBase.setOnClickListener(v -> selectTab(false));

        tabPill.addView(tabLobby);
        tabPill.addView(tabSuperBase);
        topRow.addView(tabPill);

        // Mode switch icon button [::] (3D Carousel <-> Reactor Dial)
        btnViewMode = new Button(context);
        btnViewMode.setText("[::] 3D CAROUSEL");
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
        // Row 2: Horizontally Scrollable Quick Action Capsules (Image 1 & 2)
        // ---------------------------------------------------------------------
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);

        LinearLayout actionsRow = new LinearLayout(context);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionsRow.setGravity(Gravity.CENTER_VERTICAL);

        btnCoolingFan = createActionCapsule("Turbo Cool", isCoolingFanActive, 0xFFFF3D00);
        btnCoolingFan.setOnClickListener(v -> {
            HapticEngine.getInstance(getContext()).heavyClick();
            isCoolingFanActive = !isCoolingFanActive;
            updateCapsuleStyle(btnCoolingFan, "Turbo Cool", isCoolingFanActive, 0xFFFF3D00);
            if (listener != null) listener.onToggleCoolingFan();
        });

        btnRainbowRibbon = createActionCapsule("Display Color", false, 0xFF00E5FF);
        btnRainbowRibbon.setOnClickListener(v -> {
            HapticEngine.getInstance(getContext()).click();
            if (listener != null) listener.onOpenDisplayColorSelector();
        });

        btnShieldNotif = createActionCapsule("Game DND", isShieldActive, 0xFF00E676);
        btnShieldNotif.setOnClickListener(v -> {
            HapticEngine.getInstance(getContext()).click();
            isShieldActive = !isShieldActive;
            updateCapsuleStyle(btnShieldNotif, "Game DND", isShieldActive, 0xFF00E676);
            if (listener != null) listener.onToggleShieldNotification();
        });

        btnBlockCalls = createActionCapsule("Mute Calls", isBlockCallsActive, 0xFFFFB800);
        btnBlockCalls.setOnClickListener(v -> {
            HapticEngine.getInstance(getContext()).click();
            isBlockCallsActive = !isBlockCallsActive;
            updateCapsuleStyle(btnBlockCalls, "Mute Calls", isBlockCallsActive, 0xFFFFB800);
            if (listener != null) listener.onToggleBlockCalls();
        });

        TextView btnTabletFov = createActionCapsule("Gaming DPI", false, 0xFF80CBC4);
        btnTabletFov.setOnClickListener(v -> {
            HapticEngine.getInstance(getContext()).click();
            if (listener != null) listener.onToggleTabletFov();
        });

        TextView btnAudioEq = createActionCapsule("Footsteps EQ", false, 0xFFCE93D8);
        btnAudioEq.setOnClickListener(v -> {
            HapticEngine.getInstance(getContext()).click();
            if (listener != null) listener.onOpenAudioEq();
        });

        TextView btnTheme = createActionCapsule("App Theme", false, 0xFFFF8A80);
        btnTheme.setOnClickListener(v -> {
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

        addView(mainLayout);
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
        updateCapsuleStyle(btnCoolingFan, "Turbo Cool", isCoolingFanActive, 0xFFFF3D00);
    }

    public void setShieldActive(boolean active) {
        this.isShieldActive = active;
        updateCapsuleStyle(btnShieldNotif, "Game DND", isShieldActive, 0xFF00E676);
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
            bg.setColor(0xFFFF3D00);
        } else {
            bg.setColor(Color.TRANSPARENT);
        }
        btn.setBackground(bg);
    }

    private TextView createActionCapsule(String label, boolean active, int activeColor) {
        TextView tv = new TextView(getContext());
        tv.setText(label);
        tv.setTextSize(10f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setPadding(dp(10), dp(5), dp(10), dp(5));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(dp(3), 0, dp(3), 0);
        tv.setLayoutParams(lp);

        updateCapsuleStyle(tv, label, active, activeColor);
        return tv;
    }

    private void updateCapsuleStyle(TextView tv, String label, boolean active, int activeColor) {
        tv.setText(label);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        if (active) {
            bg.setColor(0x33000000 | (activeColor & 0x00FFFFFF));
            bg.setStroke(dp(1.5f), activeColor);
            tv.setTextColor(activeColor);
        } else {
            bg.setColor(0xDD121624);
            bg.setStroke(dp(1), 0xFF2A364F);
            tv.setTextColor(0xFF90A4AE);
        }
        tv.setBackground(bg);
    }

    private int dp(float val) {
        return (int) (val * getResources().getDisplayMetrics().density + 0.5f);
    }
}
