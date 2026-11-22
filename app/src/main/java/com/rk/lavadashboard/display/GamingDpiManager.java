package com.rk.lavadashboard.display;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;

/**
 * Manages Display DPI & In-Game Camera Field of View (FOV) scaling.
 * Offers selectable esports presets (480, 440, 400, 360, 320) and custom DPI adjustment.
 */
public class GamingDpiManager {
    public static final String PREFS_NAME = "lava_dpi_prefs";
    public static final String KEY_SELECTED_DPI = "gaming_selected_dpi";
    public static final int DEFAULT_DPI = 480;

    public static final int DPI_DEFAULT = 480;
    public static final int DPI_TACTICAL = 440;
    public static final int DPI_TABLET_FOV = 400;
    public static final int DPI_IPAD_VIEW = 360;
    public static final int DPI_CLAW_LAYOUT = 320;

    public static int getActiveDpi(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_SELECTED_DPI, DEFAULT_DPI);
    }

    public static void applyDpi(Context context, int targetDpi) {
        if (targetDpi < 280) targetDpi = 280;
        if (targetDpi > 600) targetDpi = 600;

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putInt(KEY_SELECTED_DPI, targetDpi)
                .apply();

        PrivilegeManager pm = PrivilegeManager.getInstance(context);
        if (targetDpi == DEFAULT_DPI) {
            pm.executeShellCommand("wm density reset");
            Toast.makeText(context, "Default 480 DPI Restored", Toast.LENGTH_SHORT).show();
        } else {
            pm.executeShellCommand("wm density " + targetDpi);
            Toast.makeText(context, "Gaming DPI Applied: " + targetDpi + " (" + getDpiDescription(targetDpi) + ")", Toast.LENGTH_SHORT).show();
        }
    }

    public static String getDpiDescription(int dpi) {
        switch (dpi) {
            case DPI_DEFAULT: return "Standard Native UI";
            case DPI_TACTICAL: return "Tactical Focus (Slight FOV)";
            case DPI_TABLET_FOV: return "Wide Tablet Camera FOV";
            case DPI_IPAD_VIEW: return "iPad Ultra-Wide FOV";
            case DPI_CLAW_LAYOUT: return "Claw Multi-Finger Layout";
            default: return "Custom FOV Curve";
        }
    }

    /**
     * Interactive Cyberpunk Dialog for Selecting and Tuning Gaming DPI.
     */
    public static void showDpiSelectionDialog(final Context context) {
        final Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(context, 20), dp(context, 16), dp(context, 20), dp(context, 20));

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(context, 14));
        bg.setColor(0xFA0B0E14);
        bg.setStroke(dp(context, 1.5f), 0xFF00E5FF);
        root.setBackground(bg);

        // Header Row
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(0, 0, 0, dp(context, 12));

        TextView tvTitle = new TextView(context);
        tvTitle.setText("GAMING DPI & CAMERA FOV");
        tvTitle.setTextColor(0xFFFFFFFF);
        tvTitle.setTextSize(13.5f);
        tvTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tvTitle.setLayoutParams(tLp);
        headerRow.addView(tvTitle);

        TextView btnClose = new TextView(context);
        btnClose.setText("X");
        btnClose.setTextColor(0xFFFF5252);
        btnClose.setTextSize(18f);
        btnClose.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        btnClose.setPadding(dp(context, 8), dp(context, 2), dp(context, 4), dp(context, 2));
        btnClose.setOnClickListener(v -> dialog.dismiss());
        headerRow.addView(btnClose);
        root.addView(headerRow);

        // Active Status
        int currentDpi = getActiveDpi(context);
        final TextView tvCurrentStatus = new TextView(context);
        tvCurrentStatus.setText("ACTIVE: " + currentDpi + " DPI • " + getDpiDescription(currentDpi));
        tvCurrentStatus.setTextColor(currentDpi == DEFAULT_DPI ? 0xFF90A4AE : 0xFF00E676);
        tvCurrentStatus.setTextSize(11f);
        tvCurrentStatus.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvCurrentStatus.setPadding(0, 0, 0, dp(context, 12));
        root.addView(tvCurrentStatus);

        // Presets Container
        TextView tvPresetHeader = new TextView(context);
        tvPresetHeader.setText("SELECT GAMING PRESET");
        tvPresetHeader.setTextColor(0xFF00E5FF);
        tvPresetHeader.setTextSize(10.5f);
        tvPresetHeader.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvPresetHeader.setPadding(0, 0, 0, dp(context, 8));
        root.addView(tvPresetHeader);

        int[] presetValues = new int[]{DPI_DEFAULT, DPI_TACTICAL, DPI_TABLET_FOV, DPI_IPAD_VIEW, DPI_CLAW_LAYOUT};
        String[] presetLabels = new String[]{"480 (Default)", "440 (Tactical)", "400 (Tablet FOV)", "360 (iPad View)", "320 (Claw)"};
        final Button[] presetButtons = new Button[presetValues.length];

        LinearLayout pRow1 = new LinearLayout(context);
        pRow1.setOrientation(LinearLayout.HORIZONTAL);
        pRow1.setPadding(0, 0, 0, dp(context, 6));

        LinearLayout pRow2 = new LinearLayout(context);
        pRow2.setOrientation(LinearLayout.HORIZONTAL);
        pRow2.setPadding(0, 0, 0, dp(context, 10));

        for (int i = 0; i < presetValues.length; i++) {
            final int val = presetValues[i];
            Button b = new Button(context);
            b.setText(presetLabels[i]);
            b.setTextSize(10f);
            b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, dp(context, 38), 1.0f);
            bLp.setMargins(dp(context, 2), 0, dp(context, 2), 0);
            b.setLayoutParams(bLp);
            presetButtons[i] = b;

            b.setOnClickListener(v -> {
                applyDpi(context, val);
                dialog.dismiss();
            });

            if (i < 3) pRow1.addView(b);
            else pRow2.addView(b);
        }
        root.addView(pRow1);
        root.addView(pRow2);
        updateDpiButtonStyles(presetButtons, presetValues, currentDpi, context);

        // Custom DPI Tuning
        TextView tvCustomHeader = new TextView(context);
        tvCustomHeader.setText("CUSTOM DPI STEPPER");
        tvCustomHeader.setTextColor(0xFFCE93D8);
        tvCustomHeader.setTextSize(10.5f);
        tvCustomHeader.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvCustomHeader.setPadding(0, dp(context, 8), 0, dp(context, 6));
        root.addView(tvCustomHeader);

        final int[] customValue = new int[]{currentDpi};
        LinearLayout customRow = new LinearLayout(context);
        customRow.setOrientation(LinearLayout.HORIZONTAL);
        customRow.setGravity(Gravity.CENTER_VERTICAL);

        Button btnMinus = createStepperButton(context, "- 20");
        final TextView tvCustomValue = new TextView(context);
        tvCustomValue.setText(String.valueOf(customValue[0]));
        tvCustomValue.setTextColor(Color.WHITE);
        tvCustomValue.setTextSize(15f);
        tvCustomValue.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvCustomValue.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tvCustomValue.setLayoutParams(vLp);

        Button btnPlus = createStepperButton(context, "+ 20");

        btnMinus.setOnClickListener(v -> {
            if (customValue[0] > 300) customValue[0] -= 20;
            tvCustomValue.setText(String.valueOf(customValue[0]));
        });
        btnPlus.setOnClickListener(v -> {
            if (customValue[0] < 560) customValue[0] += 20;
            tvCustomValue.setText(String.valueOf(customValue[0]));
        });

        customRow.addView(btnMinus);
        customRow.addView(tvCustomValue);
        customRow.addView(btnPlus);
        root.addView(customRow);

        // Apply Custom Button
        Button btnApplyCustom = new Button(context);
        btnApplyCustom.setText("APPLY CUSTOM DPI (" + customValue[0] + ")");
        btnApplyCustom.setTextSize(11f);
        btnApplyCustom.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 38));
        applyLp.setMargins(0, dp(context, 12), 0, 0);
        btnApplyCustom.setLayoutParams(applyLp);

        GradientDrawable applyBg = new GradientDrawable();
        applyBg.setShape(GradientDrawable.RECTANGLE);
        applyBg.setCornerRadius(dp(context, 6));
        applyBg.setColor(0xDD00E5FF);
        btnApplyCustom.setBackground(applyBg);
        btnApplyCustom.setTextColor(0xFF001524);

        btnApplyCustom.setOnClickListener(v -> {
            applyDpi(context, customValue[0]);
            dialog.dismiss();
        });
        root.addView(btnApplyCustom);

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            if (!(context instanceof android.app.Activity)) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    dialog.getWindow().setType(android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
                } else {
                    dialog.getWindow().setType(android.view.WindowManager.LayoutParams.TYPE_SYSTEM_ALERT);
                }
            }
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    Math.min(dp(context, 460), context.getResources().getDisplayMetrics().widthPixels - dp(context, 32)),
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }
        dialog.show();
    }

    private static Button createStepperButton(Context ctx, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setTextSize(12f);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, 70), dp(ctx, 36)));

        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(ctx, 6));
        gd.setColor(0x33101826);
        gd.setStroke(dp(ctx, 1), 0x55546E7A);
        b.setBackground(gd);
        b.setTextColor(0xFFECEFF1);
        return b;
    }

    private static void updateDpiButtonStyles(Button[] buttons, int[] values, int currentDpi, Context ctx) {
        for (int i = 0; i < buttons.length; i++) {
            boolean active = (values[i] == currentDpi);
            GradientDrawable btnBg = new GradientDrawable();
            btnBg.setShape(GradientDrawable.RECTANGLE);
            btnBg.setCornerRadius(dp(ctx, 6));
            btnBg.setColor(active ? 0xDD00E5FF : 0x33101826);
            btnBg.setStroke(dp(ctx, 1), active ? 0xFF00B0FF : 0x55546E7A);
            buttons[i].setBackground(btnBg);
            buttons[i].setTextColor(active ? 0xFF001524 : 0xFFECEFF1);
        }
    }

    private static int dp(Context ctx, float val) {
        return Math.round(val * ctx.getResources().getDisplayMetrics().density);
    }
}
