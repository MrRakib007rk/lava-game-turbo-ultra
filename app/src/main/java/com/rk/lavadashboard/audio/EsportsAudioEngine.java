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

        LinearLayout root = new LinearLayout(activityContext);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(activityContext, 20), dp(activityContext, 16), dp(activityContext, 20), dp(activityContext, 20));

        // Dark cybernetic card background
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(activityContext, 14));
        bg.setColor(0xFA0B0E14);
        bg.setStroke(dp(activityContext, 1.5f), 0xFFFF3D00);
        root.setBackground(bg);

        // 1. Header Row: Title & Close [X]
        LinearLayout headerRow = new LinearLayout(activityContext);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(0, 0, 0, dp(activityContext, 12));

        TextView tvTitle = new TextView(activityContext);
        tvTitle.setText("LAVA // 3D ESPORTS AUDIO ENGINE");
        tvTitle.setTextColor(0xFFFFFFFF);
        tvTitle.setTextSize(14f);
        tvTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tvTitle.setLayoutParams(tLp);
        headerRow.addView(tvTitle);

        TextView btnClose = new TextView(activityContext);
        btnClose.setText("X");
        btnClose.setTextColor(0xFFFF5252);
        btnClose.setTextSize(18f);
        btnClose.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        btnClose.setPadding(dp(activityContext, 8), dp(activityContext, 2), dp(activityContext, 4), dp(activityContext, 2));
        btnClose.setOnClickListener(v -> {
            com.rk.lavadashboard.haptics.HapticEngine.getInstance(activityContext).click();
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
        swBg.setCornerRadius(dp(activityContext, 8));
        swBg.setColor(0x33101826);
        swBg.setStroke(dp(activityContext, 1), 0x44CE93D8);
        masterRow.setBackground(swBg);

        TextView tvSwitchLabel = new TextView(activityContext);
        tvSwitchLabel.setText("Lava 3D Footsteps & Spatial Engine");
        tvSwitchLabel.setTextColor(0xFFE2F1F8);
        tvSwitchLabel.setTextSize(11.5f);
        tvSwitchLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tvSwitchLabel.setLayoutParams(swLp);
        masterRow.addView(tvSwitchLabel);

        Switch swEnable = new Switch(activityContext);
        swEnable.setChecked(isAudioEnabled());
        swEnable.setOnCheckedChangeListener((btn, isChecked) -> {
            com.rk.lavadashboard.haptics.HapticEngine.getInstance(activityContext).click();
            setAudioEnabled(isChecked);
            if (isChecked) {
                applyPreset(getCurrentPreset());
            }
        });
        masterRow.addView(swEnable);
        masterRow.setClickable(true);
        masterRow.setOnClickListener(v -> swEnable.toggle());
        root.addView(masterRow);

        // 3. Preset Selector Pills
        TextView tvPresets = new TextView(activityContext);
        tvPresets.setText("TACTICAL PRESETS");
        tvPresets.setTextColor(0xFF00E5FF);
        tvPresets.setTextSize(10.5f);
        tvPresets.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvPresets.setPadding(0, dp(activityContext, 14), 0, dp(activityContext, 6));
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
            b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, dp(activityContext, 36), 1.0f);
            bLp.setMargins(dp(activityContext, 2), 0, dp(activityContext, 2), 0);
            b.setLayoutParams(bLp);
            presetButtons[i] = b;

            final int finalI = i;
            b.setOnClickListener(v -> {
                com.rk.lavadashboard.haptics.HapticEngine.getInstance(activityContext).click();
                applyPreset(pIndex);
                updatePresetButtonStyles(presetButtons, getCurrentPreset(), activityContext);
                Toast.makeText(activityContext, "Applied: " + getPresetName(pIndex), Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            });
            presetRow.addView(b);
        }
        updatePresetButtonStyles(presetButtons, getCurrentPreset(), activityContext);
        root.addView(presetRow);

        // 4. Equalizer Frequency Band Explanation
        TextView tvFootstepNote = new TextView(activityContext);
        tvFootstepNote.setText("FOOTSTEP BOOST isolates footsteps, sliding & reloads in the 2.5kHz-4kHz frequency range while attenuating low-end rumbling to prevent audio masking.");
        tvFootstepNote.setTextColor(0xFF90A4AE);
        tvFootstepNote.setTextSize(10.5f);
        tvFootstepNote.setLineSpacing(dp(activityContext, 2), 1.0f);
        tvFootstepNote.setPadding(0, dp(activityContext, 12), 0, dp(activityContext, 12));
        root.addView(tvFootstepNote);

        swEnable.setOnCheckedChangeListener((buttonView, isChecked) -> {
            setAudioEnabled(isChecked);
            Toast.makeText(activityContext, isChecked ? "Footsteps Engine: ACTIVE" : "Footsteps Engine: BYPASS", Toast.LENGTH_SHORT).show();
        });

        dialog.setContentView(root);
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
                    Math.min(dp(activityContext, 460), activityContext.getResources().getDisplayMetrics().widthPixels - dp(activityContext, 32)),
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }
        dialog.show();
    }

    private static void updatePresetButtonStyles(Button[] buttons, int activePreset, Context ctx) {
        int[] presets = new int[]{PRESET_FOOTSTEPS, PRESET_CINEMATIC, PRESET_VOICE_CHAT, PRESET_BALANCED};
        for (int i = 0; i < buttons.length; i++) {
            boolean active = (presets[i] == activePreset);
            GradientDrawable btnBg = new GradientDrawable();
            btnBg.setShape(GradientDrawable.RECTANGLE);
            btnBg.setCornerRadius(dp(ctx, 6));
            btnBg.setColor(active ? 0xDDFF3D00 : 0x33101826);
            btnBg.setStroke(dp(ctx, 1), active ? 0xFFFF1744 : 0x55546E7A);
            buttons[i].setBackground(btnBg);
            buttons[i].setTextColor(active ? Color.WHITE : 0xFFB0BEC5);
        }
    }

    private static int dp(Context ctx, float val) {
        return Math.round(val * ctx.getResources().getDisplayMetrics().density);
    }
}
