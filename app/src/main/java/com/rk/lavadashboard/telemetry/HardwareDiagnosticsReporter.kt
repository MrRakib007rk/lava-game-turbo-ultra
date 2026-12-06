package com.rk.lavadashboard.telemetry

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.rk.lavadashboard.BuildConfig
import com.rk.lavadashboard.CollectorSamples
import com.rk.lavadashboard.gameprofile.SmartTuningAnalyzer
import com.rk.lavadashboard.haptics.HapticEngine
import com.rk.lavadashboard.telemetry.engine.CpuClusterTopology
import com.rk.lavadashboard.telemetry.engine.DevicePlatformHelper
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager
import com.rk.lavadashboard.ui.AppConfigStore
import com.rk.lavadashboard.ui.ThemeManager
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Strictly opt-in, zero-PII anonymous hardware and feature compatibility reporter.
 * Never transmits ANDROID_ID, emails, IP identifiers, installed games, or match logs.
 */
object HardwareDiagnosticsReporter {

    private const val REPORT_INTERVAL_MS = 7L * 24L * 60L * 60L * 1000L
    private const val HTTP_TIMEOUT_MS = 5000

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val inFlight = AtomicBoolean(false)

    @JvmStatic
    fun sendIfOptedIn(context: Context?) {
        if (context == null) return
        val appCtx = context.applicationContext
        if (!AppConfigStore.getBoolean(appCtx, AppConfigStore.KEY_DIAGNOSTICS_OPT_IN, false)) {
            return
        }

        val endpoint = BuildConfig.DIAGNOSTICS_API_URL.trim()
        if (!endpoint.startsWith("https://")) return

        val nowMs = System.currentTimeMillis()
        val lastSentMs = AppConfigStore.getLong(appCtx, AppConfigStore.KEY_DIAGNOSTICS_LAST_SENT_MS, 0L)
        val lastVersion = AppConfigStore.getInt(appCtx, AppConfigStore.KEY_DIAGNOSTICS_LAST_VERSION, 0)
        if (lastVersion == BuildConfig.VERSION_CODE && lastSentMs > 0L && (nowMs - lastSentMs) < REPORT_INTERVAL_MS) {
            return
        }

        if (!inFlight.compareAndSet(false, true)) return

        ioExecutor.execute {
            var conn: HttpURLConnection? = null
            try {
                val payloadJson = buildAnonymousPayload(appCtx).toString()
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = HTTP_TIMEOUT_MS
                    readTimeout = HTTP_TIMEOUT_MS
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("User-Agent", "GameTurboUltra/${BuildConfig.VERSION_NAME}")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payloadJson)
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    AppConfigStore.setLong(appCtx, AppConfigStore.KEY_DIAGNOSTICS_LAST_SENT_MS, System.currentTimeMillis())
                    AppConfigStore.setInt(appCtx, AppConfigStore.KEY_DIAGNOSTICS_LAST_VERSION, BuildConfig.VERSION_CODE)
                }
            } catch (_: Throwable) {
                // Fail silently so diagnostics never affect app behavior
            } finally {
                try {
                    conn?.disconnect()
                } catch (_: Throwable) {}
                inFlight.set(false)
            }
        }
    }

    private fun buildAnonymousPayload(appCtx: Context): JSONObject {
        val pm = PrivilegeManager.getInstance(appCtx)
        val shizukuActive = pm.isElevated
        val topo = DevicePlatformHelper.discoverCpuClusterTopology(appCtx)
        val bigReadable = isBigClusterReadable(appCtx, topo)
        val fpsMonitorOk = (CollectorSamples.latest() != null) || (shizukuActive && isSurfaceFlingerAccessible(pm))
        val adpfSupported = SmartTuningAnalyzer.readLiveThermalHeadroom(appCtx).label != "STD"
        val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (appCtx.getSystemService(WindowManager::class.java)?.isCrossWindowBlurEnabled == true)
        val batteryWattsReadable = isBatteryWattsReadable(appCtx)

        return JSONObject()
            .put("appVersion", BuildConfig.VERSION_NAME)
            .put("versionCode", BuildConfig.VERSION_CODE)
            .put("flavor", BuildConfig.DISTRIBUTION_CHANNEL)
            .put("manufacturer", (Build.MANUFACTURER ?: "").trim().take(64))
            .put("model", (Build.MODEL ?: "").trim().take(64))
            .put("socModel", DevicePlatformHelper.resolveSocLabel().take(64))
            .put("androidSdk", Build.VERSION.SDK_INT)
            .put("cpuPolicyCount", topo.policyCount)
            .put("cpuBigClusterReadable", bigReadable)
            .put("shizukuActive", shizukuActive)
            .put("fpsMonitorOk", fpsMonitorOk)
            .put("adpfSupported", adpfSupported)
            .put("blurSupported", blurSupported)
            .put("batteryWattsReadable", batteryWattsReadable)
    }

    private fun isBigClusterReadable(appCtx: Context, topo: CpuClusterTopology): Boolean {
        val primary = topo.bigCurFreqPath
        val fallback = topo.bigFallbackCurFreqPath
        val raw = (if (primary != null) DevicePlatformHelper.readSysfsLineDirectFirst(appCtx, primary) else null)
            ?: (if (fallback != null) DevicePlatformHelper.readSysfsLineDirectFirst(appCtx, fallback) else null)
            ?: return false
        val khz = raw.split(Regex("\\s+")).firstOrNull()?.toLongOrNull() ?: 0L
        return khz > 0L
    }

    private fun isSurfaceFlingerAccessible(pm: PrivilegeManager): Boolean {
        return try {
            val check = pm.executeShellCommand("service check SurfaceFlinger") ?: ""
            if (check.contains("found", ignoreCase = true) && !check.contains("not found", ignoreCase = true)) {
                return true
            }
            val list = pm.executeShellCommand("dumpsys SurfaceFlinger --list | head -n 1") ?: ""
            list.trim().isNotEmpty()
        } catch (_: Throwable) {
            false
        }
    }

    private fun isBatteryWattsReadable(appCtx: Context): Boolean {
        return try {
            val bm = appCtx.getSystemService(BatteryManager::class.java) ?: return false
            val ua = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (ua == Int.MIN_VALUE || ua == 0) return false
            val bat = appCtx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val mv = bat?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
            mv > 0
        } catch (_: Throwable) {
            false
        }
    }

    @JvmStatic
    fun showConsentDialogIfNeeded(activity: Activity?): Dialog? {
        if (activity == null || activity.isFinishing || activity.isDestroyed) return null
        if (!AppConfigStore.getBoolean(activity, AppConfigStore.KEY_SETUP_COMPLETED, false)) return null
        if (AppConfigStore.getBoolean(activity, AppConfigStore.KEY_DIAGNOSTICS_CONSENT_ASKED, false)) return null

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCanceledOnTouchOutside(false)

        val dm = activity.resources.displayMetrics
        val density = dm.density
        val dp18 = (18 * density).toInt()
        val dp12 = (12 * density).toInt()
        val dp10 = (10 * density).toInt()
        val dp8 = (8 * density).toInt()

        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val dialogW = Math.min((dm.widthPixels * 0.88f).toInt(), (620 * density).toInt())
            setLayout(dialogW, WindowManager.LayoutParams.WRAP_CONTENT)
        }

        val surfaceColor = ThemeManager.getSurfaceColor(activity)
        val bgColor = ThemeManager.getBackgroundColor(activity)
        val cardColor = ThemeManager.getCardBackgroundColor(activity)
        val borderColor = ThemeManager.getCardBorderColor(activity)
        val textPrimary = ThemeManager.getTextPrimary(activity)
        val textSecondary = ThemeManager.getTextSecondary(activity)
        val accentColor = ThemeManager.getAccentColor(activity)
        val onAccentColor = ThemeManager.getOnAccentTextColor(activity)
        val boldFont = ThemeManager.getTypeface(activity, Typeface.BOLD)
        val regFont = ThemeManager.getTypeface(activity, Typeface.NORMAL)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp18, dp12, dp18, dp12)
        }
        val rootBg = GradientDrawable().apply {
            setColor(surfaceColor)
            cornerRadius = 16 * density
            setStroke(Math.max(1f, 1.5f * density).toInt(), accentColor)
        }
        root.background = rootBg

        val title = TextView(activity).apply {
            text = "HELP IMPROVE HARDWARE SUPPORT?"
            setTextColor(textPrimary)
            textSize = 15.5f
            typeface = boldFont
            gravity = Gravity.CENTER
        }
        root.addView(title)

        val sub = TextView(activity).apply {
            text = "OPT-IN ANONYMOUS COMPATIBILITY CHECK"
            setTextColor(accentColor)
            textSize = 10.5f
            typeface = boldFont
            gravity = Gravity.CENTER
            setPadding(0, dp8 / 2, 0, dp10)
        }
        root.addView(sub)

        val scroll = ScrollView(activity).apply {
            isFillViewport = true
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = 12 * density
                setStroke(Math.max(1f, density).toInt(), borderColor)
            }
            setPadding(dp10, dp10, dp10, dp10)
        }
        val scrollH = Math.min((220 * density).toInt(), Math.max((110 * density).toInt(), (dm.heightPixels * 0.36f).toInt()))
        val bodyText = TextView(activity).apply {
            text = "Share one anonymous hardware compatibility report at most once per 7 days (or on app update) to help improve support across MediaTek, Snapdragon, Exynos, and Tensor phones.\n\n" +
                "SHARED:\n" +
                "- Phone manufacturer, model, chip/SoC, Android SDK version, and app version\n" +
                "- Whether CPU clusters, SurfaceFlinger FPS, ADPF thermal headroom, blur, and battery watts sensors worked\n\n" +
                "NEVER SHARED:\n" +
                "- No personal info, email, IP address, or ANDROID_ID / device ID\n" +
                "- No installed game list, usage history, or benchmark logs\n\n" +
                "This stays OFF unless you choose ALLOW ANONYMOUS DATA, and you can switch it off anytime in Settings."
            setTextColor(textPrimary)
            textSize = 11.5f
            typeface = regFont
            setLineSpacing(2.5f * density, 1.0f)
        }
        scroll.addView(bodyText)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, scrollH).apply {
            bottomMargin = dp12
        })

        val btnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val btnDecline = Button(activity).apply {
            text = "NO THANKS"
            setTextColor(textPrimary)
            textSize = 11.5f
            typeface = boldFont
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(cardColor)
                cornerRadius = 10 * density
                setStroke(Math.max(1f, density).toInt(), borderColor)
            }
            setOnClickListener {
                if (AppConfigStore.isHapticsEnabled(activity)) HapticEngine.getInstance(activity).click()
                AppConfigStore.setBoolean(activity, AppConfigStore.KEY_DIAGNOSTICS_CONSENT_ASKED, true)
                AppConfigStore.setBoolean(activity, AppConfigStore.KEY_DIAGNOSTICS_OPT_IN, false)
                dialog.dismiss()
            }
        }
        btnRow.addView(btnDecline, LinearLayout.LayoutParams(0, (40 * density).toInt(), 1f).apply {
            marginEnd = dp8 / 2
        })

        val btnAllow = Button(activity).apply {
            text = "ALLOW ANONYMOUS DATA"
            setTextColor(onAccentColor)
            textSize = 11.5f
            typeface = boldFont
            isAllCaps = false
        }
        val allowBg = GradientDrawable().apply {
            setColor(accentColor)
            cornerRadius = 10 * density
        }
        btnAllow.background = allowBg
        btnAllow.setOnClickListener {
            if (AppConfigStore.isHapticsEnabled(activity)) HapticEngine.getInstance(activity).click()
            AppConfigStore.setBoolean(activity, AppConfigStore.KEY_DIAGNOSTICS_CONSENT_ASKED, true)
            AppConfigStore.setBoolean(activity, AppConfigStore.KEY_DIAGNOSTICS_OPT_IN, true)
            sendIfOptedIn(activity)
            dialog.dismiss()
        }
        btnRow.addView(btnAllow, LinearLayout.LayoutParams(0, (40 * density).toInt(), 1f).apply {
            marginStart = dp8 / 2
        })

        root.addView(btnRow)

        val rgbAnimator: ValueAnimator? = if (ThemeManager.isRgbTheme(activity)) {
            ThemeManager.createRgbHueAnimator(activity) { anim ->
                val dyn = ThemeManager.getRgbSpectrumColor(anim.animatedValue as Float)
                rootBg.setStroke(Math.max(1f, 1.5f * density).toInt(), dyn)
                sub.setTextColor(dyn)
                allowBg.setColor(dyn)
            }
        } else null

        dialog.setOnCancelListener {
            AppConfigStore.setBoolean(activity, AppConfigStore.KEY_DIAGNOSTICS_CONSENT_ASKED, true)
            AppConfigStore.setBoolean(activity, AppConfigStore.KEY_DIAGNOSTICS_OPT_IN, false)
        }
        dialog.setOnDismissListener {
            rgbAnimator?.cancel()
        }

        dialog.setContentView(root)
        dialog.show()
        rgbAnimator?.start()
        return dialog
    }
}
