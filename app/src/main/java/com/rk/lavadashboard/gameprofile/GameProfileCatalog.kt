package com.rk.lavadashboard.gameprofile

import android.content.Context
import android.util.Log
import com.rk.lavadashboard.PerformanceGovernor
import com.rk.lavadashboard.audio.EsportsAudioEngine
import org.json.JSONArray

/**
 * Ban-safe, Dimensity 7300 (MT6878) + Mali-G615 MC2 recommendation descriptor.
 * Uses exact display Hz divisors (e.g., 45 FPS @ 90Hz, 60 FPS @ 60Hz) to eliminate frame judder.
 */
data class RecommendedPreset(
    val genreTag: String,
    val governorMode: Int,
    val refreshRate: Int,
    val renderScale: Float,
    val audioPreset: Int,
    val dndShield: Boolean,
    val inGameGuide: String
)

/**
 * Model representing a parsed catalog game profile from assets/game_profiles_top100.json.
 */
data class CatalogGameProfile(
    val packageName: String,
    val displayName: String,
    val category: String,
    val displayHz: Int,
    val targetFps: Int,
    val renderScalePct: Int,
    val targetDpi: Int,
    val governorProfile: String,
    val dndRecommended: Boolean,
    val audioPreset: String,
    val dimensityTuningNotes: String
) {
    val renderScale: Float
        get() = (renderScalePct / 100f).coerceIn(0.5f, 1.0f)

    val governorModeInt: Int
        get() = when (governorProfile.uppercase()) {
            "TURBO" -> PerformanceGovernor.MODE_TURBO
            "ECO" -> PerformanceGovernor.MODE_ECO
            else -> PerformanceGovernor.MODE_BALANCED
        }

    val audioPresetInt: Int
        get() = when (audioPreset.uppercase()) {
            "FOOTSTEPS" -> EsportsAudioEngine.PRESET_FOOTSTEPS
            "CINEMATIC" -> EsportsAudioEngine.PRESET_CINEMATIC
            "VOICE_CHAT" -> EsportsAudioEngine.PRESET_VOICE_CHAT
            else -> EsportsAudioEngine.PRESET_BALANCED
        }

    fun toRecommendedPreset(): RecommendedPreset = RecommendedPreset(
        genreTag = category,
        governorMode = governorModeInt,
        refreshRate = displayHz,
        renderScale = renderScale,
        audioPreset = audioPresetInt,
        dndShield = dndRecommended,
        inGameGuide = dimensityTuningNotes
    )
}

/**
 * High-performance, memory-cached catalog manager for 100 top Android competitive games.
 * Backed by assets/game_profiles_top100.json with zero third-party JSON dependencies.
 */
object GameProfileCatalog {
    private const val TAG = "GameProfileCatalog"
    private const val ASSET_FILE = "game_profiles_top100.json"
    private val lock = Any()

    @Volatile
    private var cachedCatalog: Map<String, CatalogGameProfile>? = null

