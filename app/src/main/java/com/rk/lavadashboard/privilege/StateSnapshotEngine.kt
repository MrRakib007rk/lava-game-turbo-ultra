package com.rk.lavadashboard.privilege

import android.app.NotificationManager
import android.content.Context
import android.provider.Settings
import android.util.Log
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager
import com.rk.lavadashboard.ui.AppConfigStore
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/**
 * Crash-safe atomic OS-state snapshot engine.
 * Persists active boost flags to internal storage before modifying system state
 * so abnormal termination or force-kills are cleanly recovered on next launch.
 */
object StateSnapshotEngine {

    private const val TAG = "StateSnapshotEngine"
    private const val SNAPSHOT_FILE = "revcore_state_snapshot.json"
    private const val SNAPSHOT_TMP = "revcore_state_snapshot.json.tmp"

    private val snapshotLock = Any()
    private val restoreExecutor = Executors.newSingleThreadExecutor()

    private data class SnapshotState(
        val dirty: Boolean = false,
        val timestampMs: Long = 0L,
        val activePkg: String = "",
        val dpiModified: Boolean = false,
        val originalBrightnessMode: Int = Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
        val brightnessModified: Boolean = false,
        val dndModified: Boolean = false,
        val netPolicyModified: Boolean = false,
        val gameModeModified: Boolean = false
    )

    @JvmStatic
    fun captureBeforeBoost(
        context: Context,
        pkg: String,
        dpiChanged: Boolean,
        brightnessChanged: Boolean,
        dndChanged: Boolean,
        netPolicyChanged: Boolean,
        gameModeChanged: Boolean
    ) {
        val appCtx = context.applicationContext ?: context
        val cleanPkg = pkg.trim()
        synchronized(snapshotLock) {
            val existing = readSnapshotLocked(appCtx)
            val preserveExisting = existing != null && existing.dirty &&
                (cleanPkg.isEmpty() || existing.activePkg == cleanPkg || existing.activePkg.isEmpty())

            val resolvedPkg = when {
                cleanPkg.isNotEmpty() -> cleanPkg
                existing != null && existing.dirty -> existing.activePkg
                else -> ""
            }

            val baseBrightnessMode = if (preserveExisting && existing != null) {
                existing.originalBrightnessMode
            } else {
                readBrightnessModeSafe(appCtx)
            }

            val next = SnapshotState(
                dirty = true,
                timestampMs = System.currentTimeMillis(),
                activePkg = resolvedPkg,
                dpiModified = dpiChanged || (preserveExisting && existing?.dpiModified == true),
                originalBrightnessMode = baseBrightnessMode,
                brightnessModified = brightnessChanged || (preserveExisting && existing?.brightnessModified == true),
                dndModified = dndChanged || (preserveExisting && existing?.dndModified == true),
                netPolicyModified = netPolicyChanged || (preserveExisting && existing?.netPolicyModified == true),
                gameModeModified = gameModeChanged || (preserveExisting && existing?.gameModeModified == true)
            )
            writeSnapshotAtomicLocked(appCtx, next)
        }
    }

    @JvmStatic
    fun markCleanExit(context: Context) {
        val appCtx = context.applicationContext ?: context
        synchronized(snapshotLock) {
            writeSnapshotAtomicLocked(appCtx, SnapshotState(dirty = false))
        }
    }

