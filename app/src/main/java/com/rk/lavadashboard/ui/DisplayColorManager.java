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

    public static void showDisplayColorDialog(final Activity activity, final Runnable onColorChanged) {
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(activity, 20), dp(activity, 16), dp(activity, 20), dp(activity, 20));

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(activity, 14));
        bg.setColor(0xFA0B0E14);
        bg.setStroke(dp(activity, 1.5f), 0xFF00E5FF);
        root.setBackground(bg);

        // Header
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(activity, 12));

        TextView tvTitle = new TextView(activity);
        tvTitle.setText("DISPLAY COLOR CALIBRATION");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(13.5f);
        tvTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        header.addView(tvTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView btnClose = new TextView(activity);
        btnClose.setText("X");
        btnClose.setTextColor(0xFFFF5252);
        btnClose.setTextSize(18f);
        btnClose.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        btnClose.setPadding(dp(activity, 8), dp(activity, 2), dp(activity, 4), dp(activity, 2));
        btnClose.setOnClickListener(v -> dialog.dismiss());
        header.addView(btnClose);
        root.addView(header);

        int currentMode = getCurrentSystemColorMode(activity);
        TextView tvCurrent = new TextView(activity);
        tvCurrent.setText("ACTIVE: " + getColorModeName(currentMode));
        tvCurrent.setTextColor(0xFF00E676);
        tvCurrent.setTextSize(11f);
        tvCurrent.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvCurrent.setPadding(0, 0, 0, dp(activity, 14));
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

            LinearLayout item = new LinearLayout(activity);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));

            GradientDrawable iBg = new GradientDrawable();
            iBg.setShape(GradientDrawable.RECTANGLE);
            iBg.setCornerRadius(dp(activity, 8));
            iBg.setColor(selected ? 0x3300E5FF : 0x22121722);
            iBg.setStroke(dp(activity, 1), selected ? 0xFF00E5FF : 0x442A364F);
            item.setBackground(iBg);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.setMargins(0, 0, 0, dp(activity, 8));
            item.setLayoutParams(lp);

            TextView tvL = new TextView(activity);
            tvL.setText(labels[i]);
            tvL.setTextColor(selected ? 0xFF00E5FF : Color.WHITE);
            tvL.setTextSize(12f);
            tvL.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            item.addView(tvL);

            TextView tvD = new TextView(activity);
            tvD.setText(descs[i]);
            tvD.setTextColor(0xFF90A4AE);
            tvD.setTextSize(10f);
            tvD.setPadding(0, dp(activity, 2), 0, 0);
            item.addView(tvD);

            item.setOnClickListener(v -> {
                applyColorMode(activity, m);
                dialog.dismiss();
                if (onColorChanged != null) {
                    onColorChanged.run();
                }
            });

            root.addView(item);
        }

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
