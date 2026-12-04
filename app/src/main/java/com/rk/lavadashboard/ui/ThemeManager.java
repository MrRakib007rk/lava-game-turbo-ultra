package com.rk.lavadashboard.ui;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import com.rk.lavadashboard.haptics.HapticEngine;

/**
 * Unified theme, Live RGB Spectrum, and Typography Engine for Game Turbo Ultra.
 * Supported Themes:
 *  - THEME_ESPORTS_RED  (0): Obsidian carbon + high-contrast esports crimson
 *  - THEME_SYSTEM_LIGHT (1): Clean daylight surface + cobalt accent
 *  - THEME_SYSTEM_DARK  (2): Native dark slate + Material You dynamic accent (API 31+)
 *  - THEME_RGB          (3): Pure AMOLED black + live cycling HSV multicolor spectrum
 */
public final class ThemeManager {

    public static final String PREFS = "lava_theme_prefs";
    public static final String KEY_THEME_MODE = "active_theme_mode";
    public static final String KEY_FONT_MODE = "active_font_mode";
    public static final String KEY_RGB_SPEED = "rgb_cycle_speed";

    // Primary 4-Theme Constants
    public static final int THEME_ESPORTS_RED = 0;
    public static final int THEME_SYSTEM_LIGHT = 1;
    public static final int THEME_SYSTEM_DARK = 2;
    public static final int THEME_RGB = 3;
    public static final int THEME_CARBON_FIBRE = 7;

    public static final int CARBON_ACCENT = 0xFFFF4D5D;
    private static final int CARBON_TEXT = 0xFFFF9AA4;
    private static final int CARBON_ON_ACCENT = 0xFF280509;

    // Built-In Android Typography Constants
    public static final int FONT_SYSTEM = 0;
    public static final int FONT_CONDENSED = 1;
    public static final int FONT_MONO = 2;
    public static final int FONT_SERIF = 3;

    // RGB Speed Constants (milliseconds per full 360-degree hue cycle)
    public static final int RGB_SPEED_SLOW = 7000;
    public static final int RGB_SPEED_NORMAL = 4200;
    public static final int RGB_SPEED_FAST = 2200;

    private ThemeManager() {}

    // -------------------------------------------------------------------------
    // Theme Persistence & Normalization
    // -------------------------------------------------------------------------

    public static int getActiveTheme(Context context) {
        if (context == null) return THEME_ESPORTS_RED;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int saved = prefs.getInt(KEY_THEME_MODE, THEME_ESPORTS_RED);
        if (saved == THEME_RGB && !com.rk.lavadashboard.billing.EntitlementManager.isProOrTrialActive(context)) {
            return THEME_ESPORTS_RED;
        }
        if (saved == THEME_CARBON_FIBRE) return saved;
        // Preserve the legacy theme mapping.
        if (saved < 0 || saved > THEME_RGB) {
            if (saved == 5) return THEME_RGB;
            return THEME_ESPORTS_RED;
        }
        return saved;
    }

