package com.rk.lavadashboard.scene;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Scene-parity MediaTek control surface for Game Turbo Ultra.
 *
 * Clean-room re-implementation of the on-device tuning features that Scene
 * exposes through its shell scripts: PPM policies, GED graphics boost flags,
 * GPU/CPU scheduler control, zRAM and memory compaction, app freezing,
 * FSTRIM and charging limits. All writes go through SceneEngine, which uses
 * the existing privilege broker.
 */
public class SceneControlActivity extends Activity {
    private SceneEngine engine;

    private TextView tvTier;
    private TextView tvModeStatus;
    private TextView tvPpmStatus;
    private TextView tvGpuStatus;
    private TextView tvSchedStatus;
    private TextView tvMemStatus;
    private TextView tvSwapStatus;

    private LinearLayout ppmList;
    private LinearLayout gedList;

    private final Set<String> freezeSelection = new LinkedHashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupWindow();

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFF080C1E);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(18), dp(16), dp(28));
        scroll.addView(root);

        root.addView(buildTopBar());

        // Privilege tier card
        LinearLayout tierCard = card(0xFF00E5FF);
        tierCard.addView(sectionTitle("ENGINE PRIVILEGE TIER"));
        tvTier = statusLine(tierCard, "Detecting…");
        TextView note = new TextView(this);
        note.setText("MediaTek PPM / GED / GPU sysfs writes require ROOT. "
                + "App freezing, memory info and FSTRIM work from the shell tiers; "
                + "charging controls need ROOT.");
        note.setTextColor(0xFF90A4AE);
        note.setTextSize(11f);
        note.setPadding(0, dp(6), 0, 0);
        tierCard.addView(note);
        root.addView(tierCard, cardLp());

        // Performance modes
        LinearLayout modeCard = card(0xFFFF1744);
        modeCard.addView(sectionTitle("MEDIATEK PERFORMANCE MODE"));
        tvModeStatus = statusLine(modeCard, "—");

        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(0, dp(8), 0, 0);
        modeRow.addView(modeButton("POWER SAVE", SceneEngine.MODE_POWERSAVE, 0xFF00C853), weightLp(0, 0, 4));
        modeRow.addView(modeButton("BALANCE", SceneEngine.MODE_BALANCE, 0xFF00E5FF), weightLp(4, 0, 4));
        modeCard.addView(modeRow);
        modeRow = new LinearLayout(this);
        modeRow.addView(modeButton("Performance", SceneEngine.MODE_PERFORMANCE, 0xFFFFB300), weightLp(0, 0, 4));
        modeRow.addView(modeButton("FAST", SceneEngine.MODE_FAST, 0xFFFF1744), weightLp(4, 0, 4));
        modeCard.addView(modeRow);
        root.addView(modeCard, cardLp());

        // PPM policies
        LinearLayout ppmCard = card(0xFF00E5FF);
        ppmCard.addView(sectionTitle("PPM POWER POLICIES"));
        tvPpmStatus = statusLine(ppmCard, "—");
        ppmList = new LinearLayout(this);
        ppmList.setOrientation(LinearLayout.VERTICAL);
        ppmList.setPadding(0, dp(6), 0, 0);
        ppmCard.addView(ppmList);
        LinearLayout ppmBar = new LinearLayout(this);
        ppmBar.setOrientation(LinearLayout.HORIZONTAL);
        ppmBar.setPadding(0, dp(8), 0, 0);
        ppmBar.addView(actionButton("ENABLE PPM", () -> {
            runBg(() -> engine.setPpmEnabled(true));
            postRefresh();
        }), weightLp(0, 0, 5));
        ppmBar.addView(actionButton("DISABLE PPM", () -> {
            runBg(() -> engine.setPpmEnabled(false));
            postRefresh();
        }), weightLp(4, 0, 4));
        ppmCard.addView(ppmBar);
        root.addView(ppmCard, cardLp());

        // GED graphics
        LinearLayout gedCard = card(0xFFFFB300);
        gedCard.addView(sectionTitle("GED GRAPHICS ENGINE BOOST"));
        gedList = new LinearLayout(this);
        gedList.setOrientation(LinearLayout.VERTICAL);
        gedCard.addView(gedList);
        root.addView(gedCard, cardLp());

        // GPU + CPU scheduler
        LinearLayout schedCard = card(0xFF00E676);
        schedCard.addView(sectionTitle("GPU / CPU SCHEDULER"));
        tvGpuStatus = statusLine(schedCard, "—");
        tvSchedStatus = statusLine(schedCard, "—");
        LinearLayout schedBar = new LinearLayout(this);
        schedBar.setOrientation(LinearLayout.HORIZONTAL);
        schedBar.setPadding(0, dp(8), 0, 0);
        schedBar.addView(actionButton("GPU FREQ", this::showGpuFreqDialog), weightLp(0, 0, 4));
        schedBar.addView(actionButton("SCHED BOOST", this::showSchedBoostDialog), weightLp(4, 0, 4));
        schedBar.addView(actionButton("EAS MODE", this::showEasDialog), weightLp(4, 0, 4));
        schedCard.addView(schedBar);
        root.addView(schedCard, cardLp());

        // Memory
        LinearLayout memCard = card(0xFF00E5FF);
        memCard.addView(sectionTitle("MEMORY / ZRAM"));
        tvMemStatus = statusLine(memCard, "—");
        tvSwapStatus = statusLine(memCard, "—");
        LinearLayout memBar = new LinearLayout(this);
        memBar.setOrientation(LinearLayout.HORIZONTAL);
        memBar.setPadding(0, dp(8), 0, 0);
        memBar.addView(actionButton("ZRAM ON", () -> {
            runBg(() -> engine.zramEnable(768));
            toast("zRAM enabled");
            postRefresh();
        }), weightLp(0, 0, 4));
        memBar.addView(actionButton("ZRAM OFF", () -> {
            runBg(engine::zramDisable);
            toast("zRAM disabled");
            postRefresh();
        }), weightLp(4, 0, 4));
        memBar.addView(actionButton("COMPACT", () -> {
            runBg(engine::forceCompact);
            toast("Memory compact requested");
            postRefresh();
        }), weightLp(4, 0, 4));
        memCard.addView(memBar);
        root.addView(memCard, cardLp());

        // App freezer
        LinearLayout freezeCard = card(0xFFE040FB);
        freezeCard.addView(sectionTitle("APP FREEZER"));
        TextView freezeNote = new TextView(this);
        freezeNote.setText("Suspend and force-stop background apps during play to reduce CPU competition.");
        freezeNote.setTextColor(0xFF90A4AE);
        freezeNote.setTextSize(11f);
        freezeNote.setPadding(0, dp(2), 0, 0);
        freezeCard.addView(freezeNote);
        LinearLayout freezeBar = new LinearLayout(this);
        freezeBar.setOrientation(LinearLayout.HORIZONTAL);
        freezeBar.setPadding(0, dp(8), 0, 0);
        freezeBar.addView(actionButton("SELECT APPS", this::showFreezeDialog), weightLp(0, 0, 5));
        freezeBar.addView(actionButton("UNFREEZE ALL", () -> {
            runBg(() -> engine.unfreezeApps(new ArrayList<>(freezeSelection)));
            freezeSelection.clear();
            toast("Selected apps resumed");
            postRefresh();
        }), weightLp(4, 0, 4));
        freezeCard.addView(freezeBar);
        root.addView(freezeCard, cardLp());

        // Maintenance + charging
        LinearLayout maintCard = card(0xFF00E5FF);
        maintCard.addView(sectionTitle("MAINTENANCE & CHARGING"));
        LinearLayout maintBar = new LinearLayout(this);
        maintBar.setOrientation(LinearLayout.HORIZONTAL);
        maintBar.setPadding(0, dp(6), 0, 0);
        maintBar.addView(actionButton("FSTRIM", () -> runBg(() -> {
            String out = engine.fstrim();
            toast(out.isEmpty() ? "FSTRIM complete" : out);
        })), weightLp(0, 0, 4));
        maintBar.addView(actionButton("DROP CACHES", () -> {
            runBg(engine::dropCaches);
            toast("Caches dropped");
            postRefresh();
        }), weightLp(4, 0, 4));
        maintBar.addView(actionButton("CHARGE LIMIT", this::showChargeDialog), weightLp(4, 0, 4));
        maintCard.addView(maintBar);
        LinearLayout chargeBar = new LinearLayout(this);
        chargeBar.setOrientation(LinearLayout.HORIZONTAL);
        chargeBar.setPadding(0, dp(8), 0, 0);
        chargeBar.addView(actionButton("DISABLE CHARGING", () -> {
            runBg(engine::disableCharging);
            toast("Charging paused");
        }), weightLp(0, 0, 5));
        chargeBar.addView(actionButton("RESTORE CHARGING", () -> {
            runBg(engine::restoreCharging);
            toast("Charging restored");
        }), weightLp(4, 0, 4));
        maintCard.addView(chargeBar);
        root.addView(maintCard, cardLp());

        setContentView(scroll);
        refreshAsync();
    }

    // ------------------------------------------------------------------
    // UI construction helpers
    // ------------------------------------------------------------------

    private View buildTopBar() {
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(0, 0, 0, dp(12));

        Button back = styledButton("‹ BACK", 0xFF00E5FF);
        back.setTextSize(11f);
        back.setOnClickListener(v -> finish());
        topBar.addView(back, new LinearLayout.LayoutParams(dp(78), dp(38)));

        TextView title = new TextView(this);
        title.setText("Scene Engine — MediaTek Tuner");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(12), 0, 0, 0);
        topBar.addView(title);
        return topBar;
    }

    private Button modeButton(String label, int mode, int color) {
        Button b = styledButton(label, color);
        b.setTextSize(10.5f);
        b.setOnClickListener(v -> {
            runBg(() -> engine.applyMode(mode));
            toast(label + " applied");
            postRefresh();
        });
        return b;
    }

    private Button actionButton(String label, Runnable action) {
        Button b = styledButton(label, 0xFF80CBC4);
        b.setTextSize(10.5f);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private Button styledButton(String label, int textColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(textColor);
        b.setTextSize(11f);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinHeight(dp(44));
        GradientDrawable d = new GradientDrawable();
        d.setColor(0xFF172338);
        d.setCornerRadius(dp(9));
        d.setStroke(dp(1), 0x6600E5FF);
        b.setBackground(d);
        b.setPadding(dp(6), dp(6), dp(6), dp(6));
        return b;
    }

    private LinearLayout card(int strokeColor) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF101728);
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), strokeColor);
        card.setBackground(g);
        return card;
    }

    private TextView sectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFF00E5FF);
        tv.setTextSize(11f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setPadding(0, 0, 0, dp(4));
        return tv;
    }

    private TextView statusLine(LinearLayout parent, String initial) {
        TextView tv = new TextView(this);
        tv.setText(initial);
        tv.setTextColor(0xFFCFD8DC);
        tv.setTextSize(12f);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setPadding(0, dp(2), 0, dp(2));
        parent.addView(tv);
        return tv;
    }

    private LinearLayout.LayoutParams cardLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        return lp;
    }

    private LinearLayout.LayoutParams weightLp(float left, float right, float weight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, weight);
        lp.setMargins(dp(left), 0, dp(right), 0);
        return lp;
    }

    // ------------------------------------------------------------------
    // Background execution + refresh
    // ------------------------------------------------------------------

    private void runBg(Runnable r) {
        new Thread(() -> {
            try {
                if (engine == null) engine = SceneEngine.get(getApplicationContext());
                r.run();
            } catch (Throwable ignored) {}
        }, "SceneAction").start();
    }

    private void postRefresh() {
        runOnUiThread(this::refreshAsync);
    }

    private void refreshAsync() {
        new Thread(() -> {
            try {
                if (engine == null) engine = SceneEngine.get(getApplicationContext());
                final String tier = engine.tierLabel();
                final boolean root = engine.isRoot();
                final boolean ppmSupported = engine.ppmSupported();
                final boolean ppmOn = engine.ppmEnabled();
                final List<SceneEngine.PpmPolicy> policies = ppmSupported
                        ? engine.ppmPolicies() : new ArrayList<>();
                final List<SceneEngine.GedToggle> geds = engine.gedToggles();
                final int gpuLock = engine.gpuFreqLock();
                final boolean dvfs = engine.gpuDvfs();
                final int sched = engine.schedBoost();
                final int eas = engine.eas();
                final String mem = engine.memSummary();
                final String swap = engine.swapSummary();

                runOnUiThread(() -> {
                    tvTier.setText(tier + (root ? "  •  FULL CONTROL" : "  •  LIMITED"));
                    tvTier.setTextColor(root ? 0xFF69F0AE : 0xFFFFAB40);
                    tvModeStatus.setText("Last profile: " + (root
                            ? "READY — apply below" : "ROOT required to write PPM/GPU"));
                    tvPpmStatus.setText(ppmSupported
                            ? (ppmOn ? "PPM: ENABLED" : "PPM: DISABLED")
                            : "PPM: not exposed on this kernel");

                    rebuildPpmPolicies(policies, root);
                    rebuildGedToggles(geds, root);

                    tvGpuStatus.setText("GPU: " + (gpuLock > 0 ? "locked " + gpuLock + " KHz" : "DVFS free-run")
                            + "  •  DVFS " + (dvfs ? "ON" : "OFF"));
                    tvSchedStatus.setText("sched_boost: " + schedLabel(sched) + "  •  EAS: " + easLabel(eas));
                    tvMemStatus.setText("RAM: " + mem);
                    tvSwapStatus.setText("Swap: " + swap);
                });
            } catch (Throwable ignored) {}
        }, "SceneRefresh").start();
    }

    private void rebuildPpmPolicies(List<SceneEngine.PpmPolicy> policies, boolean root) {
        if (ppmList == null) return;
        ppmList.removeAllViews();
        if (policies.isEmpty()) {
            TextView tv = new TextView(this);
            tv.setText("No PPM policies reported.");
            tv.setTextColor(0xFF90A4AE);
            tv.setTextSize(11f);
            ppmList.addView(tv);
            return;
        }
        for (SceneEngine.PpmPolicy p : policies) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(3), 0, dp(3));

            TextView label = new TextView(this);
            label.setText(p.name.replace("PPM_POLICY_", ""));
            label.setTextColor(0xFFCFD8DC);
            label.setTextSize(11.5f);
            label.setTypeface(Typeface.MONOSPACE);
            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));

            Button toggle = styledButton(p.enabled ? "ON" : "OFF", p.enabled ? 0xFF69F0AE : 0xFFFF5252);
            toggle.setTextSize(10.5f);
            toggle.setEnabled(root);
            final int idx = p.index;
            final boolean next = !p.enabled;
            toggle.setOnClickListener(v -> {
                runBg(() -> engine.setPpmPolicy(idx, next));
                postRefresh();
            });
            row.addView(toggle, new LinearLayout.LayoutParams(dp(64), dp(34)));
            ppmList.addView(row);
        }
    }

    private void rebuildGedToggles(List<SceneEngine.GedToggle> geds, boolean root) {
        if (gedList == null) return;
        gedList.removeAllViews();
        if (geds.isEmpty()) {
            TextView tv = new TextView(this);
            tv.setText("GED parameters unavailable (non-MediaTek kernel or no access).");
            tv.setTextColor(0xFF90A4AE);
            tv.setTextSize(11f);
            gedList.addView(tv);
            return;
        }
        for (SceneEngine.GedToggle g : geds) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(3), 0, dp(3));

            TextView label = new TextView(this);
            label.setText(g.label + "\n" + g.node);
            label.setTextColor(0xFFCFD8DC);
            label.setTextSize(11f);
            label.setTypeface(Typeface.MONOSPACE);
            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));

            Button toggle = styledButton(g.isOn() ? "ON" : "OFF", g.isOn() ? 0xFF69F0AE : 0xFFFF5252);
            toggle.setTextSize(10.5f);
            toggle.setEnabled(root);
            final String node = g.node;
            final int next = g.isOn() ? 0 : 1;
            toggle.setOnClickListener(v -> {
                runBg(() -> engine.setGedNode(node, next));
                postRefresh();
            });
            row.addView(toggle, new LinearLayout.LayoutParams(dp(64), dp(34)));
            gedList.addView(row);
        }
    }

    // ------------------------------------------------------------------
    // Dialogs
    // ------------------------------------------------------------------

    private void showGpuFreqDialog() {
        if (engine == null || !engine.isRoot()) {
            toast("ROOT required for GPU frequency control");
            return;
        }
        List<Integer> freqs = engine.gpuFreqs();
        if (freqs.isEmpty()) {
            toast("GPU OPP table unavailable");
            return;
        }
        String[] items = new String[freqs.size() + 1];
        items[0] = "Auto (DVFS free-run)";
        for (int i = 0; i < freqs.size(); i++) {
            items[i + 1] = freqs.get(i) + " KHz";
        }
        new AlertDialog.Builder(this)
                .setTitle("Lock GPU Frequency")
                .setItems(items, (d, which) -> {
                    int target = which == 0 ? 0 : freqs.get(which - 1);
                    runBg(() -> engine.setGpuFreqLock(target));
                    toast(which == 0 ? "GPU DVFS released" : "GPU locked to " + target + " KHz");
                    postRefresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showSchedBoostDialog() {
        if (engine == null || !engine.isRoot()) {
            toast("ROOT required for scheduler control");
            return;
        }
        final int current = engine.schedBoost();
        String[] items = {"No boost (0)", "All cores (1)", "Foreground only (2)"};
        new AlertDialog.Builder(this)
                .setTitle("Sched Boost")
                .setSingleChoiceItems(items, Math.max(0, current), (d, which) -> {
                    runBg(() -> engine.setSchedBoost(which));
                    d.dismiss();
                    postRefresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showEasDialog() {
        if (engine == null || !engine.isRoot()) {
            toast("ROOT required for EAS control");
            return;
        }
        final int current = engine.eas();
        String[] items = {"HMP (0)", "EAS (1)", "Hybrid (2)"};
        new AlertDialog.Builder(this)
                .setTitle("EAS Mode")
                .setSingleChoiceItems(items, Math.max(0, current), (d, which) -> {
                    runBg(() -> engine.setEas(which));
                    d.dismiss();
                    postRefresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showFreezeDialog() {
        new Thread(() -> {
            List<String> pkgs = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            try {
                PackageManager pm = getPackageManager();
                List<ApplicationInfo> apps = pm.getInstalledApplications(0);
                Collections.sort(apps, (a, b) ->
                        String.valueOf(a.loadLabel(pm)).compareToIgnoreCase(String.valueOf(b.loadLabel(pm))));
                for (ApplicationInfo ai : apps) {
                    if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
                    if (ai.packageName.equals(getPackageName())) continue;
                    pkgs.add(ai.packageName);
                    labels.add(String.valueOf(ai.loadLabel(pm)));
                }
            } catch (Throwable ignored) {}

            final List<String> fp = pkgs;
            final List<String> fl = labels;
            runOnUiThread(() -> {
                if (fp.isEmpty()) {
                    toast("No third-party apps found");
                    return;
                }
                final String[] names = fl.toArray(new String[0]);
                final boolean[] checked = new boolean[fp.size()];
                for (int i = 0; i < fp.size(); i++) checked[i] = freezeSelection.contains(fp.get(i));

                new AlertDialog.Builder(this)
                        .setTitle("Select apps to freeze")
                        .setMultiChoiceItems(names, checked, (d, which, isChecked) -> checked[which] = isChecked)
                        .setPositiveButton("Freeze", (d, w) -> {
                            freezeSelection.clear();
                            for (int i = 0; i < fp.size(); i++) {
                                if (checked[i]) freezeSelection.add(fp.get(i));
                            }
                            runBg(() -> engine.freezeApps(new ArrayList<>(freezeSelection)));
                            toast("Freezing " + freezeSelection.size() + " app(s)");
                        })
                        .setNeutralButton("Unfreeze", (d, w) -> {
                            runBg(() -> engine.unfreezeApps(new ArrayList<>(fp)));
                            freezeSelection.clear();
                            toast("All listed apps resumed");
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });
        }, "SceneFreezeList").start();
    }

    private void showChargeDialog() {
        if (engine == null || !engine.isRoot()) {
            toast("ROOT required for charging control");
            return;
        }
        if (!engine.fastChargeSupported() && !engine.fileExists("/sys/class/power_supply/battery/battery_charging_enabled")) {
            toast("Charging nodes not exposed on this device");
            return;
        }
        final int[] values = {1000, 1500, 2000, 2500, 3000, 3500, 4000, 4500, 5000};
        String[] items = new String[values.length];
        for (int i = 0; i < values.length; i++) items[i] = values[i] + " mA";
        new AlertDialog.Builder(this)
                .setTitle("Charge Current Limit")
                .setItems(items, (d, which) -> {
                    int mA = values[which];
                    runBg(() -> engine.setChargeLimit(mA));
                    toast("Charge limit set to " + mA + " mA");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ------------------------------------------------------------------
    // Misc
    // ------------------------------------------------------------------

    private String schedLabel(int v) {
        switch (v) {
            case 0: return "no boost";
            case 1: return "all cores";
            case 2: return "foreground";
            default: return "n/a";
        }
    }

    private String easLabel(int v) {
        switch (v) {
            case 0: return "HMP";
            case 1: return "EAS";
            case 2: return "hybrid";
            default: return "n/a";
        }
    }

    private void toast(String msg) {
        runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
    }

    private void setupWindow() {
        try {
            Window w = getWindow();
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(0xFF080C1E);
            w.setNavigationBarColor(0xFF080C1E);
        } catch (Exception ignored) {}
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
