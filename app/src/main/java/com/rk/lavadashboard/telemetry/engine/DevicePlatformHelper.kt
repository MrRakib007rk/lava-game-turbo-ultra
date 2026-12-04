package com.rk.lavadashboard.telemetry.engine

import android.content.Context
import android.os.Build
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.util.Locale

data class CpuClusterTopology(
    val littlePolicyDir: String?,
    val bigPolicyDir: String?,
    val littlePolicyIndex: Int,
    val bigPolicyIndex: Int,
    val littleCurFreqPath: String,
    val littleFallbackCurFreqPath: String?,
    val bigCurFreqPath: String?,
    val bigFallbackCurFreqPath: String?,
    val littleMaxFreqKhz: Long,
    val bigMaxFreqKhz: Long,
    val policyCount: Int
)

private data class DiscoveredPolicy(
    val index: Int,
    val dirPath: String,
    val maxFreqKhz: Long
)

object DevicePlatformHelper {

    private const val CPUFREQ_ROOT = "/sys/devices/system/cpu/cpufreq"
    private val POLICY_NAME_REGEX = Regex("^policy(\\d+)$")

    @JvmStatic
    fun resolveDeviceLabel(): String {
        val rawManuf = Build.MANUFACTURER?.trim().orEmpty()
        val rawModel = Build.MODEL?.trim().orEmpty()
        if (rawModel.isEmpty() && rawManuf.isEmpty()) return "Android Device"
        if (rawModel.isEmpty()) return formatManufacturer(rawManuf)
        if (rawManuf.isEmpty()) return rawModel

        return if (rawModel.startsWith(rawManuf, ignoreCase = true)) {
            rawModel
        } else {
            "${formatManufacturer(rawManuf)} $rawModel"
        }
    }

    private fun formatManufacturer(raw: String): String {
        return if (raw.length <= 4 && raw.all { it.isLetterOrDigit() }) {
            raw.uppercase(Locale.US)
        } else {
            raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
        }
    }

    @JvmStatic
    fun resolveSocLabel(): String {
        val rawSoc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL?.trim().orEmpty().ifEmpty { Build.HARDWARE?.trim().orEmpty() }
        } else {
            Build.HARDWARE?.trim().orEmpty()
        }
        return when {
            rawSoc.contains("MT6878", ignoreCase = true) -> "Dimensity 7300"
            rawSoc.isNotBlank() -> rawSoc
            else -> "Unknown SoC"
        }
    }

    @JvmStatic
    fun resolveDeviceAndSocLabel(): String {
        return "${resolveDeviceLabel()} \u2022 ${resolveSocLabel()}"
    }

    /**
     * Reads a single trimmed non-empty line directly via FileReader first,
     * falling back to elevated PrivilegeManager only when available.
     */
    @JvmStatic
    fun readSysfsLineDirectFirst(context: Context?, path: String): String? {
        try {
            BufferedReader(FileReader(path)).use { br ->
                val line = br.readLine()?.trim()
                if (!line.isNullOrEmpty()) return line
            }
        } catch (_: Exception) {}

        if (context != null) {
            try {
                val pm = PrivilegeManager.getInstance(context.applicationContext)
                if (pm.isElevated) {
                    val raw = pm.readSysNode(path)?.trim()
                    if (!raw.isNullOrEmpty()) return raw
                }
            } catch (_: Throwable) {}
        }
        return null
    }

    @JvmStatic
    fun discoverCpuClusterTopology(context: Context?): CpuClusterTopology {
        val entries = mutableListOf<DiscoveredPolicy>()
        val seenIndices = HashSet<Int>()

        try {
            val dirs = File(CPUFREQ_ROOT).listFiles()
            if (dirs != null) {
                for (dir in dirs) {
                    if (!dir.isDirectory) continue
                    val match = POLICY_NAME_REGEX.matchEntire(dir.name) ?: continue
                    val idx = match.groupValues[1].toIntOrNull() ?: continue
                    if (seenIndices.add(idx)) {
                        addPolicyIfReadable(context, idx, dir.absolutePath, entries)
                    }
                }
            }
        } catch (_: Throwable) {}

        // SELinux / scoped directory-listing fallback: probe policy0..policy11 directly
        if (entries.isEmpty()) {
            for (idx in 0..11) {
                if (!seenIndices.add(idx)) continue
                addPolicyIfReadable(context, idx, "$CPUFREQ_ROOT/policy$idx", entries)
            }
        }

        if (entries.isEmpty()) {
            return CpuClusterTopology(
                littlePolicyDir = "$CPUFREQ_ROOT/policy0",
                bigPolicyDir = "$CPUFREQ_ROOT/policy4",
                littlePolicyIndex = 0,
                bigPolicyIndex = 4,
                littleCurFreqPath = "$CPUFREQ_ROOT/policy0/scaling_cur_freq",
                littleFallbackCurFreqPath = "/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq",
                bigCurFreqPath = "$CPUFREQ_ROOT/policy4/scaling_cur_freq",
                bigFallbackCurFreqPath = "/sys/devices/system/cpu/cpu4/cpufreq/scaling_cur_freq",
                littleMaxFreqKhz = 0L,
                bigMaxFreqKhz = 0L,
                policyCount = 0
            )
        }

        entries.sortWith(compareBy<DiscoveredPolicy>({ it.maxFreqKhz }, { it.index }))
        val little = entries.first()
        if (entries.size == 1) {
            return CpuClusterTopology(
                littlePolicyDir = little.dirPath,
                bigPolicyDir = null,
                littlePolicyIndex = little.index,
                bigPolicyIndex = -1,
                littleCurFreqPath = "${little.dirPath}/scaling_cur_freq",
                littleFallbackCurFreqPath = "/sys/devices/system/cpu/cpu${little.index}/cpufreq/scaling_cur_freq",
                bigCurFreqPath = null,
                bigFallbackCurFreqPath = null,
                littleMaxFreqKhz = little.maxFreqKhz,
                bigMaxFreqKhz = 0L,
                policyCount = 1
            )
        }

        val big = entries.last()
        return CpuClusterTopology(
            littlePolicyDir = little.dirPath,
            bigPolicyDir = big.dirPath,
            littlePolicyIndex = little.index,
            bigPolicyIndex = big.index,
            littleCurFreqPath = "${little.dirPath}/scaling_cur_freq",
            littleFallbackCurFreqPath = "/sys/devices/system/cpu/cpu${little.index}/cpufreq/scaling_cur_freq",
            bigCurFreqPath = "${big.dirPath}/scaling_cur_freq",
            bigFallbackCurFreqPath = "/sys/devices/system/cpu/cpu${big.index}/cpufreq/scaling_cur_freq",
            littleMaxFreqKhz = little.maxFreqKhz,
            bigMaxFreqKhz = big.maxFreqKhz,
            policyCount = entries.size
        )
    }

    private fun addPolicyIfReadable(
        context: Context?,
        idx: Int,
        dirPath: String,
        out: MutableList<DiscoveredPolicy>
    ) {
        val rawMax = readSysfsLineDirectFirst(context, "$dirPath/cpuinfo_max_freq") ?: return
        val maxKhz = rawMax.split(Regex("\\s+")).firstOrNull()?.toLongOrNull() ?: return
        if (maxKhz <= 0L) return
        out.add(DiscoveredPolicy(idx, dirPath, maxKhz))
    }
}
