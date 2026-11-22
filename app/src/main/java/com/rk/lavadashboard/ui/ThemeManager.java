package com.rk.lavadashboard.ui;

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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Adaptive UI & Theme Management Engine for Lava Game Turbo Ultra.
 * Supports:
 *  - THEME_AMOLED_DARK: Pure 0-nit pitch-black #000000 background for AMOLED displays
 *  - THEME_SYSTEM_LIGHT: Android system clean daylight theme
 *  - THEME_ADAPTIVE_SYSTEM: Material You dynamic wallpaper extracted palette
 *  - THEME_VIBRANT_RED: Esports high-octane flame red
 *  - THEME_VIBRANT_GREEN: Razer/Matrix laser gaming green
 *  - THEME_CYBER_RGB: Electric cyber cyan RGB
 *  - THEME_CYBER_PURPLE: Ultra violet cyberpunk neon
 */
public class ThemeManager {
    public static final String PREFS = "lava_theme_prefs";
    public static final String KEY_THEME_MODE = "active_theme_mode";

    public static final int THEME_AMOLED_DARK = 0;
    public static final int THEME_SYSTEM_LIGHT = 1;
    public static final int THEME_ADAPTIVE_SYSTEM = 2;
    public static final int THEME_VIBRANT_RED = 3;
    public static final int THEME_VIBRANT_GREEN = 4;
    public static final int THEME_CYBER_RGB = 5;
    public static final int THEME_CYBER_PURPLE = 6;

