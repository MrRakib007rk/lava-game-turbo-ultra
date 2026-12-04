package com.rk.lavadashboard.update

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.rk.lavadashboard.BuildConfig
import com.rk.lavadashboard.ui.AppConfigStore
import com.rk.lavadashboard.ui.ThemeManager
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val publishedAt: String,
    val minSdk: Int,
    val forceUpdate: Boolean,
    val apkUrl: String,
    val releaseUrl: String,
    val sha256: String,
    val changelog: List<String>
)

sealed class UpdateCheckResult {
    data object UpToDate : UpdateCheckResult()
    data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult()
    data class Error(val reason: String) : UpdateCheckResult()
}

object GitHubUpdateChecker {

    private const val TIMEOUT_MS = 6000
    private const val COOLDOWN_MS = 24L * 60L * 60L * 1000L
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    interface Callback {
        fun onResult(result: UpdateCheckResult)
    }

    @JvmStatic
    fun checkForUpdate(context: Context, manual: Boolean, callback: Callback) {
        if (!BuildConfig.ENABLE_GITHUB_UPDATER || BuildConfig.UPDATE_JSON_URL.isBlank()) {
            return
        }
        val appCtx = context.applicationContext

        if (!manual) {
            val lastCheckMs = AppConfigStore.getLong(appCtx, AppConfigStore.KEY_LAST_UPDATE_CHECK_MS, 0L)
            val elapsed = System.currentTimeMillis() - lastCheckMs
            if (lastCheckMs > 0L && elapsed in 0L until COOLDOWN_MS) {
                mainHandler.post { callback.onResult(UpdateCheckResult.UpToDate) }
                return
            }
        }

        val customUrl = AppConfigStore.getString(appCtx, AppConfigStore.KEY_UPDATE_URL, "").trim()
        val endpoint = if (customUrl.startsWith("https://")) customUrl else BuildConfig.UPDATE_JSON_URL
        if (endpoint.isBlank() || !endpoint.startsWith("https://")) {
            mainHandler.post { callback.onResult(UpdateCheckResult.Error("Invalid update URL")) }
            return
        }

        ioExecutor.execute {
            val result = fetchAndParse(appCtx, endpoint)
            mainHandler.post { callback.onResult(result) }
        }
    }

    @JvmStatic
    fun checkSilentlyOnLaunch(activity: Activity) {
        if (!BuildConfig.ENABLE_GITHUB_UPDATER || BuildConfig.UPDATE_JSON_URL.isBlank()) {
            return
        }
        if (activity.isFinishing || activity.isDestroyed) return

        checkForUpdate(activity, false, object : Callback {
            override fun onResult(result: UpdateCheckResult) {
                if (activity.isFinishing || activity.isDestroyed) return
                if (result is UpdateCheckResult.UpdateAvailable) {
                    val info = result.info
                    val skipped = AppConfigStore.getInt(activity, AppConfigStore.KEY_SKIPPED_UPDATE_VERSION, 0)
                    if (!info.forceUpdate && info.versionCode <= skipped) {
                        return
                    }
                    showUpdateDialog(activity, info)
                }
            }
        })
    }

