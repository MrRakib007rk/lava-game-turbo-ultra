package com.rk.lavadashboard.intelligence

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.zip.ZipFile

/**
 * Strictly read-only static package & native library anti-cheat risk classifier.
 * Never modifies or writes to any target application file.
 */
object BanRiskClassifier {

    enum class RiskTier(val code: String, val badgeLabel: String, val guidance: String) {
        TIER_1_SAFE("TIER 1", "OFFLINE SAFE", "No anti-cheat runtime detected. All OS tuning safe."),
        TIER_2_ONLINE("TIER 2", "ONLINE", "Online title. Use OS GameManager & HUD only."),
        TIER_3_STRICT("TIER 3", "STRICT ANTI-CHEAT", "Protected anti-cheat detected. OS GameManager & overlay only -- never modify game files.")
    }

    data class RiskResult(
        val tier: RiskTier,
        val matchedSignature: String
    )

    private val STRICT_SO_SIGNATURES = arrayOf(
        "libtersafe",
        "libanogs",
        "libace",
        "libxigncode",
        "libnprotect",
        "libliapp",
        "libappsealing",
        "libeasyanticheat",
        "libtprt",
        "libgcloud"
    )

    private val STRICT_PACKAGE_PREFIXES = arrayOf(
        "com.pubg.",
        "com.tencent.ig",
        "com.activision.callofduty",
        "com.dts.freefire",
        "com.garena.",
        "com.mihoyo.",
        "com.riotgames."
    )

    private val LOCAL_EMULATOR_TOKENS = arrayOf(
        "winlator",
        "gamehub",
        "ppsspp",
        "dolphin",
        "aethersx2"
    )

    private val cache = ConcurrentHashMap<String, RiskResult>()
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    @JvmStatic
    fun classifyAsync(context: Context, packageName: String, callback: (RiskResult) -> Unit) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) {
            mainHandler.post { callback(RiskResult(RiskTier.TIER_1_SAFE, "none")) }
            return
        }

        cache[pkg]?.let { cached ->
            mainHandler.post { callback(cached) }
            return
        }

        val appCtx = context.applicationContext ?: context
        executor.execute {
            val result = inspectPackage(appCtx, pkg)
            cache[pkg] = result
            mainHandler.post { callback(result) }
        }
    }

    private fun inspectPackage(context: Context, packageName: String): RiskResult {
        val lowerPkg = packageName.lowercase(Locale.US)
        val pm = context.packageManager

        val pkgInfo = try {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        } catch (_: Throwable) {
            null
        }

        val appInfo = pkgInfo?.applicationInfo ?: try {
            pm.getApplicationInfo(packageName, 0)
        } catch (_: Throwable) {
            null
        }

        // 1. Native library directory scan (zero file modification)
        val nativeDirPath = appInfo?.nativeLibraryDir
        if (!nativeDirPath.isNullOrEmpty()) {
            val matched = scanNativeDir(File(nativeDirPath))
            if (matched != null) {
                return RiskResult(RiskTier.TIER_3_STRICT, matched)
            }
        }

        // 2. Fallback APK zip entry name scan under lib/ (zero decompression)
        val sourceApk = appInfo?.sourceDir
        if (!sourceApk.isNullOrEmpty()) {
            val matched = scanApkLibEntries(sourceApk)
            if (matched != null) {
                return RiskResult(RiskTier.TIER_3_STRICT, matched)
            }
        }

        // 3. Known strict competitive package prefixes
        for (prefix in STRICT_PACKAGE_PREFIXES) {
            if (lowerPkg.startsWith(prefix)) {
                return RiskResult(RiskTier.TIER_3_STRICT, prefix)
            }
        }

        // 4. Local offline emulators
        for (emu in LOCAL_EMULATOR_TOKENS) {
            if (lowerPkg.contains(emu)) {
                return RiskResult(RiskTier.TIER_1_SAFE, emu)
            }
        }

        // 5. INTERNET permission check
        val requested = pkgInfo?.requestedPermissions
        val hasInternet = requested?.any { it == Manifest.permission.INTERNET } == true
        return if (hasInternet) {
            RiskResult(RiskTier.TIER_2_ONLINE, Manifest.permission.INTERNET)
        } else {
            RiskResult(RiskTier.TIER_1_SAFE, "offline")
        }
    }

    private fun scanNativeDir(dir: File): String? {
        if (!dir.exists() || !dir.isDirectory) return null
        val files = dir.listFiles() ?: return null
        for (file in files) {
            val name = file.name.lowercase(Locale.US)
            for (sig in STRICT_SO_SIGNATURES) {
                if (name.contains(sig)) return sig
            }
        }
        return null
    }

    private fun scanApkLibEntries(sourceDir: String): String? {
        return try {
            ZipFile(sourceDir).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entryName = entries.nextElement().name
                    if (!entryName.startsWith("lib/")) continue
                    val lowerName = entryName.lowercase(Locale.US)
                    for (sig in STRICT_SO_SIGNATURES) {
                        if (lowerName.contains(sig)) return sig
                    }
                }
                null
            }
        } catch (_: Throwable) {
            null
        }
    }
}
