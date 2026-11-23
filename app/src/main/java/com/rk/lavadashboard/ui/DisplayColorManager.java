package com.rk.lavadashboard.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;

/**
 * Manages Display Color Profiles & Saturation.
 * Preserves user's natural display color and does NOT pre-select or force saturation.
 */
public class DisplayColorManager {
    public static final String PREFS = "lava_display_prefs";
    public static final String KEY_COLOR_MODE = "user_display_color_mode";

    public static final int COLOR_NATURAL_SRGB = 0;
    public static final int COLOR_BOOSTED = 1;
    public static final int COLOR_VIVID_P3 = 2;
    public static final int COLOR_SYSTEM_DEFAULT = -1;

    public static int getSavedColorMode(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_COLOR_MODE, COLOR_NATURAL_SRGB);
    }

    public static int getCurrentSystemColorMode(Context context) {
        try {
            return Settings.System.getInt(context.getContentResolver(), "display_color_mode", 0);
        } catch (Throwable t) {
            return 0;
        }
    }

    public static void applyColorMode(Context context, int mode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_COLOR_MODE, mode)
                .apply();

        PrivilegeManager pm = PrivilegeManager.getInstance(context);
        if (mode == COLOR_SYSTEM_DEFAULT) {
            pm.executeShellCommand("settings delete system display_color_mode");
            Toast.makeText(context, "Display Color: Reset to System Default", Toast.LENGTH_SHORT).show();
        } else {
            pm.executeShellCommand("settings put system display_color_mode " + mode);
            try {
                Settings.System.putInt(context.getContentResolver(), "display_color_mode", mode);
            } catch (Throwable ignored) {}
            Toast.makeText(context, "Display Color Applied: " + getColorModeName(mode), Toast.LENGTH_SHORT).show();
        }
    }

    public static String getColorModeName(int mode) {
        switch (mode) {
            case COLOR_NATURAL_SRGB: return "Natural (sRGB Standard True Color)";
            case COLOR_BOOSTED: return "Boosted (Slight Saturation)";
            case COLOR_VIVID_P3: return "Vivid (DCI-P3 Wide Gamut)";
            case COLOR_SYSTEM_DEFAULT:
            default: return "System Factory Default";
        }
    }

    public static void showDisplayColorDialog(final Context context, final Runnable onColorChanged) {
        if (context == null) return;
        final Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        int surface = ThemeManager.getSurfaceColor(context);
        int cardBg = ThemeManager.getCardBackgroundColor(context);
        int border = ThemeManager.getCardBorderColor(context);
        int accent = ThemeManager.getAccentColor(context);
        int textPrimary = ThemeManager.getTextPrimary(context);
        int textSecondary = ThemeManager.getTextSecondary(context);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(context, 20), dp(context, 16), dp(context, 20), dp(context, 20));

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(context, 14));
        bg.setColor(surface);
        bg.setStroke(dp(context, 1.5f), accent);
        root.setBackground(bg);

        // Header
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(context, 12));

        TextView tvTitle = new TextView(context);
        tvTitle.setText("DISPLAY COLOR CALIBRATION");
        tvTitle.setTextColor(textPrimary);
        tvTitle.setTextSize(13.5f);
        tvTitle.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        header.addView(tvTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView btnClose = new TextView(context);
        btnClose.setText("✕");
        btnClose.setTextColor(accent);
        btnClose.setTextSize(16f);
        btnClose.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        btnClose.setPadding(dp(context, 8), dp(context, 2), dp(context, 4), dp(context, 2));
        btnClose.setOnClickListener(v -> dialog.dismiss());
        header.addView(btnClose);
        root.addView(header);

        int currentMode = getCurrentSystemColorMode(context);
        TextView tvCurrent = new TextView(context);
        tvCurrent.setText("ACTIVE: " + getColorModeName(currentMode));
        tvCurrent.setTextColor(accent);
        tvCurrent.setTextSize(11f);
        tvCurrent.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        tvCurrent.setPadding(0, 0, 0, dp(context, 14));
        root.addView(tvCurrent);

        int[] modes = new int[]{
                COLOR_NATURAL_SRGB,
                COLOR_BOOSTED,
                COLOR_VIVID_P3,
                COLOR_SYSTEM_DEFAULT
        };
        String[] labels = new String[]{
                "Natural True Color (sRGB)",
                "Boosted Color",
                "Vivid High-Dynamic (DCI-P3)",
                "Restore System Factory Setting"
        };
        String[] descs = new String[]{
                "Authentic natural tones without artificial over-saturation. Recommended for balanced viewing.",
                "Slightly heightened vibrance for richer game scenery.",
                "Maximum color gamut and saturated neon pop.",
                "Hands off display settings and honors the phone's native Display Settings."
        };

        for (int i = 0; i < modes.length; i++) {
            final int m = modes[i];
            boolean selected = (m == currentMode);

            LinearLayout item = new LinearLayout(context);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));

            GradientDrawable iBg = new GradientDrawable();
            iBg.setShape(GradientDrawable.RECTANGLE);
            iBg.setCornerRadius(dp(context, 8));
            int selBg = Color.argb(48, Color.red(accent), Color.green(accent), Color.blue(accent));
            iBg.setColor(selected ? selBg : cardBg);
            iBg.setStroke(dp(context, 1), selected ? accent : border);
            item.setBackground(iBg);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.setMargins(0, 0, 0, dp(context, 8));
            item.setLayoutParams(lp);

            TextView tvL = new TextView(context);
            tvL.setText(labels[i]);
            tvL.setTextColor(selected ? accent : textPrimary);
            tvL.setTextSize(12f);
            tvL.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
            item.addView(tvL);

            TextView tvD = new TextView(context);
            tvD.setText(descs[i]);
            tvD.setTextColor(textSecondary);
            tvD.setTextSize(10f);
            tvD.setPadding(0, dp(context, 2), 0, 0);
            item.addView(tvD);

            item.setOnClickListener(v -> {
                applyColorMode(context, m);
                dialog.dismiss();
                if (onColorChanged != null) {
                    onColorChanged.run();
                }
            });

            root.addView(item);
        }

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(root);
        dialog.setContentView(scroll);

        if (dialog.getWindow() != null) {
            if (!(context instanceof Activity)) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    dialog.getWindow().setType(android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
                } else {
                    dialog.getWindow().setType(android.view.WindowManager.LayoutParams.TYPE_SYSTEM_ALERT);
                }
            }
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    Math.min(dp(context, 480), context.getResources().getDisplayMetrics().widthPixels - dp(context, 32)),
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }
        try {
            dialog.show();
        } catch (Throwable ignored) {}
    }

    private static int dp(Context ctx, float val) {
        return Math.round(val * ctx.getResources().getDisplayMetrics().density);
    }
}