    @JvmStatic
    fun restoreIfDirtyAsync(context: Context) {
        val appCtx = context.applicationContext ?: context
        restoreExecutor.execute {
            val snap = synchronized(snapshotLock) { readSnapshotLocked(appCtx) } ?: return@execute
            if (!snap.dirty) return@execute

            Log.i(TAG, "Dirty snapshot detected (pkg=${snap.activePkg}); restoring system state")

            if (snap.brightnessModified) {
                restoreBrightnessSafe(appCtx, snap.originalBrightnessMode)
            }

            if (snap.dndModified) {
                restoreDndSafe(appCtx)
            }

            val pm = PrivilegeManager.getInstance(appCtx)
            if (pm.isElevated) {
                if (snap.dpiModified) {
                    pm.executeShellCommand("wm density reset")
                }
                if (snap.netPolicyModified) {
                    pm.executeShellCommand("cmd netpolicy set restrict-background false")
                    AppConfigStore.setBoolean(appCtx, AppConfigStore.KEY_BG_NET_SHIELD, false)
                }
                if (snap.gameModeModified && snap.activePkg.isNotEmpty()) {
                    pm.executeShellCommand("cmd game mode standard ${snap.activePkg}")
                }
            }

            synchronized(snapshotLock) {
                writeSnapshotAtomicLocked(appCtx, SnapshotState(dirty = false))
            }
            Log.i(TAG, "Dirty snapshot recovery complete for pkg=${snap.activePkg}")
        }
    }

    /**
     * Fast synchronous restore for non-shell settings during uncaught exception handling.
     * Deliberately leaves the snapshot marked dirty so elevated shell items recover on relaunch.
     */
    @JvmStatic
    fun emergencyRestoreBasicState(context: Context) {
        val appCtx = context.applicationContext ?: context
        val snap = synchronized(snapshotLock) { readSnapshotLocked(appCtx) } ?: return
        if (!snap.dirty) return

        if (snap.brightnessModified) {
            restoreBrightnessSafe(appCtx, snap.originalBrightnessMode)
        }
        if (snap.dndModified) {
            restoreDndSafe(appCtx)
        }
    }

    private fun readBrightnessModeSafe(context: Context): Int {
        return try {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE
            )
        } catch (_: Throwable) {
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }
    }

    private fun restoreBrightnessSafe(context: Context, mode: Int) {
        try {
            if (Settings.System.canWrite(context)) {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    mode
                )
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to restore brightness mode", t)
        }
    }

    private fun restoreDndSafe(context: Context) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm != null && nm.isNotificationPolicyAccessGranted) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to restore DND interruption filter", t)
        }
    }

    private fun readSnapshotLocked(context: Context): SnapshotState? {
        val file = File(context.filesDir, SNAPSHOT_FILE)
        if (!file.exists()) return null
        return try {
            val raw = file.readText(Charsets.UTF_8)
            val json = JSONObject(raw)
            SnapshotState(
                dirty = json.optBoolean("dirty", false),
                timestampMs = json.optLong("timestampMs", 0L),
                activePkg = json.optString("activePkg", ""),
                dpiModified = json.optBoolean("dpiModified", false),
                originalBrightnessMode = json.optInt(
                    "originalBrightnessMode",
                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                ),
                brightnessModified = json.optBoolean("brightnessModified", false),
                dndModified = json.optBoolean("dndModified", false),
                netPolicyModified = json.optBoolean("netPolicyModified", false),
                gameModeModified = json.optBoolean("gameModeModified", false)
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to parse state snapshot", t)
            null
        }
    }

    private fun writeSnapshotAtomicLocked(context: Context, state: SnapshotState) {
        try {
            val json = JSONObject().apply {
                put("dirty", state.dirty)
                put("timestampMs", state.timestampMs)
                put("activePkg", state.activePkg)
                put("dpiModified", state.dpiModified)
                put("originalBrightnessMode", state.originalBrightnessMode)
                put("brightnessModified", state.brightnessModified)
                put("dndModified", state.dndModified)
                put("netPolicyModified", state.netPolicyModified)
                put("gameModeModified", state.gameModeModified)
            }
            val tmpFile = File(context.filesDir, SNAPSHOT_TMP)
            val targetFile = File(context.filesDir, SNAPSHOT_FILE)
            tmpFile.writeText(json.toString(), Charsets.UTF_8)
            if (!tmpFile.renameTo(targetFile)) {
                targetFile.writeText(json.toString(), Charsets.UTF_8)
                tmpFile.delete()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to persist state snapshot", t)
        }
    }
}
