package com.rk.lavadashboard.audio;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.os.Build;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import com.rk.lavadashboard.haptics.HapticEngine;
import com.rk.lavadashboard.ui.AppConfigStore;
import com.rk.lavadashboard.ui.ThemeManager;

import java.util.Locale;

/**
 * Hardware Esports Audio Engine utilizing Android AudioEffect Equalizer (Session 0)
 * specifically tuned for FPS footstep isolation and tactical audio clarity.
 */
public class EsportsAudioEngine {
    private static final String TAG = "EsportsAudioEngine";
    private static final String PREFS_NAME = "lava_audio_prefs";
    private static final String KEY_ENABLED = "audio_eq_enabled";
    private static final String KEY_PRESET = "audio_preset_index";

    public static final int PRESET_FOOTSTEPS = 0;
    public static final int PRESET_CINEMATIC = 1;
    public static final int PRESET_VOICE_CHAT = 2;
    public static final int PRESET_BALANCED = 3;
    public static final int PRESET_CUSTOM = 4;

    private static volatile EsportsAudioEngine instance;
    private final Context context;
    private final SharedPreferences prefs;

    private Equalizer equalizer;
    private LoudnessEnhancer loudnessEnhancer;
    private boolean isInitialized = false;

    private EsportsAudioEngine(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        initAudioEffects();
    }

    public static EsportsAudioEngine getInstance(Context context) {
        if (instance == null) {
            synchronized (EsportsAudioEngine.class) {
                if (instance == null) {
                    instance = new EsportsAudioEngine(context);
                }
            }
        }
        return instance;
    }

