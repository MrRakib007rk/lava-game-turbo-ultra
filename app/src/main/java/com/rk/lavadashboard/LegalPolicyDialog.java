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
            "GAME TURBO ULTRA — TERMS & CONDITIONS\n" +
            "Developer: RK GamerXtec | Company: Xtech Technologies\n" +
            "Last Updated: 2026\n\n" +
            "1. ACCEPTANCE OF TERMS\n" +
            "By installing or using Game Turbo Ultra, developed by RK GamerXtec under Xtech Technologies, you agree to be bound by these Terms & Conditions. If you do not agree to all terms, do not install or use the application.\n\n" +
            "2. SCOPE OF SERVICE & UTILITIES\n" +
            "Game Turbo Ultra provides floating performance overlay telemetry (FPS, CPU load, thermal monitoring, ping latency), hardware governor controls, floating scratchpad notes, tactical crosshair visuals, and in-game web browser assistance.\n\n" +
            "3. SYSTEM PERMISSIONS & INTENDED USE\n" +
            "• Floating Overlay Permission (SYSTEM_ALERT_WINDOW): Required to display the floating HUD over other applications.\n" +
            "• Foreground Service Notification: Required by Android OS to maintain persistent performance telemetry services in the background.\n" +
            "• Battery Optimization Exemption: Allows continuous telemetry without system killing during intensive gaming.\n" +
            "• Installed App Query: Used exclusively to identify installed games on your device so the overlay can auto-launch when games open.\n\n" +
            "4. FAIR PLAY & NON-INTRUSIVE OVERLAYS\n" +
            "Game Turbo Ultra functions strictly as an external visual overlay and hardware optimizer. It DOES NOT inject code, modify memory, bypass anti-cheat systems, or hack third-party games. Users are responsible for complying with the terms of service of third-party game publishers.\n\n" +
            "5. HARDWARE PERFORMANCE & THERMALS\n" +
            "Performance Governor modes (e.g., Turbo) adjust standard Android system performance profiles within safe limits. Xtech Technologies is not responsible for device battery drain or heat resulting from maximum performance usage.\n\n" +
            "6. INTELLECTUAL PROPERTY\n" +
            "All rights, title, branding, code, and graphics associated with Game Turbo Ultra are the exclusive property of Xtech Technologies and RK GamerXtec.\n\n" +
            "7. DISCLAIMER OF WARRANTIES\n" +
            "The application is provided 'AS IS' and 'AS AVAILABLE' without warranties of any kind. We do not guarantee uninterrupted or error-free operation on all Android hardware configurations.";

    public static final String PRIVACY_TEXT =
            "GAME TURBO ULTRA — PRIVACY POLICY\n" +
            "Developer: RK GamerXtec | Company: Xtech Technologies\n" +
            "Last Updated: 2026\n\n" +
            "1. ZERO PERSONAL DATA COLLECTION\n" +
            "Xtech Technologies and RK GamerXtec respect your privacy. Game Turbo Ultra DOES NOT collect, store, transmit, share, or sell any personal identifying information, contacts, user accounts, files, photos, or location data.\n\n" +
            "2. ON-DEVICE LOCAL TELEMETRY\n" +
            "All performance hardware telemetry processed by Game Turbo Ultra—including CPU load percentages, frame rate (FPS), battery temperature, battery drain rate, network ping ms, and RAM utilization—is calculated strictly on-device in real-time. This telemetry is never uploaded to any remote server or cloud service.\n\n" +
            "3. INSTALLED APP QUERY DISCLOSURE\n" +
            "The app reads the list of installed applications on your device solely to populate the 'My Games & Auto-Launch' list inside the app. This information remains 100% local on your device and is never shared.\n\n" +
            "4. LOCAL DATA STORAGE (PREFERENCES)\n" +
            "Your custom settings (such as crosshair styles, selected auto-launch games, and saved benchmark session history) are stored locally in Android SharedPreferences on your internal device storage. You can clear this data at any time via App Info settings.\n\n" +
            "5. PING LATENCY & NETWORK STATE\n" +
            "The live ping feature sends non-blocking ICMP/TCP diagnostic signals to public DNS servers (8.8.8.8) solely to measure network latency ms and jitter while gaming. No user payload or network traffic is logged or intercepted.\n\n" +
            "6. PERMISSIONS TRANSPARENCY\n" +
            "• SYSTEM_ALERT_WINDOW: Used solely to draw floating HUD widgets.\n" +
            "• POST_NOTIFICATIONS: Used solely to display the foreground service indicator and quick action controls in your notification bar.\n" +
            "• BIND_NOTIFICATION_LISTENER_SERVICE: Used solely to silence/block incoming notifications from apps you select during gaming matches so you are never interrupted. Blocked notification logs remain 100% on-device and are never uploaded.\n\n" +
            "7. CONTACT & INQUIRIES\n" +
            "For questions or feedback regarding privacy or security, contact Xtech Technologies / RK GamerXtec.";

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
        subTitle.setText("Developer: RK GamerXtec • Company: Xtech Technologies");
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
