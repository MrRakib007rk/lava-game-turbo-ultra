package com.rk.lavadashboard.gameprofile

import android.content.Context
import android.content.SharedPreferences
import com.rk.lavadashboard.PerformanceGovernor
import com.rk.lavadashboard.audio.EsportsAudioEngine
import com.rk.lavadashboard.audio.InGameHapticTransducer
import com.rk.lavadashboard.display.GamingDpiManager

data class GameProfile(
    val packageName: String,
    val title: String,
    val refreshRate: Int = 120, // 60, 90, 120
    val dpi: Int = 480, // 360, 420, 480, 540, 600
    val fsrScale: Float = 0.85f, // 1.0, 0.90, 0.85, 0.75
    val governorMode: Int = PerformanceGovernor.MODE_TURBO, // Turbo, Balanced, Eco
    val touchBoost: Boolean = true,
    val fpsgoLock: Boolean = true,
    val dndShield: Boolean = true,
    val audioPreset: Int = EsportsAudioEngine.PRESET_FOOTSTEPS,
    val hapticTransducer: Boolean = true,
    val hyperEngineBoost: Boolean = true
)

object GameProfileManager {
    private const val PREFS_PREFIX = "lava_profile_"

    fun loadProfile(context: Context, packageName: String, title: String): GameProfile {
        val prefs: SharedPreferences = context.getSharedPreferences(PREFS_PREFIX + packageName, Context.MODE_PRIVATE)
        return GameProfile(
            packageName = packageName,
            title = title,
            refreshRate = prefs.getInt("refresh_rate", 120),
            dpi = prefs.getInt("dpi", GamingDpiManager.DEFAULT_DPI),
            fsrScale = prefs.getFloat("fsr_scale", 0.85f),
            governorMode = prefs.getInt("governor_mode", PerformanceGovernor.MODE_TURBO),
            touchBoost = prefs.getBoolean("touch_boost", true),
            fpsgoLock = prefs.getBoolean("fpsgo_lock", true),
            dndShield = prefs.getBoolean("dnd_shield", true),
            audioPreset = prefs.getInt("audio_preset", EsportsAudioEngine.PRESET_FOOTSTEPS),
            hapticTransducer = prefs.getBoolean("haptic_transducer", true),
            hyperEngineBoost = prefs.getBoolean("hyper_engine_boost", true)
        )
    }

    fun saveProfile(context: Context, profile: GameProfile) {
        val prefs = context.getSharedPreferences(PREFS_PREFIX + profile.packageName, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt("refresh_rate", profile.refreshRate)
            .putInt("dpi", profile.dpi)
            .putFloat("fsr_scale", profile.fsrScale)
            .putInt("governor_mode", profile.governorMode)
            .putBoolean("touch_boost", profile.touchBoost)
            .putBoolean("fpsgo_lock", profile.fpsgoLock)
            .putBoolean("dnd_shield", profile.dndShield)
            .putInt("audio_preset", profile.audioPreset)
            .putBoolean("haptic_transducer", profile.hapticTransducer)
            .putBoolean("hyper_engine_boost", profile.hyperEngineBoost)
            .apply()
    }

    fun applyProfile(context: Context, profile: GameProfile) {
        // 1. Hardware Performance Mode
        PerformanceGovernor.setMode(context, profile.governorMode)

        // 2. Gaming DPI / FOV
        GamingDpiManager.applyDpi(context, profile.dpi)

        // 3. FSR Render Downscale
        if (profile.fsrScale < 0.99f) {
            PerformanceGovernor.setDownscaleLevel(context, profile.packageName, profile.fsrScale)
        } else {
            PerformanceGovernor.setDownscaleActive(context, profile.packageName, false)
        }

        // 4. Touch Boost
        PerformanceGovernor.setTouchBoostActive(context, profile.touchBoost)

        // 5. FPSGO Kernel Lock
        PerformanceGovernor.setFpsgoLockActive(context, profile.packageName, profile.fpsgoLock)

        // 6. Audio Footstep Enhancer
        val audio = EsportsAudioEngine.getInstance(context)
        if (profile.audioPreset >= 0) {
            audio.isAudioEnabled = true
            audio.applyPreset(profile.audioPreset)
        } else {
            audio.isAudioEnabled = false
        }

        // 7. MediaTek HyperEngine Acceleration & DuraSpeed
        PerformanceGovernor.setHyperEngineBoostActive(context, profile.hyperEngineBoost)

        // 8. In-Game 3D Audio-Haptic Transducer
        InGameHapticTransducer.getInstance(context).setActive(profile.hapticTransducer)
    }
}
