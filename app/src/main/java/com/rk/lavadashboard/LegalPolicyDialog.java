package com.rk.lavadashboard;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.rk.lavadashboard.ui.ThemeManager;

public class LegalPolicyDialog {

    public static final String PRIVACY_POLICY_URL =
            "https://github.com/MrRakib007rk/lava-game-turbo-ultra/blob/main/PRIVACY_POLICY.md";
    public static final String TERMS_URL =
            "https://github.com/MrRakib007rk/lava-game-turbo-ultra/blob/main/TERMS.md";

    public static void openUrl(Context context, String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            if (!(context instanceof Activity)) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            context.startActivity(intent);
        } catch (Throwable ignored) {
            Toast.makeText(context, "No browser app available", Toast.LENGTH_SHORT).show();
        }
    }

    public static final String TERMS_TEXT =
            "GAME TURBO ULTRA -- TERMS OF SERVICE\n" +
            "Developer: RK GamerXtec\n" +
            "Copyright (c) 2026 RK GamerXtec. All Rights Reserved.\n\n" +
            "1. ACCEPTANCE OF TERMS\n" +
            "By installing or using Game Turbo Ultra, developed by RK GamerXtec, you agree to these Terms of Service. If you do not accept these terms, uninstall and discontinue use of the application.\n\n" +
            "2. FREE FEATURES, 30-DAY TRIAL & LIFETIME PRO\n" +
            "- Basic Game Space library browsing and game launching always stay free.\n" +
            "- Eligible users receive a 30-day trial for Pro features (Floating HUD / Tactical Blade / Dual-Wing Cockpit / Mini-Stats Strip, Pro Crosshair Studio, 1080x640 PNG Benchmark Export, Live RGB theme, and ADPF Adaptive Tuning Advisor).\n" +
            "- In the githubFull edition, continuing Pro access after day 30 requires an optional Rs. 100 one-time Razorpay payment to issue an LGTU1 offline ECDSA license key. The playStore edition hides external payments completely until Play Billing is supported.\n\n" +
            "3. INDEPENDENT UTILITY DISCLAIMER\n" +
            "Game Turbo Ultra is an independent performance utility by RK GamerXtec. It is not affiliated with Google LLC, Lava International, MediaTek, Qualcomm, Samsung, Arm, Shizuku, Razorpay, or any game publisher. Telemetry availability varies across MediaTek, Snapdragon, Exynos, and Google Tensor SoCs based on OS permissions and SELinux policy.\n\n" +
            "4. FAIR PLAY & HARDWARE SAFETY\n" +
            "Game Turbo Ultra never modifies game binaries, injects libraries, or alters game memory. Users remain responsible for following third-party game terms of service and monitoring device heat during sustained TURBO sessions.\n\n" +
            "5. SUPPORT & DISCLAIMER OF WARRANTIES\n" +
            "Provided AS IS without warranties of any kind. Contact & support: https://github.com/MrRakib007rk/lava-game-turbo-ultra/issues";

    public static final String PRIVACY_TEXT =
            "GAME TURBO ULTRA -- PRIVACY POLICY\n" +
            "Developer: RK GamerXtec\n" +
            "Effective Date: December 5, 2026\n\n" +
            "1. ZERO ADS & ZERO TRACKING\n" +
            "Game Turbo Ultra contains zero third-party ad SDKs, zero behavioral analytics, and zero data broker sharing or sale of personal data.\n\n" +
            "2. STRICTLY ON-DEVICE TELEMETRY & ROOM STORAGE\n" +
            "FPS samples, 1% low stability curves, battery current/temp, cpufreq clocks, installed game lists, preferences, notes, and match benchmark logs stay strictly on-device in local SharedPreferences and Room storage (TelemetryDatabase).\n\n" +
            "3. EDITION NETWORK & OPTIONAL DIAGNOSTICS DISCLOSURES\n" +
            "- playStore Edition: Performs zero external OTA update or external Cloudflare/Razorpay payment calls.\n" +
            "- githubFull Edition: Checks static GitHub update.json metadata for signed updates; sends only a one-way SHA-256 hash of ANDROID_ID + package name to Cloudflare Workers to prevent trial resets across reinstalls; and processes Razorpay Payment ID + email only when you purchase or claim your Rs. 100 lifetime LGTU1 license key.\n" +
            "- Optional Hardware Compatibility Diagnostics (Both Editions, Default OFF): Only when you explicitly opt in via the consent prompt or Settings -> About & Legal -> SHARE ANONYMOUS DIAGNOSTICS, the App sends a 7-day throttled payload containing device manufacturer/model, chip/SoC, Android SDK, app version/flavor, and boolean sensor compatibility flags (zero PII, zero ANDROID_ID, zero IP storage, zero game lists).\n\n" +
            "4. PERMISSIONS SUMMARY\n" +
            "SYSTEM_ALERT_WINDOW (floating HUD), FOREGROUND_SERVICE_SPECIAL_USE (active telemetry), PACKAGE_USAGE_STATS (game detection & battery drain), POST_NOTIFICATIONS (HUD controls), ACCESS_NOTIFICATION_POLICY / NotificationListener (DND Shield), WRITE_SETTINGS (anti-dim), and MODIFY_AUDIO_SETTINGS (5-band EQ).\n\n" +
            "5. DATA DELETION & CONTACT\n" +
            "Clear local data anytime via Android App Info -> Clear Storage, or request githubFull KV record deletion via https://github.com/MrRakib007rk/lava-game-turbo-ultra/issues";

    public static void show(Context context, boolean showPrivacyFirst) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        float density = dm.density;
        int dp20 = (int) (20 * density);
        int dp14 = (int) (14 * density);
        int dp10 = (int) (10 * density);
        int dp8 = (int) (8 * density);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int dialogWidth = Math.min((int) (dm.widthPixels * 0.90f), (int) (720 * density));
            dialog.getWindow().setLayout(dialogWidth, WindowManager.LayoutParams.WRAP_CONTENT);
        }

        int surfaceColor = ThemeManager.getSurfaceColor(context);
        int bgColor = ThemeManager.getBackgroundColor(context);
        int cardColor = ThemeManager.getCardBackgroundColor(context);
        int borderColor = ThemeManager.getCardBorderColor(context);
        int textPrimary = ThemeManager.getTextPrimary(context);
        int textSecondary = ThemeManager.getTextSecondary(context);
        int accentColor = ThemeManager.getAccentColor(context);
        int onAccentColor = ThemeManager.getOnAccentTextColor(context);
        Typeface boldFont = ThemeManager.getTypeface(context, Typeface.BOLD);
        Typeface regFont = ThemeManager.getTypeface(context, Typeface.NORMAL);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable rootBg = new GradientDrawable();
        rootBg.setColor(surfaceColor);
        rootBg.setCornerRadius(16 * density);
        rootBg.setStroke((int) Math.max(1f, 1.5f * density), accentColor);
        root.setBackground(rootBg);
        root.setPadding(dp20, dp14, dp20, dp14);

        TextView title = new TextView(context);
        title.setText("LEGAL & PRIVACY POLICIES");
        title.setTextColor(textPrimary);
        title.setTextSize(16.5f);
        title.setTypeface(boldFont);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView subTitle = new TextView(context);
        subTitle.setText("Developer: RK GamerXtec  •  Game Turbo Ultra");
        subTitle.setTextColor(accentColor);
        subTitle.setTextSize(11f);
        subTitle.setTypeface(boldFont);
        subTitle.setGravity(Gravity.CENTER);
        subTitle.setPadding(0, dp8 / 3, 0, dp10);
        root.addView(subTitle);

        LinearLayout tabRow = new LinearLayout(context);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setPadding(0, 0, 0, dp10);

        Button btnTabTerms = new Button(context);
        btnTabTerms.setText("TERMS & CONDITIONS");
        btnTabTerms.setTextSize(11f);
        btnTabTerms.setAllCaps(false);

        Button btnTabPrivacy = new Button(context);
        btnTabPrivacy.setText("PRIVACY POLICY");
        btnTabPrivacy.setTextSize(11f);
        btnTabPrivacy.setAllCaps(false);

        LinearLayout.LayoutParams lpTab = new LinearLayout.LayoutParams(0, (int) (38 * density), 1.0f);
        lpTab.setMargins(0, 0, dp8 / 2, 0);
        tabRow.addView(btnTabTerms, lpTab);

        LinearLayout.LayoutParams lpTab2 = new LinearLayout.LayoutParams(0, (int) (38 * density), 1.0f);
        lpTab2.setMargins(dp8 / 2, 0, 0, 0);
        tabRow.addView(btnTabPrivacy, lpTab2);

        root.addView(tabRow);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);

        int scrollHeight = Math.min(
                (int) (320 * density),
                Math.max((int) (130 * density), (int) (dm.heightPixels * 0.44f)));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, scrollHeight);
        scrollLp.setMargins(0, 0, 0, dp14);

        GradientDrawable scrollBg = new GradientDrawable();
        scrollBg.setColor(bgColor);
        scrollBg.setCornerRadius(12 * density);
        scrollBg.setStroke((int) Math.max(1f, density), borderColor);
        scroll.setBackground(scrollBg);
        scroll.setPadding(dp10, dp10, dp10, dp10);

        TextView tvContent = new TextView(context);
        tvContent.setTextColor(textPrimary);
        tvContent.setTextSize(11.5f);
        tvContent.setTypeface(regFont);
        tvContent.setLineSpacing(3 * density, 1.0f);
        scroll.addView(tvContent);

        root.addView(scroll, scrollLp);

        LinearLayout footerRow = new LinearLayout(context);
        footerRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnClose = new Button(context);
        btnClose.setText("CLOSE");
        btnClose.setTextColor(textPrimary);
        btnClose.setTextSize(11.5f);
        btnClose.setTypeface(boldFont);
        btnClose.setAllCaps(false);

        GradientDrawable closeBg = new GradientDrawable();
        closeBg.setColor(cardColor);
        closeBg.setCornerRadius(10 * density);
        closeBg.setStroke((int) Math.max(1f, density), borderColor);
        btnClose.setBackground(closeBg);
        btnClose.setOnClickListener(v -> dialog.dismiss());

        LinearLayout.LayoutParams lpClose = new LinearLayout.LayoutParams(0, (int) (40 * density), 1.0f);
        lpClose.setMargins(0, 0, dp8 / 2, 0);
        footerRow.addView(btnClose, lpClose);

        Button btnOpenGitHub = new Button(context);
        btnOpenGitHub.setText("OPEN ON GITHUB");
        btnOpenGitHub.setTextColor(onAccentColor);
        btnOpenGitHub.setTextSize(11.5f);
        btnOpenGitHub.setTypeface(boldFont);
        btnOpenGitHub.setAllCaps(false);

        GradientDrawable githubBg = new GradientDrawable();
        githubBg.setColor(accentColor);
        githubBg.setCornerRadius(10 * density);
        btnOpenGitHub.setBackground(githubBg);

        LinearLayout.LayoutParams lpGithub = new LinearLayout.LayoutParams(0, (int) (40 * density), 1.0f);
        lpGithub.setMargins(dp8 / 2, 0, 0, 0);
        footerRow.addView(btnOpenGitHub, lpGithub);

        root.addView(footerRow);

        final boolean[] isTermsSelected = new boolean[]{!showPrivacyFirst};
        final int[] liveAccent = new int[]{accentColor};

        Runnable applyTabVisuals = () -> {
            GradientDrawable activeBg = new GradientDrawable();
            activeBg.setColor(liveAccent[0]);
            activeBg.setCornerRadius(10 * density);

            GradientDrawable inactiveBg = new GradientDrawable();
            inactiveBg.setColor(cardColor);
            inactiveBg.setCornerRadius(10 * density);
            inactiveBg.setStroke((int) Math.max(1f, density), borderColor);

            if (isTermsSelected[0]) {
                btnTabTerms.setBackground(activeBg);
                btnTabTerms.setTextColor(onAccentColor);
                btnTabTerms.setTypeface(boldFont);

                btnTabPrivacy.setBackground(inactiveBg);
                btnTabPrivacy.setTextColor(textSecondary);
                btnTabPrivacy.setTypeface(regFont);
            } else {
                btnTabPrivacy.setBackground(activeBg);
                btnTabPrivacy.setTextColor(onAccentColor);
                btnTabPrivacy.setTypeface(boldFont);

                btnTabTerms.setBackground(inactiveBg);
                btnTabTerms.setTextColor(textSecondary);
                btnTabTerms.setTypeface(regFont);
            }
        };

        Runnable updateContentAndTabs = () -> {
            applyTabVisuals.run();
            tvContent.setText(isTermsSelected[0] ? TERMS_TEXT : PRIVACY_TEXT);
            scroll.scrollTo(0, 0);
        };

        btnTabTerms.setOnClickListener(v -> {
            isTermsSelected[0] = true;
            updateContentAndTabs.run();
        });

        btnTabPrivacy.setOnClickListener(v -> {
            isTermsSelected[0] = false;
            updateContentAndTabs.run();
        });

        btnOpenGitHub.setOnClickListener(v ->
                openUrl(context, isTermsSelected[0] ? TERMS_URL : PRIVACY_POLICY_URL));

        ValueAnimator rgbAnimator = ThemeManager.isRgbTheme(context)
                ? ThemeManager.createRgbHueAnimator(context, anim -> {
                    float hue = (float) anim.getAnimatedValue();
                    int dyn = ThemeManager.getRgbSpectrumColor(hue);
                    liveAccent[0] = dyn;
                    rootBg.setStroke((int) Math.max(1f, 1.5f * density), dyn);
                    subTitle.setTextColor(dyn);
                    githubBg.setColor(dyn);
                    applyTabVisuals.run();
                })
                : null;

        dialog.setOnDismissListener(ignored -> {
            if (rgbAnimator != null) {
                rgbAnimator.cancel();
            }
        });

        updateContentAndTabs.run();
        dialog.setContentView(root);
        dialog.show();
        if (rgbAnimator != null) {
            rgbAnimator.start();
        }
    }
}
