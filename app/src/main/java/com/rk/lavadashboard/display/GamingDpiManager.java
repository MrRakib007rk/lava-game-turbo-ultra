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
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import com.rk.lavadashboard.haptics.HapticEngine;
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager;
import com.rk.lavadashboard.ui.AppConfigStore;
import com.rk.lavadashboard.ui.ThemeManager;

/**
 * Landscape-optimized Gaming DPI & Camera FOV Manager (wm density via Shizuku / ADB / Root).
 * 100% synced with ThemeManager 4-theme tokens and typography.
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

    public record DensityState(int physicalDpi, Integer overrideDpi) {}

    public static DensityState readDensityState(Context context) {
        PrivilegeManager pm = PrivilegeManager.getInstance(context);
        if (!pm.isElevated()) return null;
        String result = pm.executeShellCommand("wm density");
        if (result == null) return null;
        java.util.regex.Matcher physical = java.util.regex.Pattern
                .compile("(?m)^Physical density: ([0-9]{1,5})\\s*$").matcher(result);
        if (!physical.find()) return null;
        java.util.regex.Matcher override = java.util.regex.Pattern
                .compile("(?m)^Override density: ([0-9]{1,5})\\s*$").matcher(result);
        return new DensityState(Integer.parseInt(physical.group(1)),
                override.find() ? Integer.valueOf(override.group(1)) : null);
    }

    public static boolean restoreDensity(Context context, DensityState target) {
        PrivilegeManager pm = PrivilegeManager.getInstance(context);
        if (!pm.isElevated()) return false;
        pm.executeShellCommand(target.overrideDpi() == null
                ? "wm density reset" : "wm density " + target.overrideDpi());
        if (!target.equals(readDensityState(context))) return false;
        saveDpi(context, target.overrideDpi() == null ? target.physicalDpi() : target.overrideDpi());
        return true;
    }

    private static void saveDpi(Context context, int dpi) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putInt(KEY_SELECTED_DPI, dpi).apply();
    }

    public static void applyDpi(Context context, int targetDpi) {
        int clamped = Math.max(280, Math.min(600, targetDpi));
        PrivilegeManager pm = PrivilegeManager.getInstance(context);
        if (!pm.isElevated()) {
            saveDpi(context, clamped);
            Toast.makeText(context, "Saved " + clamped + " DPI (Connect Shizuku/ADB to apply live)", Toast.LENGTH_SHORT).show();
            return;
        }
        com.rk.lavadashboard.service.GameExitStateRestorer restorer =
                com.rk.lavadashboard.service.GameExitStateRestorer.getInstance();
        synchronized (restorer) {
            DensityState before = readDensityState(context);
            if (before == null) {
                Toast.makeText(context, "Could not read current display density", Toast.LENGTH_SHORT).show();
                return;
            }
            DensityState target = new DensityState(before.physicalDpi(), clamped == DEFAULT_DPI ? null : clamped);
            if (!restoreDensity(context, target)) {
                Toast.makeText(context, "Could not verify display density change", Toast.LENGTH_SHORT).show();
                return;
            }
            restorer.recordDensityChange(context, before, target);
            Toast.makeText(context, "Display density applied: " + getActiveDpi(context) + " DPI",
                    Toast.LENGTH_SHORT).show();
        }
    }

    public static String getDpiDescription(int dpi) {
        if (dpi >= 470) return "Standard Native UI";
        if (dpi >= 430) return "Tactical Slightly Wider";
        if (dpi >= 390) return "Tablet FOV Mode";
        if (dpi >= 350) return "iPad Wide View";
        return "Pro Claw Compact";
    }

    public static void showDpiSelectionDialog(final Context context) {
        if (context == null) return;

        final Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        int surface = ThemeManager.getSurfaceColor(context);
        int cardBg = ThemeManager.getCardBackgroundColor(context);
        int border = ThemeManager.getCardBorderColor(context);
        int accent = ThemeManager.getAccentColor(context);
        int textPrimary = ThemeManager.getTextPrimary(context);
        int textSecondary = ThemeManager.getTextSecondary(context);
        int onAccent = ThemeManager.getOnAccentTextColor(context);

        final int[] customDpi = {getActiveDpi(context)};

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(context, 18), dp(context, 14), dp(context, 18), dp(context, 14));
        GradientDrawable rootBg = new GradientDrawable();
        rootBg.setColor(surface);
        rootBg.setCornerRadius(dp(context, 16));
        rootBg.setStroke(dp(context, 1.5f), accent);
        root.setBackground(rootBg);

        // Header Row
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(context);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(context);
        title.setText("GAMING DPI & CAMERA FOV");
        title.setTextSize(14.5f);
        title.setLetterSpacing(0.08f);
        title.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        title.setTextColor(textPrimary);
        titleCol.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText("Active: " + customDpi[0] + " DPI • " + getDpiDescription(customDpi[0]));
        subtitle.setTextSize(11f);
        subtitle.setTypeface(ThemeManager.getTypeface(context, Typeface.NORMAL));
        subtitle.setTextColor(accent);
        titleCol.addView(subtitle);

        header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = new TextView(context);
        closeBtn.setText("✕");
        closeBtn.setTextSize(16f);
        closeBtn.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        closeBtn.setTextColor(accent);
        closeBtn.setPadding(dp(context, 10), dp(context, 4), dp(context, 6), dp(context, 4));
        closeBtn.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click();
            dialog.dismiss();
        });
        header.addView(closeBtn);
        root.addView(header);

        // Two-Column Landscape Body (Zero Vertical Clipping)
        LinearLayout bodyRow = new LinearLayout(context);
        bodyRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dp(context, 12);

        // Left Column (~58%): Preset Chips Grid
        LinearLayout leftCol = new LinearLayout(context);
        leftCol.setOrientation(LinearLayout.VERTICAL);

        TextView presetHdr = new TextView(context);
        presetHdr.setText("GAMING PRESETS");
        presetHdr.setTextSize(10f);
        presetHdr.setLetterSpacing(0.10f);
        presetHdr.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        presetHdr.setTextColor(textSecondary);
        presetHdr.setPadding(0, 0, 0, dp(context, 6));
        leftCol.addView(presetHdr);

        int[][] presetRows = {
                {DPI_DEFAULT, DPI_TACTICAL},
                {DPI_TABLET_FOV, DPI_IPAD_VIEW},
                {DPI_CLAW_LAYOUT}
        };
        String[][] presetLabels = {
                {"480 (Native)", "440 (Tactical)"},
                {"400 (Tablet)", "360 (iPad FOV)"},
                {"320 (Pro Claw)"}
        };

        for (int r = 0; r < presetRows.length; r++) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(context, 6);

            for (int c = 0; c < presetRows[r].length; c++) {
                final int presetVal = presetRows[r][c];
                boolean isSel = (customDpi[0] == presetVal);
                TextView chip = new TextView(context);
                chip.setText(presetLabels[r][c]);
                chip.setTextSize(11f);
                chip.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
                chip.setTextColor(isSel ? onAccent : textPrimary);
                chip.setGravity(Gravity.CENTER);
                chip.setSingleLine(true);

                GradientDrawable chipBg = new GradientDrawable();
                chipBg.setColor(isSel ? accent : cardBg);
                chipBg.setCornerRadius(dp(context, 9));
                chipBg.setStroke(dp(context, 1), isSel ? accent : border);
                chip.setBackground(chipBg);

                chip.setOnClickListener(v -> {
                    if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click();
                    applyDpi(context, presetVal);
                    dialog.dismiss();
                });

                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(context, 34), 1f);
                if (c == 0 && presetRows[r].length > 1) cLp.rightMargin = dp(context, 6);
                row.addView(chip, cLp);
            }
            leftCol.addView(row, rLp);
        }

        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.56f);
        leftLp.rightMargin = dp(context, 14);
        bodyRow.addView(leftCol, leftLp);

        // Right Column (~42%): Custom Stepper + Full Unclipped Apply Button
        LinearLayout rightCol = new LinearLayout(context);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        rightCol.setGravity(Gravity.CENTER_VERTICAL);

        TextView stepHdr = new TextView(context);
        stepHdr.setText("CUSTOM DPI STEPPER");
        stepHdr.setTextSize(10f);
        stepHdr.setLetterSpacing(0.10f);
        stepHdr.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        stepHdr.setTextColor(textSecondary);
        stepHdr.setPadding(0, 0, 0, dp(context, 6));
        rightCol.addView(stepHdr);

        LinearLayout stepperRow = new LinearLayout(context);
        stepperRow.setOrientation(LinearLayout.HORIZONTAL);
        stepperRow.setGravity(Gravity.CENTER_VERTICAL);

        final TextView valueTv = new TextView(context);
        valueTv.setText(String.valueOf(customDpi[0]));
        valueTv.setTextSize(18f);
        valueTv.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        valueTv.setTextColor(textPrimary);
        valueTv.setGravity(Gravity.CENTER);

        final TextView btnApply = new TextView(context);
        btnApply.setText("APPLY " + customDpi[0] + " DPI");
        btnApply.setTextSize(11.5f);
        btnApply.setLetterSpacing(0.06f);
        btnApply.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        btnApply.setTextColor(onAccent);
        btnApply.setGravity(Gravity.CENTER);
        GradientDrawable applyBg = new GradientDrawable();
        applyBg.setColor(accent);
        applyBg.setCornerRadius(dp(context, 10));
        btnApply.setBackground(applyBg);

        TextView btnMinus = buildStepperButton(context, "- 20", cardBg, border, textPrimary);
        btnMinus.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).tick();
            customDpi[0] = Math.max(280, customDpi[0] - 20);
            valueTv.setText(String.valueOf(customDpi[0]));
            btnApply.setText("APPLY " + customDpi[0] + " DPI");
            subtitle.setText("Selected: " + customDpi[0] + " DPI • " + getDpiDescription(customDpi[0]));
        });

        TextView btnPlus = buildStepperButton(context, "+ 20", cardBg, border, textPrimary);
        btnPlus.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).tick();
            customDpi[0] = Math.min(600, customDpi[0] + 20);
            valueTv.setText(String.valueOf(customDpi[0]));
            btnApply.setText("APPLY " + customDpi[0] + " DPI");
            subtitle.setText("Selected: " + customDpi[0] + " DPI • " + getDpiDescription(customDpi[0]));
        });

        stepperRow.addView(btnMinus, new LinearLayout.LayoutParams(dp(context, 54), dp(context, 36)));
        stepperRow.addView(valueTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        stepperRow.addView(btnPlus, new LinearLayout.LayoutParams(dp(context, 54), dp(context, 36)));
        rightCol.addView(stepperRow);

        btnApply.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).heavyClick();
            applyDpi(context, customDpi[0]);
            dialog.dismiss();
        });
        LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 38));
        applyLp.topMargin = dp(context, 12);
        rightCol.addView(btnApply, applyLp);

        // Reset Native shortcut
        TextView btnReset = new TextView(context);
        btnReset.setText("RESET TO NATIVE (480)");
        btnReset.setTextSize(10f);
        btnReset.setTypeface(ThemeManager.getTypeface(context, Typeface.BOLD));
        btnReset.setTextColor(textSecondary);
        btnReset.setGravity(Gravity.CENTER);
        btnReset.setPadding(0, dp(context, 8), 0, dp(context, 2));
        btnReset.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(context)) HapticEngine.getInstance(context).click();
            applyDpi(context, DEFAULT_DPI);
            dialog.dismiss();
        });
        rightCol.addView(btnReset);

        bodyRow.addView(rightCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.44f));
        root.addView(bodyRow, bodyLp);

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
            int modalW = Math.min((int) (screenW * 0.78f), dp(context, 600));
            dialog.getWindow().setLayout(modalW, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        root.setScaleX(0.92f);
        root.setScaleY(0.92f);
        root.setAlpha(0f);
        try {
            if (context instanceof com.rk.lavadashboard.OverlayService) {
                ((com.rk.lavadashboard.OverlayService) context).showOwnedDialog(dialog);
            } else {
                dialog.show();
            }
        } catch (Throwable ignored) {}

        root.animate().alpha(1f).setDuration(180).start();
        SpringAnimation sx = new SpringAnimation(root, DynamicAnimation.SCALE_X, 1f);
        sx.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY).setStiffness(SpringForce.STIFFNESS_MEDIUM);
        sx.start();
        SpringAnimation sy = new SpringAnimation(root, DynamicAnimation.SCALE_Y, 1f);
        sy.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY).setStiffness(SpringForce.STIFFNESS_MEDIUM);
        sy.start();
    }

    private static TextView buildStepperButton(Context ctx, String label, int bg, int border, int textColor) {
        TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setTextSize(12f);
        btn.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        btn.setTextColor(textColor);
        btn.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setCornerRadius(dp(ctx, 9));
        d.setStroke(dp(ctx, 1), border);
        btn.setBackground(d);
        return btn;
    }

    private static int dp(Context context, float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }
}
