package com.rk.lavadashboard;

import android.app.Dialog;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class AppSelectorDialog {

    public interface OnSelectionSavedListener {
        void onSaved(int selectedCount);
    }

    private static class AppEntry implements Comparable<AppEntry> {
        String label;
        String packageName;
        Drawable icon;
        boolean isSelected;

        @Override
        public int compareTo(AppEntry other) {
            return this.label.compareToIgnoreCase(other.label);
        }
    }

    public static void show(Context context, OnSelectionSavedListener listener) {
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
        bg.setStroke((int) (1.5f * density), 0xFF00E5FF);
        root.setBackground(bg);
        root.setPadding(dp20, dp20, dp20, dp20);

        // Header
        TextView title = new TextView(context);
        title.setText(" SELECT APPS TO BLOCK NOTIFICATIONS");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView sub = new TextView(context);
        sub.setText("Selected apps will have all alerts & heads-up popups silenced during gaming.");
        sub.setTextColor(0xFF90A4AE);
        sub.setTextSize(11.5f);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp8 / 2, 0, dp10);
        root.addView(sub);

        // Search Bar
        EditText searchBox = new EditText(context);
        searchBox.setHint(" Search installed apps...");
        searchBox.setHintTextColor(0xFF546E7A);
        searchBox.setTextColor(Color.WHITE);
        searchBox.setTextSize(13f);
        searchBox.setSingleLine(true);
        searchBox.setPadding(dp14, dp10, dp14, dp10);

        GradientDrawable searchBg = new GradientDrawable();
        searchBg.setColor(0xFF172033);
        searchBg.setCornerRadius(10 * density);
        searchBg.setStroke((int) (1 * density), 0xFF263238);
        searchBox.setBackground(searchBg);
        root.addView(searchBox);

        // Quick Actions Row (Presets)
        LinearLayout presetRow = new LinearLayout(context);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);
        presetRow.setPadding(0, dp10, 0, dp10);

        TextView btnSocial = createSmallBtn(context, " Social/Chat", 0xFF172338, 0xFF00E5FF, density);
        TextView btnAll = createSmallBtn(context, " All", 0xFF172338, 0xFF00E676, density);
        TextView btnNone = createSmallBtn(context, " None", 0xFF172338, 0xFFFF5252, density);

        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        pLp.setMargins(0, 0, dp8 / 2, 0);
        presetRow.addView(btnSocial, pLp);

        LinearLayout.LayoutParams pLp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        pLp2.setMargins(dp8 / 2, 0, dp8 / 2, 0);
        presetRow.addView(btnAll, pLp2);

        LinearLayout.LayoutParams pLp3 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        pLp3.setMargins(dp8 / 2, 0, 0, 0);
        presetRow.addView(btnNone, pLp3);

        root.addView(presetRow);

        // Counter label
        TextView counterLabel = new TextView(context);
        counterLabel.setTextColor(0xFF00E5FF);
        counterLabel.setTextSize(12f);
        counterLabel.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        counterLabel.setPadding(0, 0, 0, dp8);
        root.addView(counterLabel);

        // Progress bar for async loading
        ProgressBar loadingBar = new ProgressBar(context);
        root.addView(loadingBar);

        // List View
        ListView listView = new ListView(context);
        listView.setDivider(new ColorDrawable(0x1F90A4AE));
        listView.setDividerHeight((int) (1 * density));
        listView.setVisibility(View.GONE);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (280 * density));
        root.addView(listView, listLp);

        // Footer Action Buttons
        LinearLayout footer = new LinearLayout(context);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp14, 0, 0);

        TextView btnCancel = createSmallBtn(context, "CANCEL", 0xFF263238, 0xFFB0BEC5, density);
        btnCancel.setTextSize(13f);
        btnCancel.setPadding(dp14, dp10, dp14, dp10);

        TextView btnSave = createSmallBtn(context, "SAVE SELECTION", 0xFF00C853, Color.WHITE, density);
        btnSave.setTextSize(13f);
        btnSave.setTypeface(Typeface.DEFAULT_BOLD);
        btnSave.setPadding(dp14, dp10, dp14, dp10);

        LinearLayout.LayoutParams fLp1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        fLp1.setMargins(0, 0, dp8, 0);
        footer.addView(btnCancel, fLp1);

        LinearLayout.LayoutParams fLp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f);
        fLp2.setMargins(dp8, 0, 0, 0);
        footer.addView(btnSave, fLp2);

        root.addView(footer);

        dialog.setContentView(root);
        dialog.show();

        // Data containers
        List<AppEntry> allApps = new ArrayList<>();
        List<AppEntry> filteredApps = new ArrayList<>();
        Set<String> currentlyBlocked = NotificationBlockerHelper.getBlockedPackages(context);

        final Runnable updateCounter = () -> {
            int count = 0;
            for (AppEntry e : allApps) {
                if (e.isSelected) count++;
            }
            counterLabel.setText("Selected for Blocking: " + count + " / " + allApps.size() + " Apps");
        };

        BaseAdapter adapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return filteredApps.size();
            }

            @Override
            public AppEntry getItem(int position) {
                return filteredApps.get(position);
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                LinearLayout row;
                ImageView iconView;
                TextView nameView;
                TextView pkgView;
                CheckBox checkBox;

                if (convertView == null) {
                    row = new LinearLayout(context);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp8, dp8, dp8, dp8);

                    iconView = new ImageView(context);
                    LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams((int) (38 * density), (int) (38 * density));
                    iconLp.setMargins(0, 0, dp10, 0);
                    row.addView(iconView, iconLp);

                    LinearLayout textCol = new LinearLayout(context);
                    textCol.setOrientation(LinearLayout.VERTICAL);

                    nameView = new TextView(context);
                    nameView.setTextColor(Color.WHITE);
                    nameView.setTextSize(13.5f);
                    nameView.setTypeface(Typeface.DEFAULT_BOLD);
                    textCol.addView(nameView);

                    pkgView = new TextView(context);
                    pkgView.setTextColor(0xFF00E5FF);
                    pkgView.setTextSize(10.5f);
                    pkgView.setTypeface(Typeface.MONOSPACE);
                    textCol.addView(pkgView);

                    row.addView(textCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));

                    checkBox = new CheckBox(context);
                    checkBox.setClickable(false);
                    checkBox.setFocusable(false);
                    row.addView(checkBox);

                    row.setTag(new Object[]{iconView, nameView, pkgView, checkBox});
                } else {
                    row = (LinearLayout) convertView;
                    Object[] tags = (Object[]) row.getTag();
                    iconView = (ImageView) tags[0];
                    nameView = (TextView) tags[1];
                    pkgView = (TextView) tags[2];
                    checkBox = (CheckBox) tags[3];
                }

                AppEntry entry = getItem(position);
                iconView.setImageDrawable(entry.icon);
                nameView.setText(entry.label);
                pkgView.setText(entry.packageName);
                checkBox.setChecked(entry.isSelected);

                row.setBackgroundColor(entry.isSelected ? 0x1A00E5FF : Color.TRANSPARENT);

                row.setOnClickListener(v -> {
                    entry.isSelected = !entry.isSelected;
                    checkBox.setChecked(entry.isSelected);
                    row.setBackgroundColor(entry.isSelected ? 0x1A00E5FF : Color.TRANSPARENT);
                    updateCounter.run();
                });

                return row;
            }
        };

        listView.setAdapter(adapter);

        // Load apps asynchronously
        new Thread(() -> {
            PackageManager pm = context.getPackageManager();
            List<ApplicationInfo> installed = pm.getInstalledApplications(PackageManager.GET_META_DATA);
            List<AppEntry> loaded = new ArrayList<>();

            for (ApplicationInfo ai : installed) {
                // Ignore our own package
                if (ai.packageName.equals(context.getPackageName())) continue;

                // Include launchable apps and standard applications
                if (pm.getLaunchIntentForPackage(ai.packageName) != null
                        || NotificationBlockerHelper.POPULAR_DISTRACTING_APPS.contains(ai.packageName)) {
                    AppEntry entry = new AppEntry();
                    entry.packageName = ai.packageName;
                    entry.label = pm.getApplicationLabel(ai).toString();
                    try {
                        entry.icon = pm.getApplicationIcon(ai);
                    } catch (Exception e) {
                        entry.icon = context.getDrawable(android.R.drawable.sym_def_app_icon);
                    }
                    entry.isSelected = currentlyBlocked.contains(ai.packageName);
                    loaded.add(entry);
                }
            }

            Collections.sort(loaded);

            root.post(() -> {
                allApps.addAll(loaded);
                filteredApps.addAll(loaded);
                loadingBar.setVisibility(View.GONE);
                listView.setVisibility(View.VISIBLE);
                adapter.notifyDataSetChanged();
                updateCounter.run();
            });
        }).start();

        // Search filtering
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s.toString().trim().toLowerCase(Locale.ROOT);
                filteredApps.clear();
                for (AppEntry entry : allApps) {
                    if (q.isEmpty() || entry.label.toLowerCase(Locale.ROOT).contains(q)
                            || entry.packageName.toLowerCase(Locale.ROOT).contains(q)) {
                        filteredApps.add(entry);
                    }
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // Preset: Popular Social/Chat
        btnSocial.setOnClickListener(v -> {
            for (AppEntry e : allApps) {
                if (NotificationBlockerHelper.POPULAR_DISTRACTING_APPS.contains(e.packageName)) {
                    e.isSelected = true;
                }
            }
            adapter.notifyDataSetChanged();
            updateCounter.run();
            Toast.makeText(context, " Selected Popular Social & Chat Apps", Toast.LENGTH_SHORT).show();
        });

        // Preset: Select All
        btnAll.setOnClickListener(v -> {
            for (AppEntry e : allApps) {
                e.isSelected = true;
            }
            adapter.notifyDataSetChanged();
            updateCounter.run();
        });

        // Preset: Clear None
        btnNone.setOnClickListener(v -> {
            for (AppEntry e : allApps) {
                e.isSelected = false;
            }
            adapter.notifyDataSetChanged();
            updateCounter.run();
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnSave.setOnClickListener(v -> {
            Set<String> selected = new HashSet<>();
            for (AppEntry e : allApps) {
                if (e.isSelected) {
                    selected.add(e.packageName);
                }
            }
            NotificationBlockerHelper.setBlockedPackages(context, selected);
            Toast.makeText(context, " Notification Shield updated (" + selected.size() + " apps blocked)", Toast.LENGTH_SHORT).show();
            if (listener != null) {
                listener.onSaved(selected.size());
            }
            dialog.dismiss();
        });
    }

    private static TextView createSmallBtn(Context context, String label, int bgColor, int textColor, float density) {
        TextView btn = new TextView(context);
        btn.setText(label);
        btn.setTextColor(textColor);
        btn.setTextSize(11.5f);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setGravity(Gravity.CENTER);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(8 * density);
        bg.setStroke((int) (1 * density), textColor);
        btn.setBackground(bg);
        btn.setPadding((int) (8 * density), (int) (6 * density), (int) (8 * density), (int) (6 * density));
        return btn;
    }
}