    public static void setActiveTheme(Context context, int themeMode) {
        int clamped = (themeMode == THEME_CARBON_FIBRE
                || (themeMode >= THEME_ESPORTS_RED && themeMode <= THEME_RGB))
                ? themeMode : THEME_ESPORTS_RED;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_THEME_MODE, clamped)
                .apply();
    }

    public static boolean isLightTheme(Context context) {
        return getActiveTheme(context) == THEME_SYSTEM_LIGHT;
    }

    public static boolean isRgbTheme(Context context) {
        return getActiveTheme(context) == THEME_RGB;
    }

    public static boolean isCarbonFibreTheme(Context context) {
        return getActiveTheme(context) == THEME_CARBON_FIBRE;
    }

    public static String getThemeName(int themeMode) {
        switch (themeMode) {
            case THEME_SYSTEM_LIGHT: return "System Light";
            case THEME_SYSTEM_DARK:  return "System Dark";
            case THEME_RGB:          return "RGB Spectrum";
            case THEME_CARBON_FIBRE: return "Carbon Fibre";
            case THEME_ESPORTS_RED:
            default:                 return "Esports Red";
        }
    }

    public static String getThemeSubtitle(int themeMode) {
        switch (themeMode) {
            case THEME_SYSTEM_LIGHT: return "Crisp daylight surfaces & high contrast";
            case THEME_SYSTEM_DARK:  return "Native dark slate with Material You accent";
            case THEME_RGB:          return "AMOLED black with live cycling RGB";
            case THEME_CARBON_FIBRE: return "Dark graphite surfaces with red typography";
            case THEME_ESPORTS_RED:
            default:                 return "Signature carbon obsidian & crimson flame";
        }
    }

    // -------------------------------------------------------------------------
    // Typography Persistence & Resolution
    // -------------------------------------------------------------------------

    public static int getFontMode(Context context) {
        if (context == null) return FONT_SYSTEM;
        int mode = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(KEY_FONT_MODE, FONT_SYSTEM);
        return (mode >= FONT_SYSTEM && mode <= FONT_SERIF) ? mode : FONT_SYSTEM;
    }

    public static void setFontMode(Context context, int fontMode) {
        int clamped = (fontMode >= FONT_SYSTEM && fontMode <= FONT_SERIF) ? fontMode : FONT_SYSTEM;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_FONT_MODE, clamped)
                .apply();
    }

    public static String getFontName(int fontMode) {
        switch (fontMode) {
            case FONT_CONDENSED: return "Condensed";
            case FONT_MONO:      return "Monospace";
            case FONT_SERIF:     return "Serif";
            case FONT_SYSTEM:
            default:             return "System";
        }
    }

    public static Typeface getTypeface(Context context, int style) {
        int mode = getFontMode(context);
        switch (mode) {
            case FONT_CONDENSED:
                return Typeface.create("sans-serif-condensed", style);
            case FONT_MONO:
                return Typeface.create(Typeface.MONOSPACE, style);
            case FONT_SERIF:
                return Typeface.create(Typeface.SERIF, style);
            case FONT_SYSTEM:
            default:
                return Typeface.create(Typeface.SANS_SERIF, style);
        }
    }

    // -------------------------------------------------------------------------
    // RGB Spectrum Speed & Live Color Computation
    // -------------------------------------------------------------------------

    public static int getRgbCycleDurationMs(Context context) {
        if (context == null) return RGB_SPEED_NORMAL;
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(KEY_RGB_SPEED, RGB_SPEED_NORMAL);
    }

    public static void setRgbCycleDurationMs(Context context, int durationMs) {
        int safe = Math.max(1200, Math.min(12000, durationMs));
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_RGB_SPEED, safe)
                .apply();
    }

    public static int getRgbSpectrumColor(float hue) {
        float h = ((hue % 360f) + 360f) % 360f;
        return Color.HSVToColor(new float[]{h, 0.90f, 1.0f});
    }

    public static int[] getRgbGradientColors(float hue) {
        return new int[]{
                getRgbSpectrumColor(hue),
                getRgbSpectrumColor(hue + 95f),
                getRgbSpectrumColor(hue + 200f)
        };
    }

    public static ValueAnimator createRgbHueAnimator(Context context, ValueAnimator.AnimatorUpdateListener listener) {
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 360f);
        animator.setDuration(getRgbCycleDurationMs(context));
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setRepeatMode(ValueAnimator.RESTART);
        animator.setInterpolator(new LinearInterpolator());
        if (listener != null) {
            animator.addUpdateListener(listener);
        }
        return animator;
    }

    // -------------------------------------------------------------------------
    // Core Color Tokens (Single Source of Truth for Views & Compose)
    // -------------------------------------------------------------------------

    public static int getBackgroundColor(Context context) {
        switch (getActiveTheme(context)) {
            case THEME_SYSTEM_LIGHT: return 0xFFF2F5FA;
            case THEME_SYSTEM_DARK:  return 0xFF0D1117;
            case THEME_RGB:          return 0xFF04050A;
            case THEME_CARBON_FIBRE: return 0xFF0E0D10;
            case THEME_ESPORTS_RED:
            default:                 return 0xFF07080D;
        }
    }

    public static int getSurfaceColor(Context context) {
        switch (getActiveTheme(context)) {
            case THEME_SYSTEM_LIGHT: return 0xFFFFFFFF;
            case THEME_SYSTEM_DARK:  return 0xFF151B23;
            case THEME_RGB:          return 0xFF0C0F18;
            case THEME_CARBON_FIBRE: return 0xFF171418;
            case THEME_ESPORTS_RED:
            default:                 return 0xFF11131C;
        }
    }

    public static int getCardBackgroundColor(Context context) {
        switch (getActiveTheme(context)) {
            case THEME_SYSTEM_LIGHT: return 0xFFFFFFFF;
            case THEME_SYSTEM_DARK:  return 0xFF1B222C;
            case THEME_RGB:          return 0xFF121624;
            case THEME_CARBON_FIBRE: return 0xFF201B20;
            case THEME_ESPORTS_RED:
            default:                 return 0xFF151822;
        }
    }

    public static int getCardBorderColor(Context context) {
        switch (getActiveTheme(context)) {
            case THEME_SYSTEM_LIGHT: return 0xFFD5DDE8;
            case THEME_SYSTEM_DARK:  return 0xFF2D3644;
            case THEME_RGB:          return 0xFF2A314A;
            case THEME_CARBON_FIBRE: return 0xFF65303C;
            case THEME_ESPORTS_RED:
            default:                 return 0xFF2C1E26;
        }
    }

    public static int getAccentColor(Context context) {
        switch (getActiveTheme(context)) {
            case THEME_SYSTEM_LIGHT:
                return 0xFF1A56DB;
            case THEME_SYSTEM_DARK:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && context != null) {
                    try {
                        return context.getColor(android.R.color.system_accent1_400);
                    } catch (Throwable ignored) {}
                }
                return 0xFF58A6FF;
            case THEME_RGB:
                // Static anchor for non-animated surfaces; animated elements use getDynamicThemeAccent()
                return 0xFF00E5FF;
            case THEME_CARBON_FIBRE:
                return CARBON_ACCENT;
            case THEME_ESPORTS_RED:
            default:
                return 0xFFFF1744;
        }
    }

    public static int getAccentSecondary(Context context) {
        switch (getActiveTheme(context)) {
            case THEME_SYSTEM_LIGHT:
                return 0xFF3B82F6;
            case THEME_SYSTEM_DARK:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && context != null) {
                    try {
                        return context.getColor(android.R.color.system_accent2_400);
                    } catch (Throwable ignored) {}
                }
                return 0xFF79C0FF;
            case THEME_RGB:
                return 0xFFFF2E93;
            case THEME_CARBON_FIBRE:
                return CARBON_TEXT;
            case THEME_ESPORTS_RED:
            default:
                return 0xFFFF5252;
        }
    }

    public static int getDynamicThemeAccent(Context context, float hueCycle) {
        if (isRgbTheme(context)) {
            return getRgbSpectrumColor(hueCycle);
        }
        return getAccentColor(context);
    }

    public static int getDynamicThemeSecondary(Context context, float hueCycle) {
        if (isRgbTheme(context)) {
            return getRgbSpectrumColor(hueCycle + 120f);
        }
        return getAccentSecondary(context);
    }

    public static int getTextPrimary(Context context) {
        if (isCarbonFibreTheme(context)) return CARBON_ACCENT;
        return isLightTheme(context) ? 0xFF0F172A : 0xFFF4F6FA;
    }

    public static int getTextSecondary(Context context) {
        if (isCarbonFibreTheme(context)) return CARBON_TEXT;
        return isLightTheme(context) ? 0xFF475569 : 0xFF94A3B8;
    }

    public static int getOnAccentTextColor(Context context) {
        if (isCarbonFibreTheme(context)) return CARBON_ON_ACCENT;
        return isRgbTheme(context) ? 0xFF04050A : 0xFFFFFFFF;
    }

    /**
     * Synchronizes system status/navigation bar colors and icon contrast with the active theme.
     */
    public static void applySystemBars(Activity activity) {
        if (activity == null || activity.getWindow() == null) return;
        Window window = activity.getWindow();
        int bg = getBackgroundColor(activity);
        boolean light = isLightTheme(activity);
        window.setStatusBarColor(bg);
        window.setNavigationBarColor(bg);
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(window, window.getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(light);
            controller.setAppearanceLightNavigationBars(light);
        }
    }

    // -------------------------------------------------------------------------
    // Landscape-Safe 2x2 Theme Selection Modal (No Vertical Clipping)
    // -------------------------------------------------------------------------

    public static void showThemeSelectionDialog(Context context, Runnable onThemeChanged) {
        if (context == null) return;
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        int activeTheme = getActiveTheme(context);
        int bg = getSurfaceColor(context);
        int accent = getAccentColor(context);
        int textPrimary = getTextPrimary(context);
        int textSecondary = getTextSecondary(context);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(context, 20), dp(context, 16), dp(context, 20), dp(context, 16));

        GradientDrawable rootBg = new GradientDrawable();
        rootBg.setColor(bg);
        rootBg.setCornerRadius(dp(context, 18));
        rootBg.setStroke(dp(context, 1.5f), accent);
        root.setBackground(rootBg);

        // Header Row
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(context);
        title.setText("APP THEME & PALETTE");
        title.setTextSize(15);
        title.setTypeface(getTypeface(context, Typeface.BOLD));
        title.setTextColor(textPrimary);
        title.setLetterSpacing(0.08f);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = new TextView(context);
        closeBtn.setText("✕");
        closeBtn.setTextSize(16);
        closeBtn.setTypeface(getTypeface(context, Typeface.BOLD));
        closeBtn.setTextColor(accent);
        closeBtn.setPadding(dp(context, 10), dp(context, 4), dp(context, 6), dp(context, 4));
        closeBtn.setOnClickListener(v -> {
            HapticEngine.getInstance(context).click();
            dialog.dismiss();
        });
        header.addView(closeBtn);
        root.addView(header);

        TextView activeLabel = new TextView(context);
        activeLabel.setText("Active: " + getThemeName(activeTheme));
        activeLabel.setTextSize(12);
        activeLabel.setTypeface(getTypeface(context, Typeface.NORMAL));
        activeLabel.setTextColor(accent);
        activeLabel.setPadding(0, dp(context, 2), 0, dp(context, 12));
        root.addView(activeLabel);

        // 2x2 Landscape Grid (Fits comfortably in horizontal screens with zero clipping)
        int[][] gridThemes = {
                {THEME_ESPORTS_RED, THEME_SYSTEM_LIGHT},
                {THEME_SYSTEM_DARK, THEME_RGB},
                {THEME_CARBON_FIBRE}
        };

        for (int row = 0; row < gridThemes.length; row++) {
            LinearLayout rowLayout = new LinearLayout(context);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.bottomMargin = row < gridThemes.length - 1 ? dp(context, 10) : 0;

            for (int col = 0; col < gridThemes[row].length; col++) {
                final int themeId = gridThemes[row][col];
                View tile = buildThemeTile(context, themeId, themeId == activeTheme, textPrimary, textSecondary, () -> {
                    HapticEngine.getInstance(context).click();
                    if (themeId == THEME_RGB && !com.rk.lavadashboard.billing.EntitlementManager.isProOrTrialActive(context)) {
                        android.widget.Toast.makeText(context,
                                "30-day Pro trial expired -- unlock Pro for Live RGB theme",
                                android.widget.Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                        com.rk.lavadashboard.billing.EntitlementManager.openUnlockScreen(context);
                        return;
                    }
                    setActiveTheme(context, themeId);
                    dialog.dismiss();
                    if (onThemeChanged != null) onThemeChanged.run();
                });
                LinearLayout.LayoutParams tileLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (col == 0 && gridThemes[row].length > 1) tileLp.rightMargin = dp(context, 10);
                rowLayout.addView(tile, tileLp);
            }
            root.addView(rowLayout, rowLp);
        }

        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(root);
        dialog.setContentView(scroll);

        if (dialog.getWindow() != null) {
            if (!(context instanceof android.app.Activity)) {
                dialog.getWindow().setType(android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O
                        ? android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : android.view.WindowManager.LayoutParams.TYPE_SYSTEM_ALERT);
            }
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = context.getResources().getDisplayMetrics().widthPixels;
            int modalW = Math.min((int) (screenW * 0.72f), dp(context, 560));
            dialog.getWindow().setLayout(modalW, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        // Gemini-style spring entrance
        root.setScaleX(0.92f);
        root.setScaleY(0.92f);
        root.setAlpha(0f);
        try {
            dialog.show();
        } catch (Throwable ignored) {}

        root.animate().alpha(1f).setDuration(180).start();
        SpringAnimation sx = new SpringAnimation(root, DynamicAnimation.SCALE_X, 1f);
        sx.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY).setStiffness(SpringForce.STIFFNESS_MEDIUM);
        sx.start();
        SpringAnimation sy = new SpringAnimation(root, DynamicAnimation.SCALE_Y, 1f);
        sy.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY).setStiffness(SpringForce.STIFFNESS_MEDIUM);
        sy.start();
    }

    private static View buildThemeTile(
            Context context,
            int themeId,
            boolean isSelected,
            int textPrimary,
            int textSecondary,
            Runnable onClick
    ) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(context, 12), dp(context, 12), dp(context, 12), dp(context, 12));

        int previewAccent = getPreviewAccent(themeId);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(getCardBackgroundColor(context));
        cardBg.setCornerRadius(dp(context, 12));
        cardBg.setStroke(dp(context, isSelected ? 2f : 1f),
                isSelected ? previewAccent : getCardBorderColor(context));
        card.setBackground(cardBg);

        // Swatch dot (multicolor gradient for RGB)
        View swatch = new View(context);
        GradientDrawable swatchBg;
        if (themeId == THEME_RGB) {
            swatchBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFFFF1744, 0xFF00E5FF, 0xFF00E676, 0xFFD500F9});
        } else {
            swatchBg = new GradientDrawable();
            swatchBg.setColor(previewAccent);
        }
        swatchBg.setShape(GradientDrawable.OVAL);
        swatch.setBackground(swatchBg);
        LinearLayout.LayoutParams swatchLp = new LinearLayout.LayoutParams(dp(context, 18), dp(context, 18));
        swatchLp.rightMargin = dp(context, 10);
        card.addView(swatch, swatchLp);

        LinearLayout textCol = new LinearLayout(context);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView name = new TextView(context);
        name.setText(getThemeName(themeId));
        name.setTextSize(13);
        name.setTypeface(getTypeface(context, Typeface.BOLD));
        name.setTextColor(isSelected ? previewAccent : textPrimary);
        name.setSingleLine(true);
        textCol.addView(name);

        TextView desc = new TextView(context);
        desc.setText(getThemeSubtitle(themeId));
        desc.setTextSize(10.5f);
        desc.setTypeface(getTypeface(context, Typeface.NORMAL));
        desc.setTextColor(textSecondary);
        desc.setMaxLines(2);
        textCol.addView(desc);

        card.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.setOnClickListener(v -> onClick.run());
        return card;
    }

    private static int getPreviewAccent(int themeId) {
        switch (themeId) {
            case THEME_SYSTEM_LIGHT: return 0xFF1A56DB;
            case THEME_SYSTEM_DARK:  return 0xFF58A6FF;
            case THEME_RGB:          return 0xFF00E5FF;
            case THEME_CARBON_FIBRE: return CARBON_ACCENT;
            case THEME_ESPORTS_RED:
            default:                 return 0xFFFF1744;
        }
    }

    private static int dp(Context context, float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }
}