    /**
     * Loads and caches the full 100-game catalog from assets into memory.
     * Thread-safe; subsequent lookups return from memory cache instantly.
     */
    @JvmStatic
    fun loadCatalog(context: Context): Map<String, CatalogGameProfile> {
        cachedCatalog?.let { return it }
        synchronized(lock) {
            cachedCatalog?.let { return it }
            val map = HashMap<String, CatalogGameProfile>()
            try {
                val jsonString = context.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
                val array = JSONArray(jsonString)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val profile = CatalogGameProfile(
                        packageName = obj.optString("package_name"),
                        displayName = obj.optString("display_name"),
                        category = obj.optString("category"),
                        displayHz = obj.optInt("display_hz", 90),
                        targetFps = obj.optInt("target_fps", 60),
                        renderScalePct = obj.optInt("render_scale_pct", 100),
                        targetDpi = obj.optInt("target_dpi", 480),
                        governorProfile = obj.optString("governor_profile", "BALANCED"),
                        dndRecommended = obj.optBoolean("dnd_recommended", true),
                        audioPreset = obj.optString("audio_preset", "BALANCED"),
                        dimensityTuningNotes = obj.optString("dimensity_tuning_notes")
                    )
                    if (profile.packageName.isNotBlank()) {
                        map[profile.packageName.lowercase()] = profile
                    }
                }
                Log.d(TAG, "Loaded ${map.size} game profiles from $ASSET_FILE")
            } catch (e: Exception) {
                Log.e(TAG, "Error loading $ASSET_FILE", e)
            }
            cachedCatalog = map
            return map
        }
    }

    /**
     * Retrieves the recommended profile for a package name.
     * If the title is in the 100-game catalog, returns the exact tuned preset.
     * Otherwise, applies category heuristics falling back to safe Dimensity 7300 defaults.
     */
    @JvmStatic
    fun getProfile(context: Context, packageName: String): CatalogGameProfile {
        if (packageName.isBlank()) {
            return resolveFallbackProfile("")
        }
        val catalog = loadCatalog(context)
        val key = packageName.lowercase()
        catalog[key]?.let { return it }

        return resolveFallbackProfile(packageName)
    }

    /**
     * Resolves an intelligent fallback for unlisted games using package-name heuristics.
     */
    private fun resolveFallbackProfile(packageName: String): CatalogGameProfile {
        val pkg = packageName.lowercase()
        return when {
            // Competitive FPS & Battle Royale
            pkg.contains("callofduty") || pkg.contains("activision") || pkg.contains("pubg") ||
            pkg.contains("imobile") || pkg.contains("bgmi") || pkg.contains("freefire") ||
            pkg.contains("dts") || pkg.contains("deltaforce") || pkg.contains("dfm") ||
            pkg.contains("arena") || pkg.contains("bloodstrike") || pkg.contains("standoff") ||
            pkg.contains("criticalops") || pkg.contains("combat") || pkg.contains("shooter") ||
            pkg.contains("fps") -> CatalogGameProfile(
                packageName = packageName,
                displayName = "Competitive FPS",
                category = "COMPETITIVE FPS",
                displayHz = 90,
                targetFps = 90,
                renderScalePct = 85,
                targetDpi = 480,
                governorProfile = "TURBO",
                dndRecommended = true,
                audioPreset = "FOOTSTEPS",
                dimensityTuningNotes = "In-Game: Graphics Low/Medium • Frame Rate Max/Ultra • AA Off"
            )

            // 5V5 MOBA & Action Strategy
            pkg.contains("mobile.legends") || pkg.contains("wildrift") || pkg.contains("hok") ||
            pkg.contains("moba") || pkg.contains("arenaofvalor") || pkg.contains("pokemon.unite") -> CatalogGameProfile(
                packageName = packageName,
                displayName = "5V5 MOBA",
                category = "5V5 MOBA",
                displayHz = 120,
                targetFps = 120,
                renderScalePct = 90,
                targetDpi = 480,
                governorProfile = "TURBO",
                dndRecommended = true,
                audioPreset = "VOICE_CHAT",
                dimensityTuningNotes = "In-Game: Medium/High • Ultra 120Hz Refresh • Outline On"
            )

            // Heavy 3D / Open-World RPG / Unreal Engine Titles
            pkg.contains("wuthering") || pkg.contains("genshin") || pkg.contains("honkai") ||
            pkg.contains("starrail") || pkg.contains("zenless") || pkg.contains("rpg") ||
            pkg.contains("unreal") || pkg.contains("toweroffantasy") || pkg.contains("diablo") -> CatalogGameProfile(
                packageName = packageName,
                displayName = "Heavy 3D RPG",
                category = "HEAVY 3D / UE",
                displayHz = 90,
                targetFps = 45, // 45 FPS on 90Hz clean 2:1 frame pacing
                renderScalePct = 75,
                targetDpi = 480,
                governorProfile = "BALANCED",
                dndRecommended = true,
                audioPreset = "CINEMATIC",
                dimensityTuningNotes = "In-Game: Low/Medium • 45 FPS (paired with 90Hz) • Motion Blur Off"
            )

            // Racing & High-Speed Sports
            pkg.contains("racing") || pkg.contains("asphalt") || pkg.contains("carx") ||
            pkg.contains("drift") || pkg.contains("fifa") || pkg.contains("football") ||
            pkg.contains("nfs") || pkg.contains("speed") -> CatalogGameProfile(
                packageName = packageName,
                displayName = "Racing & Sports",
                category = "RACING / SPORTS",
                displayHz = 60,
                targetFps = 60,
                renderScalePct = 90,
                targetDpi = 480,
                governorProfile = "TURBO",
                dndRecommended = true,
                audioPreset = "CINEMATIC",
                dimensityTuningNotes = "In-Game: 60 FPS • High Performance Mode • Motion Blur Off"
            )

            // Emulators & Virtualization
            pkg.contains("winlator") || pkg.contains("dolphin") || pkg.contains("ppsspp") ||
            pkg.contains("emu") || pkg.contains("aethersx2") || pkg.contains("citra") ||
            pkg.contains("retroarch") || pkg.contains("yuzu") -> CatalogGameProfile(
                packageName = packageName,
                displayName = "Emulator",
                category = "EMULATION",
                displayHz = 60,
                targetFps = 60,
                renderScalePct = 100,
                targetDpi = 480,
                governorProfile = "TURBO",
                dndRecommended = true,
                audioPreset = "BALANCED",
                dimensityTuningNotes = "In-App: 60Hz VSync • Native Scale • Close Background Apps"
            )

            // Default Balanced Dimensity 7300 Profile
            else -> CatalogGameProfile(
                packageName = packageName,
                displayName = "Esports Title",
                category = "ESPORTS BALANCED",
                displayHz = 90,
                targetFps = 60,
                renderScalePct = 100,
                targetDpi = 480,
                governorProfile = "BALANCED",
                dndRecommended = true,
                audioPreset = "BALANCED",
                dimensityTuningNotes = "In-Game: Medium Graphics • 60–90 FPS • Adaptive Brightness Locked"
            )
        }
    }
}