    public static int getActiveTheme(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_THEME_MODE, THEME_AMOLED_DARK);
    }

    public static void setActiveTheme(Context context, int themeMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_THEME_MODE, themeMode)
                .apply();
    }

    public static boolean isDynamicColorSupported() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
    }

    public static int getAccentColor(Context context) {
        int theme = getActiveTheme(context);
        switch (theme) {
            case THEME_ADAPTIVE_SYSTEM:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try {
                        return context.getColor(android.R.color.system_accent1_500);
                    } catch (Throwable ignored) {}
                }
                return 0xFFFF3D00;
            case THEME_SYSTEM_LIGHT:
                return 0xFF00668B;
            case THEME_VIBRANT_RED:
                return 0xFFFF1744;
            case THEME_VIBRANT_GREEN:
                return 0xFF00E676;
            case THEME_CYBER_RGB:
                return 0xFF00E5FF;
            case THEME_CYBER_PURPLE:
                return 0xFFD500F9;
            case THEME_AMOLED_DARK:
            default:
                return 0xFFFF3D00;
        }
    }

    public static int getRgbSpectrumColor(float hue) {
        float h = ((hue % 360f) + 360f) % 360f;
        return Color.HSVToColor(new float[]{h, 0.85f, 1.0f});
    }

    public static int getDynamicThemeAccent(Context context, float hueCycle) {
        int theme = getActiveTheme(context);
        if (theme == THEME_CYBER_RGB) {
            return getRgbSpectrumColor(hueCycle);
        }
        return getAccentColor(context);
    }

    public static int getAccentSecondary(Context context) {
        int theme = getActiveTheme(context);
        switch (theme) {
            case THEME_ADAPTIVE_SYSTEM:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try {
                        return context.getColor(android.R.color.system_accent2_500);
                    } catch (Throwable ignored) {}
                }
                return 0xFFFF6E40;
            case THEME_SYSTEM_LIGHT:
                return 0xFF00838F;
            case THEME_VIBRANT_RED:
                return 0xFFFF5252;
            case THEME_VIBRANT_GREEN:
                return 0xFF76FF03;
            case THEME_CYBER_RGB:
                return 0xFF18FFFF;
            case THEME_CYBER_PURPLE:
                return 0xFFEA80FC;
            case THEME_AMOLED_DARK:
            default:
                return 0xFFFF6E40;
        }
    }

    public static int getBackgroundColor(Context context) {
        int theme = getActiveTheme(context);
        switch (theme) {
            case THEME_ADAPTIVE_SYSTEM:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try {
                        return context.getColor(android.R.color.system_neutral1_900);
                    } catch (Throwable ignored) {}
                }
                return 0xFF070A10;
            case THEME_SYSTEM_LIGHT:
                return 0xFFF8F9FA;
            case THEME_VIBRANT_RED:
                return 0xFF0A0304;
            case THEME_VIBRANT_GREEN:
                return 0xFF030A05;
            case THEME_CYBER_RGB:
                return 0xFF03080F;
            case THEME_CYBER_PURPLE:
                return 0xFF08030C;
            case THEME_AMOLED_DARK:
            default:
                return 0xFF000000; // Pure AMOLED Black
        }
    }

    public static int getCardBackgroundColor(Context context) {
        int theme = getActiveTheme(context);
        switch (theme) {
            case THEME_ADAPTIVE_SYSTEM:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try {
                        return (context.getColor(android.R.color.system_neutral1_800) & 0x00FFFFFF) | 0xF0000000;
                    } catch (Throwable ignored) {}
                }
                return 0xF00D111A;
            case THEME_SYSTEM_LIGHT:
                return 0xFFFFFFFF;
            case THEME_VIBRANT_RED:
                return 0xF0140709;
            case THEME_VIBRANT_GREEN:
                return 0xF006140A;
            case THEME_CYBER_RGB:
                return 0xF006111C;
            case THEME_CYBER_PURPLE:
                return 0xF0100617;
            case THEME_AMOLED_DARK:
            default:
                return 0xF00C0C0C; // Pure OLED dark card
        }
    }

    public static int getCardBorderColor(Context context) {
        int theme = getActiveTheme(context);
        switch (theme) {
            case THEME_ADAPTIVE_SYSTEM:
                return getAccentColor(context);
            case THEME_SYSTEM_LIGHT:
                return 0xFFE0E0E0;
            case THEME_VIBRANT_RED:
                return 0x88FF1744;
            case THEME_VIBRANT_GREEN:
                return 0x8800E676;
            case THEME_CYBER_RGB:
                return 0x8800E5FF;
            case THEME_CYBER_PURPLE:
                return 0x88D500F9;
            case THEME_AMOLED_DARK:
            default:
                return 0x66FF3D00;
        }
    }

    public static int getTextPrimary(Context context) {
        int theme = getActiveTheme(context);
        return (theme == THEME_SYSTEM_LIGHT) ? 0xFF1A1C1E : 0xFFFFFFFF;
    }

    public static int getTextSecondary(Context context) {
        int theme = getActiveTheme(context);
        return (theme == THEME_SYSTEM_LIGHT) ? 0xFF535F70 : 0xFF90A4AE;
    }

    public static String getThemeName(int theme) {
        switch (theme) {
            case THEME_AMOLED_DARK: return "AMOLED Pure Black (0-Nit Dark)";
            case THEME_SYSTEM_LIGHT: return "Android System Light";
            case THEME_ADAPTIVE_SYSTEM: return "Adaptive System (Material You)";
            case THEME_VIBRANT_RED: return "Vibrant Red (Esports Flame)";
            case THEME_VIBRANT_GREEN: return "Vibrant Green (Matrix Laser)";
            case THEME_CYBER_RGB: return "Cyber RGB (Electric Cyan)";
            case THEME_CYBER_PURPLE: return "Cyber Violet (Ultra Neon)";
            default: return "AMOLED Pure Black";
        }
    }

    public static void showThemeSelectionDialog(final Activity activity, final Runnable onThemeChanged) {
        if (activity == null || activity.isFinishing()) return;

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(activity, 18), dp(activity, 16), dp(activity, 18), dp(activity, 18));

        int currentTheme = getActiveTheme(activity);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(activity, 16));
        bg.setColor(getCardBackgroundColor(activity));
        bg.setStroke(dp(activity, 1.5f), getAccentColor(activity));
        root.setBackground(bg);

        // Header
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(activity, 10));

        TextView tvTitle = new TextView(activity);
        tvTitle.setText("SELECT APP THEME & PALETTE");
        tvTitle.setTextColor(getTextPrimary(activity));
        tvTitle.setTextSize(13f);
        tvTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        header.addView(tvTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView btnClose = new TextView(activity);
        btnClose.setText("X");
        btnClose.setTextColor(0xFFFF5252);
        btnClose.setTextSize(16f);
        btnClose.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        btnClose.setPadding(dp(activity, 8), dp(activity, 2), dp(activity, 4), dp(activity, 2));
        btnClose.setOnClickListener(v -> dialog.dismiss());
        header.addView(btnClose);
        root.addView(header);

        TextView tvCurrent = new TextView(activity);
        tvCurrent.setText("ACTIVE: " + getThemeName(currentTheme));
        tvCurrent.setTextColor(getAccentColor(activity));
        tvCurrent.setTextSize(10.5f);
        tvCurrent.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvCurrent.setPadding(0, 0, 0, dp(activity, 12));
        root.addView(tvCurrent);

        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);

        int[] themes = new int[]{
                THEME_AMOLED_DARK,
                THEME_SYSTEM_LIGHT,
                THEME_ADAPTIVE_SYSTEM,
                THEME_VIBRANT_RED,
                THEME_VIBRANT_GREEN,
                THEME_CYBER_RGB,
                THEME_CYBER_PURPLE
        };
        int[] swatches = new int[]{
                0xFFFF3D00,
                0xFF00668B,
                0xFF7C4DFF,
                0xFFFF1744,
                0xFF00E676,
                0xFF00E5FF,
                0xFFD500F9
        };
        String[] descs = new String[]{
                "Pure 0-nit pitch black for AMOLED panels with red neon accents.",
                "Android native daylight palette with crisp high contrast.",
                "Extracts real-time Material You dynamic colors from system wallpaper.",
                "High-octane esports flame red aesthetic.",
                "Laser matrix green gaming aesthetic.",
                "Electric cyber cyan RGB aesthetic.",
                "Ultra-violet futuristic neon cyberpunk aesthetic."
        };

        for (int i = 0; i < themes.length; i++) {
            final int t = themes[i];
            boolean selected = (t == currentTheme);

            LinearLayout item = new LinearLayout(activity);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));

            GradientDrawable iBg = new GradientDrawable();
            iBg.setShape(GradientDrawable.RECTANGLE);
            iBg.setCornerRadius(dp(activity, 10));
            iBg.setColor(selected ? 0x22FFFFFF : 0x0AFFFFFF);
            iBg.setStroke(dp(activity, 1), selected ? swatches[i] : 0x22888888);
            item.setBackground(iBg);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.setMargins(0, 0, 0, dp(activity, 8));
            item.setLayoutParams(lp);

            // Color Swatch Circle
            View swatch = new View(activity);
            GradientDrawable sBg = new GradientDrawable();
            sBg.setShape(GradientDrawable.OVAL);
            sBg.setColor(swatches[i]);
            swatch.setBackground(sBg);
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(dp(activity, 16), dp(activity, 16));
            sLp.setMargins(0, 0, dp(activity, 10), 0);
            item.addView(swatch, sLp);

            LinearLayout textCol = new LinearLayout(activity);
            textCol.setOrientation(LinearLayout.VERTICAL);

            TextView tvL = new TextView(activity);
            tvL.setText(getThemeName(t));
            tvL.setTextColor(selected ? swatches[i] : getTextPrimary(activity));
            tvL.setTextSize(11.5f);
            tvL.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            textCol.addView(tvL);

            TextView tvD = new TextView(activity);
            tvD.setText(descs[i]);
            tvD.setTextColor(getTextSecondary(activity));
            tvD.setTextSize(9.5f);
            tvD.setPadding(0, dp(activity, 2), 0, 0);
            textCol.addView(tvD);

            item.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

            item.setOnClickListener(v -> {
                setActiveTheme(activity, t);
                Toast.makeText(activity, "Theme Applied: " + getThemeName(t), Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                if (onThemeChanged != null) {
                    onThemeChanged.run();
                }
            });

            listContainer.addView(item);
        }

        scroll.addView(listContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 340)));

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    Math.min(dp(activity, 480), activity.getResources().getDisplayMetrics().widthPixels - dp(activity, 32)),
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }
        dialog.show();
    }

    private static int dp(Context ctx, float val) {
        return Math.round(val * ctx.getResources().getDisplayMetrics().density);
    }
}
