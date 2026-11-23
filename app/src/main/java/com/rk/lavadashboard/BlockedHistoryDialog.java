package com.rk.lavadashboard;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class BlockedHistoryDialog {

    public static void show(Context context, Runnable onHistoryCleared) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT);
        }

        float density = context.getResources().getDisplayMetrics().density;
        int dp20 = (int) (20 * density);
        int dp14 = (int) (14 * density);
        int dp10 = (int) (10 * density);
        int dp8 = (int) (8 * density);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF101728);
        bg.setCornerRadius(18 * density);
        bg.setStroke((int) (1.5f * density), 0xFFE040FB);
        root.setBackground(bg);
        root.setPadding(dp20, dp20, dp20, dp20);

        // Title
        TextView title = new TextView(context);
        title.setText(" BLOCKED NOTIFICATIONS LOG");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView sub = new TextView(context);
        sub.setText("Review incoming alerts & messages silenced while you were gaming.");
        sub.setTextColor(0xFF90A4AE);
        sub.setTextSize(11.5f);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp8 / 2, 0, dp14);
        root.addView(sub);

        List<BlockedNotificationItem> items = NotificationBlockerHelper.getBlockedHistory(context);

        if (items.isEmpty()) {
            TextView emptyView = new TextView(context);
            emptyView.setText("No notifications have been blocked yet!\nYour gaming sessions are 100% distraction-free.");
            emptyView.setTextColor(0xFF78909C);
            emptyView.setTextSize(12.5f);
            emptyView.setGravity(Gravity.CENTER);
            emptyView.setLineSpacing(dp8 / 2, 1.1f);
            emptyView.setPadding(dp14, dp20, dp14, dp20);
            root.addView(emptyView);
        } else {
            ListView listView = new ListView(context);
            listView.setDivider(new ColorDrawable(0x1F90A4AE));
            listView.setDividerHeight((int) (1 * density));

            PackageManager pm = context.getPackageManager();

            BaseAdapter adapter = new BaseAdapter() {
                @Override
                public int getCount() {
                    return items.size();
                }

                @Override
                public BlockedNotificationItem getItem(int position) {
                    return items.get(position);
                }

                @Override
                public long getItemId(int position) {
                    return position;
                }

                @Override
                public View getView(int position, View convertView, ViewGroup parent) {
                    LinearLayout row = new LinearLayout(context);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp8, dp8, dp8, dp8);

                    BlockedNotificationItem item = getItem(position);

                    ImageView iconView = new ImageView(context);
                    try {
                        ApplicationInfo ai = pm.getApplicationInfo(item.packageName, 0);
                        iconView.setImageDrawable(pm.getApplicationIcon(ai));
                    } catch (Exception e) {
                        iconView.setImageResource(android.R.drawable.sym_def_app_icon);
                    }
                    LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams((int) (34 * density), (int) (34 * density));
                    iconLp.setMargins(0, 0, dp10, 0);
                    row.addView(iconView, iconLp);

                    LinearLayout textCol = new LinearLayout(context);
                    textCol.setOrientation(LinearLayout.VERTICAL);

                    LinearLayout topRow = new LinearLayout(context);
                    topRow.setOrientation(LinearLayout.HORIZONTAL);

                    TextView appNameView = new TextView(context);
                    appNameView.setText(item.appName);
                    appNameView.setTextColor(0xFF00E5FF);
                    appNameView.setTextSize(12f);
                    appNameView.setTypeface(Typeface.DEFAULT_BOLD);
                    topRow.addView(appNameView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));

                    TextView timeView = new TextView(context);
                    timeView.setText(item.getFormattedTime());
                    timeView.setTextColor(0xFF78909C);
                    timeView.setTextSize(10.5f);
                    topRow.addView(timeView);

                    textCol.addView(topRow);

                    if (!item.title.isEmpty()) {
                        TextView titleView = new TextView(context);
                        titleView.setText(item.title);
                        titleView.setTextColor(Color.WHITE);
                        titleView.setTextSize(12.5f);
                        titleView.setTypeface(Typeface.DEFAULT_BOLD);
                        textCol.addView(titleView);
                    }

                    if (!item.text.isEmpty()) {
                        TextView bodyView = new TextView(context);
                        bodyView.setText(item.text);
                        bodyView.setTextColor(0xFFB0BEC5);
                        bodyView.setTextSize(11.5f);
                        bodyView.setMaxLines(2);
                        textCol.addView(bodyView);
                    }

                    row.addView(textCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));
                    return row;
                }
            };

            listView.setAdapter(adapter);
            LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, (int) (260 * density));
            root.addView(listView, listLp);
        }

        // Footer Buttons
        LinearLayout footer = new LinearLayout(context);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp14, 0, 0);

        if (!items.isEmpty()) {
            TextView btnClear = new TextView(context);
            btnClear.setText("CLEAR LOG");
            btnClear.setTextColor(0xFFFF5252);
            btnClear.setTextSize(12f);
            btnClear.setTypeface(Typeface.DEFAULT_BOLD);
            btnClear.setGravity(Gravity.CENTER);
            GradientDrawable clearBg = new GradientDrawable();
            clearBg.setColor(0xFF261218);
            clearBg.setCornerRadius(8 * density);
            clearBg.setStroke((int) (1 * density), 0xFFFF5252);
            btnClear.setBackground(clearBg);
            btnClear.setPadding(dp14, dp10, dp14, dp10);

            btnClear.setOnClickListener(v -> {
                new AlertDialog.Builder(context)
                        .setTitle("Clear Notification Log?")
                        .setMessage("Are you sure you want to clear all blocked notification records?")
                        .setPositiveButton("Clear", (d, w) -> {
                            NotificationBlockerHelper.clearBlockedHistory(context);
                            Toast.makeText(context, "Log cleared", Toast.LENGTH_SHORT).show();
                            dialog.dismiss();
                            if (onHistoryCleared != null) onHistoryCleared.run();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });

            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
            lp1.setMargins(0, 0, dp8, 0);
            footer.addView(btnClear, lp1);
        }

        TextView btnClose = new TextView(context);
        btnClose.setText("CLOSE");
        btnClose.setTextColor(0xFF00E5FF);
        btnClose.setTextSize(12f);
        btnClose.setTypeface(Typeface.DEFAULT_BOLD);
        btnClose.setGravity(Gravity.CENTER);
        GradientDrawable closeBg = new GradientDrawable();
        closeBg.setColor(0xFF172338);
        closeBg.setCornerRadius(8 * density);
        closeBg.setStroke((int) (1 * density), 0xFF00E5FF);
        btnClose.setBackground(closeBg);
        btnClose.setPadding(dp14, dp10, dp14, dp10);
        btnClose.setOnClickListener(v -> dialog.dismiss());

        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        footer.addView(btnClose, lp2);

        root.addView(footer);

        dialog.setContentView(root);
        dialog.show();
    }
}