    private fun fetchAndParse(appCtx: Context, endpoint: String): UpdateCheckResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "GameTurboUltra/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return UpdateCheckResult.Error("HTTP $code from release server")
            }
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            val json = JSONObject(body)

            val versionCode = json.optInt("versionCode", 0)
            val versionName = json.optString("versionName", "").trim()
            val publishedAt = json.optString("publishedAt", "").trim()
            val minSdk = json.optInt("minSdk", 26)
            val forceUpdate = json.optBoolean("forceUpdate", false)
            val apkUrl = json.optString("apkUrl", "").trim()
            val releaseUrl = json.optString("releaseUrl", "").trim()
            val sha256 = json.optString("sha256", "").trim()

            val changelogList = mutableListOf<String>()
            val arr = json.optJSONArray("changelog")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i, "").trim()
                    if (item.isNotEmpty()) changelogList.add(item)
                }
            }

            AppConfigStore.setLong(appCtx, AppConfigStore.KEY_LAST_UPDATE_CHECK_MS, System.currentTimeMillis())

            if (versionCode <= 0 || versionName.isEmpty() || !apkUrl.startsWith("https://")) {
                return UpdateCheckResult.Error("Invalid update manifest")
            }

            if (versionCode > BuildConfig.VERSION_CODE && Build.VERSION.SDK_INT >= minSdk) {
                UpdateCheckResult.UpdateAvailable(
                    UpdateInfo(
                        versionCode = versionCode,
                        versionName = versionName,
                        publishedAt = publishedAt,
                        minSdk = minSdk,
                        forceUpdate = forceUpdate,
                        apkUrl = apkUrl,
                        releaseUrl = releaseUrl,
                        sha256 = sha256,
                        changelog = changelogList
                    )
                )
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (t: Throwable) {
            UpdateCheckResult.Error(t.message ?: "Network unavailable")
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Throwable) {}
        }
    }

    @JvmStatic
    fun showUpdateDialog(activity: Activity, info: UpdateInfo) {
        if (activity.isFinishing || activity.isDestroyed) return

        val surface = ThemeManager.getSurfaceColor(activity)
        val card = ThemeManager.getCardBackgroundColor(activity)
        val border = ThemeManager.getCardBorderColor(activity)
        val accent = ThemeManager.getAccentColor(activity)
        val textPrimary = ThemeManager.getTextPrimary(activity)
        val textSecondary = ThemeManager.getTextSecondary(activity)
        val onAccent = ThemeManager.getOnAccentTextColor(activity)
        val boldFont = ThemeManager.getTypeface(activity, Typeface.BOLD)
        val regFont = ThemeManager.getTypeface(activity, Typeface.NORMAL)

        fun dp(v: Float): Int = (v * activity.resources.displayMetrics.density + 0.5f).toInt()

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18f), dp(16f), dp(18f), dp(16f))
            background = GradientDrawable().apply {
                setColor(surface)
                cornerRadius = dp(14f).toFloat()
                setStroke(dp(1.5f), accent)
            }
        }

        val header = TextView(activity).apply {
            text = "UPDATE AVAILABLE // v${info.versionName} (Build ${info.versionCode})"
            setTextColor(accent)
            textSize = 14f
            typeface = boldFont
        }
        root.addView(header)

        if (info.publishedAt.isNotEmpty()) {
            val dateTv = TextView(activity).apply {
                text = "Published: ${info.publishedAt}  •  Installed: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                setTextColor(textSecondary)
                textSize = 11f
                typeface = regFont
                setPadding(0, dp(3f), 0, dp(8f))
            }
            root.addView(dateTv)
        }

        val scroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
        }
        val changelogBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            background = GradientDrawable().apply {
                setColor(card)
                cornerRadius = dp(10f).toFloat()
                setStroke(dp(1f), border)
            }
        }
        if (info.changelog.isEmpty()) {
            changelogBox.addView(TextView(activity).apply {
                text = "- Performance and stability improvements."
                setTextColor(textPrimary)
                textSize = 12f
                typeface = regFont
            })
        } else {
            for (line in info.changelog) {
                changelogBox.addView(TextView(activity).apply {
                    text = "- $line"
                    setTextColor(textPrimary)
                    textSize = 12f
                    typeface = regFont
                    setPadding(0, dp(2f), 0, dp(2f))
                })
            }
        }
        scroll.addView(changelogBox)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8f)
        })

        if (info.sha256.isNotEmpty()) {
            val shortHash = if (info.sha256.length > 20) "${info.sha256.take(16)}...${info.sha256.takeLast(8)}" else info.sha256
            val shaTv = TextView(activity).apply {
                text = "SHA-256: $shortHash"
                setTextColor(textSecondary)
                textSize = 10.5f
                typeface = Typeface.MONOSPACE
                setPadding(0, dp(2f), 0, dp(10f))
            }
            root.addView(shaTv)
        }

        val dialog = AlertDialog.Builder(activity)
            .setView(root)
            .setCancelable(!info.forceUpdate)
            .create()

        val btnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }

        if (!info.forceUpdate) {
            val laterBtn = Button(activity).apply {
                text = "LATER"
                textSize = 11f
                typeface = boldFont
                setTextColor(textSecondary)
                background = GradientDrawable().apply {
                    setColor(card)
                    cornerRadius = dp(8f).toFloat()
                    setStroke(dp(1f), border)
                }
                setOnClickListener {
                    AppConfigStore.setInt(activity, AppConfigStore.KEY_SKIPPED_UPDATE_VERSION, info.versionCode)
                    dialog.dismiss()
                }
            }
            btnRow.addView(laterBtn, LinearLayout.LayoutParams(0, dp(38f), 1f).apply { marginEnd = dp(6f) })
        }

        if (info.releaseUrl.startsWith("https://")) {
            val relBtn = Button(activity).apply {
                text = "RELEASE PAGE"
                textSize = 11f
                typeface = boldFont
                setTextColor(textPrimary)
                background = GradientDrawable().apply {
                    setColor(card)
                    cornerRadius = dp(8f).toFloat()
                    setStroke(dp(1f), border)
                }
                setOnClickListener {
                    openExternalUrl(activity, info.releaseUrl)
                    if (!info.forceUpdate) dialog.dismiss()
                }
            }
            btnRow.addView(relBtn, LinearLayout.LayoutParams(0, dp(38f), 1.1f).apply { marginEnd = dp(6f) })
        }

        val dlBtn = Button(activity).apply {
            text = "DOWNLOAD APK"
            textSize = 11f
            typeface = boldFont
            setTextColor(onAccent)
            background = GradientDrawable().apply {
                setColor(accent)
                cornerRadius = dp(8f).toFloat()
            }
            setOnClickListener {
                openExternalUrl(activity, info.apkUrl)
                if (!info.forceUpdate) dialog.dismiss()
            }
        }
        btnRow.addView(dlBtn, LinearLayout.LayoutParams(0, dp(38f), 1.2f))

        root.addView(btnRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        dialog.window?.setBackgroundDrawableColorCompat()
        dialog.show()
    }

    private fun openExternalUrl(context: Context, url: String) {
        if (!url.startsWith("https://")) return
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
            Toast.makeText(context, "No browser found to open link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun android.view.Window.setBackgroundDrawableColorCompat() {
        setBackgroundDrawable(GradientDrawable().apply { setColor(Color.TRANSPARENT) })
    }
}
