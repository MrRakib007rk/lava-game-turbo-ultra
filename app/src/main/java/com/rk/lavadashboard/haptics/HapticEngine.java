package com.rk.lavadashboard.haptics;

import android.content.Context;
import android.media.audiofx.HapticGenerator;
import android.os.Build;
import android.os.CombinedVibration;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.Log;

/**
 * Hardware-accelerated Haptic Engine for Lava // Game Turbo Ultra.
 * Uses USAGE_HARDWARE_FEEDBACK to deliver tactile feedback even if
 * touch haptics are disabled in Android system settings.
 */
public class HapticEngine {
    private static final String TAG = "LavaHapticEngine";
    private static volatile HapticEngine instance;

    private final Context context;
    private Vibrator vibrator;
    private VibratorManager vibratorManager;
    private VibrationAttributes hardwareAttributes;
    private HapticGenerator gameAudioHaptics;

    private HapticEngine(Context context) {
        this.context = context.getApplicationContext();
        initVibrator();
    }

    public static HapticEngine getInstance(Context context) {
        if (instance == null) {
            synchronized (HapticEngine.class) {
                if (instance == null) {
                    instance = new HapticEngine(context);
                }
            }
        }
        return instance;
    }

    private void initVibrator() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                vibratorManager = (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vibratorManager != null) {
                    vibrator = vibratorManager.getDefaultVibrator();
                }
            }
            if (vibrator == null) {
                vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                hardwareAttributes = new VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_HARDWARE_FEEDBACK)
                        .build();
            }
        } catch (Throwable t) {
            Log.e(TAG, "Failed to initialize Vibrator service", t);
        }
    }

    /**
     * Subtle micro-tick for 3D carousel scroll passes and subtle increments.
     */
    public void tick() {
        if (vibrator == null || !vibrator.hasVibrator()) return;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect effect = VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK);
                playEffect(effect);
            } else {
                vibrator.vibrate(10);
            }
        } catch (Throwable ignored) {
            try { vibrator.vibrate(8); } catch (Throwable ignored2) {}
        }
    }

    /**
     * Crisp tactile click for button presses, tab switches, and dialog selections.
     */
    public void click() {
        if (vibrator == null || !vibrator.hasVibrator()) return;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect effect = VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK);
                playEffect(effect);
            } else {
                vibrator.vibrate(22);
            }
        } catch (Throwable ignored) {
            try { vibrator.vibrate(18); } catch (Throwable ignored2) {}
        }
    }

    /**
     * Heavy tactile snap for Turbo mode activation and high-performance toggles.
     */
    public void heavyClick() {
        if (vibrator == null || !vibrator.hasVibrator()) return;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect effect = VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK);
                playEffect(effect);
            } else {
                vibrator.vibrate(45);
            }
        } catch (Throwable ignored) {
            try { vibrator.vibrate(35); } catch (Throwable ignored2) {}
        }
    }

    /**
     * 3D tactile gaming vibration pulse for in-game events or booster launch.
     */
    public void gameImpactPulse() {
        if (vibrator == null || !vibrator.hasVibrator()) return;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                long[] timings = new long[]{0, 25, 40, 60};
                int[] amplitudes = new int[]{0, 180, 0, 255};
                VibrationEffect effect = VibrationEffect.createWaveform(timings, amplitudes, -1);
                playEffect(effect);
            } else {
                vibrator.vibrate(new long[]{0, 25, 40, 60}, -1);
            }
        } catch (Throwable ignored) {}
    }

    /**
     * Attaches Android Audio-Coupled HapticGenerator to an audio session if supported.
     */
    public boolean attachAudioHaptics(int audioSessionId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (HapticGenerator.isAvailable()) {
                    if (gameAudioHaptics != null) {
                        gameAudioHaptics.release();
                    }
                    gameAudioHaptics = HapticGenerator.create(audioSessionId);
                    gameAudioHaptics.setEnabled(true);
                    Log.d(TAG, "Audio-Coupled HapticGenerator attached to session " + audioSessionId);
                    return true;
                }
            } catch (Throwable t) {
                Log.w(TAG, "HapticGenerator attach failed: " + t.getMessage());
            }
        }
        return false;
    }

    public void detachAudioHaptics() {
        if (gameAudioHaptics != null) {
            try {
                gameAudioHaptics.setEnabled(false);
                gameAudioHaptics.release();
            } catch (Throwable ignored) {}
            gameAudioHaptics = null;
        }
    }

    private void playEffect(VibrationEffect effect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && hardwareAttributes != null) {
            vibrator.vibrate(effect, hardwareAttributes);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(effect);
        } else {
            vibrator.vibrate(15);
        }
    }
}
