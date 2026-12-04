package com.rk.lavadashboard;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class LegalPolicyDialog {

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
            "3. EDITION NETWORK DISCLOSURES\n" +
            "- playStore Edition: Performs zero external OTA update or external Cloudflare/Razorpay license network calls.\n" +
            "- githubFull Edition: Checks static GitHub update.json metadata for signed updates; sends only a one-way SHA-256 hash of ANDROID_ID + package name to Cloudflare Workers to prevent trial resets across reinstalls; and processes Razorpay Payment ID + email only when you purchase or claim your Rs. 100 lifetime LGTU1 license key.\n\n" +
            "4. PERMISSIONS SUMMARY\n" +
            "SYSTEM_ALERT_WINDOW (floating HUD), FOREGROUND_SERVICE_SPECIAL_USE (active telemetry), PACKAGE_USAGE_STATS (game detection & battery drain), POST_NOTIFICATIONS (HUD controls), ACCESS_NOTIFICATION_POLICY / NotificationListener (DND Shield), WRITE_SETTINGS (anti-dim), and MODIFY_AUDIO_SETTINGS (5-band EQ).\n\n" +
            "5. DATA DELETION & CONTACT\n" +
            "Clear local data anytime via Android App Info -> Clear Storage, or request githubFull KV record deletion via https://github.com/MrRakib007rk/lava-game-turbo-ultra/issues";

    public static void show(Context context, boolean showPrivacyFirst) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT);
        }

        float density = context.getResources().getDisplayMetrics().density;
        int dp24 = (int) (24 * density);
        int dp16 = (int) (16 * density);
        int dp12 = (int) (12 * density);
        int dp8 = (int) (8 * density);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF101728);
        bg.setCornerRadius(18 * density);
        bg.setStroke((int) (1.5f * density), 0xFF00E5FF);
        root.setBackground(bg);
        root.setPadding(dp24, dp24, dp24, dp24);

        // Dialog Title
        TextView title = new TextView(context);
        title.setText("LEGAL & PRIVACY POLICIES");
        title.setTextColor(Color.WHITE);
        title.setTextSize(18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView subTitle = new TextView(context);
        subTitle.setText("Developer: RK GamerXtec • Game Turbo Ultra");
        subTitle.setTextColor(0xFF00E5FF);
        subTitle.setTextSize(11.5f);
        subTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        subTitle.setGravity(Gravity.CENTER);
        subTitle.setPadding(0, dp8 / 2, 0, dp16);
        root.addView(subTitle);

        // Tab Switcher Row
        LinearLayout tabRow = new LinearLayout(context);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setPadding(0, 0, 0, dp12);

        Button btnTabTerms = new Button(context);
        btnTabTerms.setText("Terms & Conditions");
        btnTabTerms.setTextSize(11.5f);
        btnTabTerms.setAllCaps(false);

        Button btnTabPrivacy = new Button(context);
        btnTabPrivacy.setText("Privacy Policy");
        btnTabPrivacy.setTextSize(11.5f);
        btnTabPrivacy.setAllCaps(false);

        LinearLayout.LayoutParams lpTab = new LinearLayout.LayoutParams(0, (int) (40 * density), 1.0f);
        lpTab.setMargins(0, 0, dp8 / 2, 0);
        tabRow.addView(btnTabTerms, lpTab);

        LinearLayout.LayoutParams lpTab2 = new LinearLayout.LayoutParams(0, (int) (40 * density), 1.0f);
        lpTab2.setMargins(dp8 / 2, 0, 0, 0);
        tabRow.addView(btnTabPrivacy, lpTab2);

        root.addView(tabRow);

        // Content Scroll Area
        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);

        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (320 * density));
        scrollLp.setMargins(0, 0, 0, dp16);

        GradientDrawable scrollBg = new GradientDrawable();
        scrollBg.setColor(0xFF080C1E);
        scrollBg.setCornerRadius(12 * density);
        scrollBg.setStroke((int) (1 * density), 0x3300E5FF);
        scroll.setBackground(scrollBg);
        scroll.setPadding(dp12, dp12, dp12, dp12);

        TextView tvContent = new TextView(context);
        tvContent.setTextColor(0xFFECEFF1);
        tvContent.setTextSize(12f);
        tvContent.setLineSpacing(3 * density, 1.0f);
        scroll.addView(tvContent);

        root.addView(scroll, scrollLp);

        // Close Button
        Button btnClose = new Button(context);
        btnClose.setText("I ACCEPT & UNDERSTAND");
        btnClose.setTextColor(Color.WHITE);
        btnClose.setTextSize(13f);
        btnClose.setTypeface(Typeface.DEFAULT_BOLD);

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(0xFF00C853);
        btnBg.setCornerRadius(12 * density);
        btnClose.setBackground(btnBg);
        btnClose.setOnClickListener(v -> dialog.dismiss());

        root.addView(btnClose, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (46 * density)));

        final boolean[] isTermsSelected = new boolean[]{!showPrivacyFirst};

        Runnable updateTabs = () -> {
            GradientDrawable activeBg = new GradientDrawable();
            activeBg.setColor(0xFF00E5FF);
            activeBg.setCornerRadius(10 * density);

            GradientDrawable inactiveBg = new GradientDrawable();
            inactiveBg.setColor(0xFF1B2838);
            inactiveBg.setCornerRadius(10 * density);

            if (isTermsSelected[0]) {
                btnTabTerms.setBackground(activeBg);
                btnTabTerms.setTextColor(Color.BLACK);
                btnTabTerms.setTypeface(Typeface.DEFAULT_BOLD);

                btnTabPrivacy.setBackground(inactiveBg);
                btnTabPrivacy.setTextColor(0xFF90A4AE);
                btnTabPrivacy.setTypeface(Typeface.DEFAULT);

                tvContent.setText(TERMS_TEXT);
            } else {
                btnTabPrivacy.setBackground(activeBg);
                btnTabPrivacy.setTextColor(Color.BLACK);
                btnTabPrivacy.setTypeface(Typeface.DEFAULT_BOLD);

                btnTabTerms.setBackground(inactiveBg);
                btnTabTerms.setTextColor(0xFF90A4AE);
                btnTabTerms.setTypeface(Typeface.DEFAULT);

                tvContent.setText(PRIVACY_TEXT);
            }
            scroll.scrollTo(0, 0);
        };

        btnTabTerms.setOnClickListener(v -> {
            isTermsSelected[0] = true;
            updateTabs.run();
        });

        btnTabPrivacy.setOnClickListener(v -> {
            isTermsSelected[0] = false;
            updateTabs.run();
        });

        updateTabs.run();
        dialog.setContentView(root);
        dialog.show();
    }
}
