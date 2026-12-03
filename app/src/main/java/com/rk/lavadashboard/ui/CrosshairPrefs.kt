package com.rk.lavadashboard.ui

import android.content.Context

/**
 * Per-game crosshair configuration persisted in SharedPreferences.
 */
data class CrosshairConfig(
    @JvmField val style: Int = CrosshairPrefs.STYLE_CLASSIC_CROSS,
    @JvmField val sizeDp: Float = 18f,
    @JvmField val thicknessDp: Float = 2f,
    @JvmField val gapDp: Float = 4f,
    @JvmField val alpha: Float = 0.90f,
    @JvmField val colorInt: Int = 0xFF00E676.toInt(),
    @JvmField val offsetX: Int = 0,
    @JvmField val offsetY: Int = 0
) {
    fun clamped(): CrosshairConfig = copy(
        style = style.coerceIn(CrosshairPrefs.STYLE_DOT, CrosshairPrefs.STYLE_SNIPER_T),
        sizeDp = sizeDp.coerceIn(8f, 44f),
        thicknessDp = thicknessDp.coerceIn(1f, 5f),
        gapDp = gapDp.coerceIn(0f, 14f),
        alpha = alpha.coerceIn(0.25f, 1.0f),
        offsetX = offsetX.coerceIn(-60, 60),
        offsetY = offsetY.coerceIn(-60, 60)
    )
}

object CrosshairPrefs {

    private const val PREFS_NAME = "revcore_crosshair_prefs"
    private const val DEFAULT_KEY = "default"

    const val STYLE_DOT = 0
    const val STYLE_CLASSIC_CROSS = 1
    const val STYLE_CIRCLE_DOT = 2
    const val STYLE_SNIPER_T = 3

    @JvmField
    val PRESET_COLORS = intArrayOf(
        0xFF00E676.toInt(), // Neon Green
        0xFFFF1744.toInt(), // Crimson Red
        0xFF00E5FF.toInt(), // Cyan
        0xFFFFEA00.toInt(), // Tactical Yellow
        0xFFFFFFFF.toInt()  // Pure White
    )

    private fun keyPrefix(pkg: String?): String {
        val clean = pkg?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_KEY
        return "ch_${clean}_"
    }

    @JvmStatic
    fun load(context: Context, pkg: String?): CrosshairConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val p = keyPrefix(pkg)
        return CrosshairConfig(
            style = prefs.getInt("${p}style", STYLE_CLASSIC_CROSS),
            sizeDp = prefs.getFloat("${p}sizeDp", 18f),
            thicknessDp = prefs.getFloat("${p}thicknessDp", 2f),
            gapDp = prefs.getFloat("${p}gapDp", 4f),
            alpha = prefs.getFloat("${p}alpha", 0.90f),
            colorInt = prefs.getInt("${p}colorInt", 0xFF00E676.toInt()),
            offsetX = prefs.getInt("${p}offsetX", 0),
            offsetY = prefs.getInt("${p}offsetY", 0)
        ).clamped()
    }

    @JvmStatic
    fun save(context: Context, pkg: String?, config: CrosshairConfig) {
        val c = config.clamped()
        val p = keyPrefix(pkg)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("${p}style", c.style)
            .putFloat("${p}sizeDp", c.sizeDp)
            .putFloat("${p}thicknessDp", c.thicknessDp)
            .putFloat("${p}gapDp", c.gapDp)
            .putFloat("${p}alpha", c.alpha)
            .putInt("${p}colorInt", c.colorInt)
            .putInt("${p}offsetX", c.offsetX)
            .putInt("${p}offsetY", c.offsetY)
            .apply()
    }

    @JvmStatic
    fun resetOffset(context: Context, pkg: String?): CrosshairConfig {
        val updated = load(context, pkg).copy(offsetX = 0, offsetY = 0)
        save(context, pkg, updated)
        return updated
    }
}