    private synchronized void initAudioEffects() {
        try {
            // Audio Session 0 = Global System Output Mix
            equalizer = new Equalizer(1000, 0);
            equalizer.setEnabled(isAudioEnabled());

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                try {
                    loudnessEnhancer = new LoudnessEnhancer(0);
                    loudnessEnhancer.setEnabled(isAudioEnabled());
                } catch (Throwable ignored) {}
            }

            isInitialized = true;
            applySavedProfile();
            Log.d(TAG, "Esports Audio Engine initialized successfully on Audio Session 0");
        } catch (Throwable t) {
            Log.w(TAG, "Audio effect session 0 initialization failed: " + t.getMessage());
            isInitialized = false;
        }
    }

    public boolean isAudioEnabled() {
        return prefs.getBoolean(KEY_ENABLED, false);
    }

    public void setAudioEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply();
        if (equalizer != null) {
            try {
                equalizer.setEnabled(enabled);
            } catch (Exception ignored) {}
        }
        if (loudnessEnhancer != null) {
            try {
                loudnessEnhancer.setEnabled(enabled);
            } catch (Exception ignored) {}
        }
        if (enabled) {
            applySavedProfile();
        }
    }

    public int getCurrentPreset() {
        return prefs.getInt(KEY_PRESET, PRESET_FOOTSTEPS);
    }

    public void applyPreset(int preset) {
        prefs.edit().putInt(KEY_PRESET, preset).apply();
        if (equalizer == null) initAudioEffects();
        if (equalizer == null) return;

        try {
            short numBands = equalizer.getNumberOfBands();
            if (numBands <= 0) return;

            short[] levels;
            int loudnessGainMb = 0;

            switch (preset) {
                case PRESET_FOOTSTEPS:
                    // Attenuate deep explosion rumble; aggressively boost footstep / reload band (2kHz - 4kHz)
                    levels = new short[]{-500, -250, 200, 850, 400};
                    loudnessGainMb = 180;
                    break;
                case PRESET_CINEMATIC:
                    // Bass impact + crisp treble
                    levels = new short[]{650, 400, 0, 250, 500};
                    loudnessGainMb = 100;
                    break;
                case PRESET_VOICE_CHAT:
                    // Vocal frequencies centered around 1kHz - 3kHz
                    levels = new short[]{-400, 100, 650, 500, 100};
                    loudnessGainMb = 120;
                    break;
                case PRESET_BALANCED:
                default:
                    levels = new short[]{0, 0, 0, 0, 0};
                    loudnessGainMb = 0;
                    break;
            }

            short minRange = equalizer.getBandLevelRange()[0];
            short maxRange = equalizer.getBandLevelRange()[1];

            for (short b = 0; b < numBands && b < levels.length; b++) {
                short clamped = (short) Math.max(minRange, Math.min(maxRange, levels[b]));
                equalizer.setBandLevel(b, clamped);
                prefs.edit().putInt("band_" + b, clamped).apply();
            }

            if (loudnessEnhancer != null) {
                try {
                    loudnessEnhancer.setTargetGain(loudnessGainMb);
                } catch (Exception ignored) {}
            }
        } catch (Throwable t) {
            Log.w(TAG, "Error applying preset: " + t.getMessage());
        }
    }

    public void setCustomBandLevel(short band, short levelMb) {
        prefs.edit().putInt(KEY_PRESET, PRESET_CUSTOM)
                .putInt("band_" + band, levelMb)
                .apply();
        if (equalizer != null) {
            try {
                short minRange = equalizer.getBandLevelRange()[0];
                short maxRange = equalizer.getBandLevelRange()[1];
                short clamped = (short) Math.max(minRange, Math.min(maxRange, levelMb));
                equalizer.setBandLevel(band, clamped);
            } catch (Exception ignored) {}
        }
    }

    public short getBandLevel(short band) {
        return (short) prefs.getInt("band_" + band, 0);
    }

    private void applySavedProfile() {
        int preset = getCurrentPreset();
        if (preset == PRESET_CUSTOM) {
            if (equalizer != null) {
                try {
                    short numBands = equalizer.getNumberOfBands();
                    for (short b = 0; b < numBands; b++) {
                        equalizer.setBandLevel(b, getBandLevel(b));
                    }
                } catch (Exception ignored) {}
            }
        } else {
            applyPreset(preset);
        }
    }

    public String getPresetName(int preset) {
        switch (preset) {
            case PRESET_FOOTSTEPS: return "Footsteps Boost (Esports Pro)";
            case PRESET_CINEMATIC: return "Cinematic & Explosions";
            case PRESET_VOICE_CHAT: return "Squad Voice Chat";
            case PRESET_CUSTOM: return "Custom Tuning";
            case PRESET_BALANCED:
            default: return "Studio Flat / Balanced";
        }
    }

    public synchronized String getHardwareProofSummary() {
        if (equalizer == null) {
            initAudioEffects();
        }
        if (equalizer == null) {
            return "DSP BLOCKED BY OS (Global session 0 rejected)";
        }
        try {
            boolean enabled = equalizer.getEnabled();
            short numBands = equalizer.getNumberOfBands();
            if (!enabled) {
                return "DSP STANDBY (Bypassed, " + numBands + " hardware bands ready)";
            }
            StringBuilder sb = new StringBuilder();
            sb.append("DSP ACTIVE (").append(numBands).append(" bands: ");
            for (short b = 0; b < numBands; b++) {
                if (b > 0) sb.append(" | ");
                int hz = equalizer.getCenterFreq(b) / 1000;
                String freqLabel = hz >= 1000
                        ? String.format(Locale.US, "%.1fkHz", hz / 1000f).replace(".0kHz", "kHz")
                        : (hz + "Hz");
                int db = Math.round(equalizer.getBandLevel(b) / 100f);
                sb.append(freqLabel).append(" ").append(db >= 0 ? "+" : "").append(db).append("dB");
            }
            sb.append(")");
            return sb.toString();
        } catch (Throwable t) {
            return "DSP BLOCKED BY OS (Global session 0 rejected)";
        }
    }

    public static void showAudioEngineDialog(Context context) {
        if (context != null) {
            getInstance(context).openAudioEqDialog(context);
        }
    }

    /**
     * Launches the Cyberpunk Lava Gaming Audio & Footsteps Enhancer interactive dialog.
     */
    public void openAudioEqDialog(Context activityContext) {
        final Dialog dialog = new Dialog(activityContext);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        int surface = ThemeManager.getSurfaceColor(activityContext);
        int cardBg = ThemeManager.getCardBackgroundColor(activityContext);
        int border = ThemeManager.getCardBorderColor(activityContext);
        int accent = ThemeManager.getAccentColor(activityContext);
        int textPrimary = ThemeManager.getTextPrimary(activityContext);
        int textSecondary = ThemeManager.getTextSecondary(activityContext);

        LinearLayout root = new LinearLayout(activityContext);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(activityContext, 18), dp(activityContext, 14), dp(activityContext, 18), dp(activityContext, 16));

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(activityContext, 16));
        bg.setColor(surface);
        bg.setStroke(dp(activityContext, 1.5f), accent);
        root.setBackground(bg);

        // 1. Header Row
        LinearLayout headerRow = new LinearLayout(activityContext);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(0, 0, 0, dp(activityContext, 10));

        TextView tvTitle = new TextView(activityContext);
        tvTitle.setText("GAME TURBO // ESPORTS AUDIO EQUALIZER");
        tvTitle.setTextColor(textPrimary);
        tvTitle.setTextSize(14f);
        tvTitle.setLetterSpacing(0.08f);
        tvTitle.setTypeface(ThemeManager.getTypeface(activityContext, Typeface.BOLD));
        headerRow.addView(tvTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView btnClose = new TextView(activityContext);
        btnClose.setText("✕");
        btnClose.setTextColor(accent);
        btnClose.setTextSize(16f);
        btnClose.setTypeface(ThemeManager.getTypeface(activityContext, Typeface.BOLD));
        btnClose.setPadding(dp(activityContext, 10), dp(activityContext, 2), dp(activityContext, 4), dp(activityContext, 2));
        btnClose.setOnClickListener(v -> {
            if (AppConfigStore.isHapticsEnabled(activityContext)) HapticEngine.getInstance(activityContext).click();
            dialog.dismiss();
        });
        headerRow.addView(btnClose);
        root.addView(headerRow);

        // 2. Master Activation Switch Row
        LinearLayout masterRow = new LinearLayout(activityContext);
        masterRow.setOrientation(LinearLayout.HORIZONTAL);
        masterRow.setGravity(Gravity.CENTER_VERTICAL);
        masterRow.setPadding(dp(activityContext, 12), dp(activityContext, 8), dp(activityContext, 12), dp(activityContext, 8));

        GradientDrawable swBg = new GradientDrawable();
        swBg.setShape(GradientDrawable.RECTANGLE);
        swBg.setCornerRadius(dp(activityContext, 10));
        swBg.setColor(cardBg);
        swBg.setStroke(dp(activityContext, 1), border);
        masterRow.setBackground(swBg);

        TextView tvSwitchLabel = new TextView(activityContext);
        tvSwitchLabel.setText("Footsteps & Tactical Audio Equalizer");
        tvSwitchLabel.setTextColor(textPrimary);
        tvSwitchLabel.setTextSize(12f);
        tvSwitchLabel.setTypeface(ThemeManager.getTypeface(activityContext, Typeface.BOLD));
        masterRow.addView(tvSwitchLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        Switch swEnable = new Switch(activityContext);
        swEnable.setChecked(isAudioEnabled());
        int swAccent = ThemeManager.getAccentColor(activityContext);
        swEnable.setThumbTintList(android.content.res.ColorStateList.valueOf(swAccent));
        swEnable.setTrackTintList(android.content.res.ColorStateList.valueOf(
                Color.argb(90, Color.red(swAccent), Color.green(swAccent), Color.blue(swAccent))));
        masterRow.addView(swEnable);
        masterRow.setClickable(true);
        masterRow.setOnClickListener(v -> swEnable.toggle());
        root.addView(masterRow);

        // 2b. Live Hardware DSP Proof Banner
        final TextView tvHardwareProof = new TextView(activityContext);
        tvHardwareProof.setTextSize(10.5f);
        tvHardwareProof.setTypeface(ThemeManager.getTypeface(activityContext, Typeface.BOLD));
        tvHardwareProof.setPadding(dp(activityContext, 10), dp(activityContext, 8), dp(activityContext, 10), dp(activityContext, 8));
        final Runnable refreshProofBanner = () -> {
            String summary = getHardwareProofSummary();
            boolean dspActive = summary.startsWith("DSP ACTIVE");
            boolean dspBlocked = summary.startsWith("DSP BLOCKED");
            int statusColor = dspActive ? 0xFF00E676 : (dspBlocked ? 0xFFFF1744 : textSecondary);
            tvHardwareProof.setText(summary);
            tvHardwareProof.setTextColor(statusColor);
            GradientDrawable proofBg = new GradientDrawable();
            proofBg.setCornerRadius(dp(activityContext, 9));
            proofBg.setColor(cardBg);
            proofBg.setStroke(dp(activityContext, 1), dspActive ? 0xFF00E676 : (dspBlocked ? 0xFFFF1744 : border));
            tvHardwareProof.setBackground(proofBg);
        };
        refreshProofBanner.run();

        LinearLayout.LayoutParams proofLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        proofLp.topMargin = dp(activityContext, 8);
        root.addView(tvHardwareProof, proofLp);

        swEnable.setOnCheckedChangeListener((btn, isChecked) -> {
            if (AppConfigStore.isHapticsEnabled(activityContext)) HapticEngine.getInstance(activityContext).click();
            setAudioEnabled(isChecked);
            AppConfigStore.setBoolean(activityContext, AppConfigStore.KEY_FOOTSTEPS_EQ, isChecked);
            if (isChecked) {
                applyPreset(getCurrentPreset());
            }
            refreshProofBanner.run();
            Toast.makeText(activityContext, isChecked ? "Audio EQ: ACTIVE" : "Audio EQ: BYPASS", Toast.LENGTH_SHORT).show();
        });

        // 3. Preset Selector Pills
        TextView tvPresets = new TextView(activityContext);
        tvPresets.setText("TACTICAL PRESETS");
        tvPresets.setTextColor(accent);
        tvPresets.setTextSize(10f);
        tvPresets.setLetterSpacing(0.10f);
        tvPresets.setTypeface(ThemeManager.getTypeface(activityContext, Typeface.BOLD));
        tvPresets.setPadding(0, dp(activityContext, 12), 0, dp(activityContext, 6));
        root.addView(tvPresets);

        LinearLayout presetRow = new LinearLayout(activityContext);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);

        int[] presets = new int[]{PRESET_FOOTSTEPS, PRESET_CINEMATIC, PRESET_VOICE_CHAT, PRESET_BALANCED};
        String[] labels = new String[]{"FOOTSTEPS", "CINEMATIC", "VOICE CHAT", "FLAT"};
        final Button[] presetButtons = new Button[presets.length];

        for (int i = 0; i < presets.length; i++) {
            final int pIndex = presets[i];
            Button b = new Button(activityContext);
            b.setText(labels[i]);
            b.setTextSize(10.5f);
            b.setAllCaps(false);
            b.setTypeface(ThemeManager.getTypeface(activityContext, Typeface.BOLD));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, dp(activityContext, 36), 1.0f);
            bLp.setMargins(dp(activityContext, 3), 0, dp(activityContext, 3), 0);
            b.setLayoutParams(bLp);
            presetButtons[i] = b;

            b.setOnClickListener(v -> {
                if (AppConfigStore.isHapticsEnabled(activityContext)) HapticEngine.getInstance(activityContext).click();
                setAudioEnabled(true);
                swEnable.setChecked(true);
                applyPreset(pIndex);
                updatePresetButtonStyles(presetButtons, getCurrentPreset(), activityContext);
                refreshProofBanner.run();
                Toast.makeText(activityContext, "Applied: " + getPresetName(pIndex), Toast.LENGTH_SHORT).show();
            });
            presetRow.addView(b);
        }
        updatePresetButtonStyles(presetButtons, getCurrentPreset(), activityContext);
        root.addView(presetRow);

        // 4. Band Explanation
        TextView tvFootstepNote = new TextView(activityContext);
        tvFootstepNote.setText("FOOTSTEP BOOST accentuates 2.5kHz–4kHz directional footsteps and reloads while reducing low-end bass masking.");
        tvFootstepNote.setTextColor(textSecondary);
        tvFootstepNote.setTextSize(10.5f);
        tvFootstepNote.setTypeface(ThemeManager.getTypeface(activityContext, Typeface.NORMAL));
        tvFootstepNote.setLineSpacing(dp(activityContext, 2), 1.0f);
        tvFootstepNote.setPadding(0, dp(activityContext, 10), 0, dp(activityContext, 2));
        root.addView(tvFootstepNote);

        android.widget.ScrollView scroll = new android.widget.ScrollView(activityContext);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(root);
        dialog.setContentView(scroll);
        if (dialog.getWindow() != null) {
            if (!(activityContext instanceof android.app.Activity)) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    dialog.getWindow().setType(android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
                } else {
                    dialog.getWindow().setType(android.view.WindowManager.LayoutParams.TYPE_SYSTEM_ALERT);
                }
            }
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    Math.min(dp(activityContext, 480), activityContext.getResources().getDisplayMetrics().widthPixels - dp(activityContext, 32)),
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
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

    private void updatePresetButtonStyles(Button[] buttons, int activePreset, Context ctx) {
        int[] presets = new int[]{PRESET_FOOTSTEPS, PRESET_CINEMATIC, PRESET_VOICE_CHAT, PRESET_BALANCED};
        int accent = ThemeManager.getAccentColor(ctx);
        int cardBg = ThemeManager.getCardBackgroundColor(ctx);
        int border = ThemeManager.getCardBorderColor(ctx);
        int textPrimary = ThemeManager.getTextPrimary(ctx);
        int onAccent = ThemeManager.getOnAccentTextColor(ctx);

        for (int i = 0; i < buttons.length; i++) {
            boolean active = (presets[i] == activePreset);
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(dp(ctx, 9));
            d.setColor(active ? accent : cardBg);
            d.setStroke(dp(ctx, 1), active ? accent : border);
            buttons[i].setBackground(d);
            buttons[i].setTextColor(active ? onAccent : textPrimary);
        }
    }

    private static int dp(Context ctx, float val) {
        return Math.round(val * ctx.getResources().getDisplayMetrics().density);
    }
}
