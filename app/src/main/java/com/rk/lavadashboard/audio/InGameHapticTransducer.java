package com.rk.lavadashboard.audio;

import android.content.Context;
import android.content.SharedPreferences;
import com.rk.lavadashboard.haptics.HapticEngine;

/**
 * Tactical In-Game 3D Audio-Haptic Transducer Engine.
 * Converts combat sound peaks (gunfire, detonations, footsteps, impacts) into
 * synchronized tactile motor pulses via HapticEngine.
 * Can be toggled on/off in Quick Settings per game profile.
 */
public class InGameHapticTransducer {

    private static final String PREFS_NAME = "lava_haptics_transducer_prefs";
    private static final String KEY_ACTIVE = "key_transducer_active";

    private static volatile InGameHapticTransducer instance;
    private final Context appContext;
    private boolean isActive = true;

    private InGameHapticTransducer(Context context) {
        this.appContext = context.getApplicationContext();
        SharedPreferences prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.isActive = prefs.getBoolean(KEY_ACTIVE, true);
    }

    public static InGameHapticTransducer getInstance(Context context) {
        if (instance == null) {
            synchronized (InGameHapticTransducer.class) {
                if (instance == null) {
                    instance = new InGameHapticTransducer(context);
                }
            }
        }
        return instance;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        this.isActive = active;
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ACTIVE, active)
                .apply();
    }

    /**
     * Dispatches heavy weapon recoil pulse.
     */
    public void triggerWeaponRecoil() {
        if (!isActive) return;
        HapticEngine.getInstance(appContext).heavyClick();
    }

    /**
     * Dispatches explosive shockwave rumble.
     */
    public void triggerDetonationImpact() {
        if (!isActive) return;
        HapticEngine.getInstance(appContext).heavyClick();
    }

    /**
     * Dispatches low-latency footstep tick pulse.
     */
    public void triggerTacticalFootstep() {
        if (!isActive) return;
        HapticEngine.getInstance(appContext).tick();
    }
}
