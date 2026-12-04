package com.rk.lavadashboard.billing

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Base64
import com.rk.lavadashboard.BuildConfig
import com.rk.lavadashboard.ui.AppConfigStore
import com.rk.lavadashboard.ui.ProUnlockActivity
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.Executors
import kotlin.math.max

sealed class EntitlementState {
    data class ProLifetime(val licenseId: String) : EntitlementState()
    data class TrialActive(val daysRemaining: Int) : EntitlementState()
    data object TrialExpired : EntitlementState()
}

sealed class ActivationResult {
    data class Activated(val licenseId: String) : ActivationResult()
    data class Invalid(val reason: String) : ActivationResult()
}

object EntitlementManager {

    const val TRIAL_DAYS = 30
    const val DEV_OVERRIDE_REAL = 0
    const val DEV_OVERRIDE_FORCE_PRO = 1
    const val DEV_OVERRIDE_SIMULATE_DAY_28 = 2
    const val DEV_OVERRIDE_SIMULATE_EXPIRED = 3
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val SYNC_INTERVAL_MS = 12L * 60L * 60L * 1000L
    private const val HTTP_TIMEOUT_MS = 5000
    private const val KEY_PREFIX = "LGTU1"

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var cachedKey: String? = null

    @Volatile
    private var cachedSpki: String? = null

    @Volatile
    private var cachedLicenseId: String? = null

    interface ClaimCallback {
        fun onResult(result: ActivationResult)
    }

    @JvmStatic
    fun getEntitlementState(context: Context): EntitlementState {
        val appCtx = context.applicationContext
        if (BuildConfig.DEBUG) {
            when (AppConfigStore.getInt(appCtx, AppConfigStore.KEY_DEV_ENTITLEMENT_OVERRIDE, DEV_OVERRIDE_REAL)) {
                DEV_OVERRIDE_FORCE_PRO -> return EntitlementState.ProLifetime("DEV-DEBUG-PRO")
                DEV_OVERRIDE_SIMULATE_DAY_28 -> return EntitlementState.TrialActive(2)
                DEV_OVERRIDE_SIMULATE_EXPIRED -> return EntitlementState.TrialExpired
            }
        }
        val savedKey = AppConfigStore.getString(appCtx, AppConfigStore.KEY_PRO_LICENSE_KEY, "").trim()
        val spki = BuildConfig.LICENSE_PUBLIC_KEY_SPKI_B64.trim()

        if (savedKey.isNotEmpty() && spki.isNotEmpty()) {
            if (savedKey == cachedKey && spki == cachedSpki && !cachedLicenseId.isNullOrEmpty()) {
                return EntitlementState.ProLifetime(cachedLicenseId!!)
            }
            val verifiedId = verifyLicenseKeyWithPublicKey(savedKey, spki)
            if (verifiedId != null) {
                cachedKey = savedKey
                cachedSpki = spki
                cachedLicenseId = verifiedId
                return EntitlementState.ProLifetime(verifiedId)
            }
        }

        val nowMs = System.currentTimeMillis()
        val installMs = getPackageInstallTimeMs(appCtx)
        val storedFirst = AppConfigStore.getLong(appCtx, AppConfigStore.KEY_TRIAL_FIRST_SEEN_MS, 0L)
        val firstSeenMs = minPositive(storedFirst, installMs, nowMs)
        if (firstSeenMs > 0L && (storedFirst <= 0L || firstSeenMs < storedFirst)) {
            AppConfigStore.setLong(appCtx, AppConfigStore.KEY_TRIAL_FIRST_SEEN_MS, firstSeenMs)
        }

        val storedMax = AppConfigStore.getLong(appCtx, AppConfigStore.KEY_TRIAL_MAX_SEEN_MS, 0L)
        val effectiveNow = max(nowMs, storedMax)
        if (nowMs > storedMax) {
            AppConfigStore.setLong(appCtx, AppConfigStore.KEY_TRIAL_MAX_SEEN_MS, nowMs)
        }

        val totalTrialMs = TRIAL_DAYS * DAY_MS
        val elapsedMs = max(0L, effectiveNow - firstSeenMs)
        val remainingMs = max(0L, totalTrialMs - elapsedMs)
        return if (remainingMs <= 0L) {
            EntitlementState.TrialExpired
        } else {
            val days = ((remainingMs + DAY_MS - 1L) / DAY_MS).toInt().coerceIn(1, TRIAL_DAYS)
            EntitlementState.TrialActive(days)
        }
    }

    @JvmStatic
    fun isProOrTrialActive(context: Context): Boolean {
        return getEntitlementState(context) !is EntitlementState.TrialExpired
    }

    @JvmStatic
    fun openUnlockScreen(context: Context) {
        try {
            val intent = Intent(context, ProUnlockActivity::class.java).apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
        } catch (_: Throwable) {}
    }

    @JvmStatic
    fun activateLicenseKey(context: Context, rawKey: String): ActivationResult {
        val spki = BuildConfig.LICENSE_PUBLIC_KEY_SPKI_B64.trim()
        if (spki.isEmpty()) {
            return ActivationResult.Invalid("License public key is not configured in this build")
        }
        val key = rawKey.trim()
        if (key.isEmpty()) {
            return ActivationResult.Invalid("Enter a valid LGTU1 license key")
        }
        val licenseId = verifyLicenseKeyWithPublicKey(key, spki)
            ?: return ActivationResult.Invalid("Invalid or tampered license key signature")

        val appCtx = context.applicationContext
        AppConfigStore.setString(appCtx, AppConfigStore.KEY_PRO_LICENSE_KEY, key)
        AppConfigStore.setString(appCtx, AppConfigStore.KEY_PRO_LICENSE_ID, licenseId)
        if (BuildConfig.DEBUG) {
            AppConfigStore.setInt(appCtx, AppConfigStore.KEY_DEV_ENTITLEMENT_OVERRIDE, DEV_OVERRIDE_REAL)
        }
        cachedKey = key
        cachedSpki = spki
        cachedLicenseId = licenseId
        return ActivationResult.Activated(licenseId)
    }

    @JvmStatic
    fun syncTrialWithServer(context: Context) {
        val appCtx = context.applicationContext
        // Ensure local firstSeen/maxSeen markers are initialized immediately
        getEntitlementState(appCtx)

        if (!BuildConfig.ENABLE_EXTERNAL_PAYMENT || BuildConfig.LICENSE_API_URL.isBlank()) {
            return
        }
        val baseUrl = BuildConfig.LICENSE_API_URL.trim().trimEnd('/')
        if (!baseUrl.startsWith("https://")) return

        val lastSync = AppConfigStore.getLong(appCtx, AppConfigStore.KEY_TRIAL_LAST_SYNC_MS, 0L)
        val nowMs = System.currentTimeMillis()
        if (lastSync > 0L && (nowMs - lastSync) in 0L until SYNC_INTERVAL_MS) {
            return
        }

        ioExecutor.execute {
            var conn: HttpURLConnection? = null
            try {
                val deviceHash = computeDeviceHash(appCtx)
                val bodyJson = JSONObject().put("deviceHash", deviceHash).toString()
                conn = (URL("$baseUrl/v1/trial/sync").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = HTTP_TIMEOUT_MS
                    readTimeout = HTTP_TIMEOUT_MS
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("User-Agent", "GameTurboUltra/${BuildConfig.VERSION_NAME}")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(bodyJson) }
                val code = conn.responseCode
                if (code in 200..299) {
                    val respText = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                    val json = JSONObject(respText)
                    val serverFirst = json.optLong("firstSeenUtcMs", 0L)
                    val serverNow = json.optLong("serverUtcMs", 0L)

                    val storedFirst = AppConfigStore.getLong(appCtx, AppConfigStore.KEY_TRIAL_FIRST_SEEN_MS, 0L)
                    val pinnedFirst = minPositive(storedFirst, serverFirst)
                    if (pinnedFirst > 0L) {
                        AppConfigStore.setLong(appCtx, AppConfigStore.KEY_TRIAL_FIRST_SEEN_MS, pinnedFirst)
                    }

                    val storedMax = AppConfigStore.getLong(appCtx, AppConfigStore.KEY_TRIAL_MAX_SEEN_MS, 0L)
                    if (serverNow > storedMax) {
                        AppConfigStore.setLong(appCtx, AppConfigStore.KEY_TRIAL_MAX_SEEN_MS, serverNow)
                    }
                    AppConfigStore.setLong(appCtx, AppConfigStore.KEY_TRIAL_LAST_SYNC_MS, System.currentTimeMillis())
                }
            } catch (_: Throwable) {
                // Offline fallback remains active automatically
            } finally {
                try {
                    conn?.disconnect()
                } catch (_: Throwable) {}
            }
        }
    }

    @JvmStatic
    fun claimLicense(context: Context, paymentId: String, email: String, callback: ClaimCallback) {
        if (!BuildConfig.ENABLE_EXTERNAL_PAYMENT) {
            mainHandler.post { callback.onResult(ActivationResult.Invalid("External licensing is disabled in this edition")) }
            return
        }
        val baseUrl = BuildConfig.LICENSE_API_URL.trim().trimEnd('/')
        if (!baseUrl.startsWith("https://")) {
            mainHandler.post { callback.onResult(ActivationResult.Invalid("License server URL is not configured yet")) }
            return
        }
        val cleanId = paymentId.trim()
        val cleanEmail = email.trim().lowercase()
        if (cleanId.isEmpty() || cleanEmail.isEmpty()) {
            mainHandler.post { callback.onResult(ActivationResult.Invalid("Payment ID and email are required")) }
            return
        }

        val appCtx = context.applicationContext
        ioExecutor.execute {
            var conn: HttpURLConnection? = null
            val res: ActivationResult = try {
                val reqJson = JSONObject()
                    .put("paymentId", cleanId)
                    .put("email", cleanEmail)
                    .toString()
                conn = (URL("$baseUrl/v1/license/claim").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = HTTP_TIMEOUT_MS
                    readTimeout = HTTP_TIMEOUT_MS
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("User-Agent", "GameTurboUltra/${BuildConfig.VERSION_NAME}")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(reqJson) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val respText = if (stream != null) {
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
                } else ""
                if (code in 200..299) {
                    val licenseKey = JSONObject(respText).optString("licenseKey", "").trim()
                    if (licenseKey.isNotEmpty()) {
                        activateLicenseKey(appCtx, licenseKey)
                    } else {
                        ActivationResult.Invalid("Server response missing licenseKey")
                    }
                } else {
                    val errMsg = try {
                        JSONObject(respText).optString("error", "").ifEmpty { "HTTP $code" }
                    } catch (_: Throwable) {
                        "HTTP $code"
                    }
                    ActivationResult.Invalid(errMsg)
                }
            } catch (t: Throwable) {
                ActivationResult.Invalid(t.message ?: "Network unavailable")
            } finally {
                try {
                    conn?.disconnect()
                } catch (_: Throwable) {}
            }
            mainHandler.post { callback.onResult(res) }
        }
    }

    internal fun verifyLicenseKeyWithPublicKey(rawKey: String, publicKeySpkiB64: String): String? {
        if (rawKey.isBlank() || publicKeySpkiB64.isBlank()) return null
        val parts = rawKey.trim().split('.')
        if (parts.size != 3 || parts[0] != KEY_PREFIX) return null
        val payloadB64 = parts[1]
        val sigB64 = parts[2]
        if (payloadB64.isEmpty() || sigB64.isEmpty()) return null

        return try {
            val payloadBytes = Base64.decode(payloadB64, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val rawSig = Base64.decode(sigB64, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val derSig = p1363ToDer(rawSig) ?: return null

            val spkiBytes = Base64.decode(publicKeySpkiB64.trim(), Base64.DEFAULT)
            val publicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(spkiBytes))

            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(publicKey)
            verifier.update("$KEY_PREFIX.$payloadB64".toByteArray(Charsets.UTF_8))
            if (!verifier.verify(derSig)) return null

            val json = JSONObject(String(payloadBytes, Charsets.UTF_8))
            if (json.optInt("v", 0) != 1) return null
            val licenseId = json.optString("id", "").trim()
            licenseId.ifEmpty { null }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Converts WebCrypto IEEE P1363 64-byte (r || s) ECDSA P-256 signature to ASN.1 DER
     * expected by Android JCA Signature.getInstance("SHA256withECDSA").
     */
    @JvmStatic
    fun p1363ToDer(rawSig: ByteArray): ByteArray? {
        if (rawSig.size != 64) return null
        val r = toPositiveAsn1Int(rawSig, 0, 32)
        val s = toPositiveAsn1Int(rawSig, 32, 32)
        val seqLen = 2 + r.size + 2 + s.size
        if (seqLen >= 128) return null

        val der = ByteArray(2 + seqLen)
        var pos = 0
        der[pos++] = 0x30
        der[pos++] = seqLen.toByte()
        der[pos++] = 0x02
        der[pos++] = r.size.toByte()
        System.arraycopy(r, 0, der, pos, r.size)
        pos += r.size
        der[pos++] = 0x02
        der[pos++] = s.size.toByte()
        System.arraycopy(s, 0, der, pos, s.size)
        return der
    }

    private fun toPositiveAsn1Int(src: ByteArray, offset: Int, length: Int): ByteArray {
        var start = offset
        val end = offset + length
        while (start < end - 1 && src[start] == 0.toByte()) {
            start++
        }
        val needZeroPad = (src[start].toInt() and 0x80) != 0
        val count = end - start
        val out = ByteArray(count + if (needZeroPad) 1 else 0)
        var dstPos = 0
        if (needZeroPad) out[dstPos++] = 0x00
        System.arraycopy(src, start, out, dstPos, count)
        return out
    }

    private fun computeDeviceHash(context: Context): String {
        val androidId = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (_: Throwable) {
            null
        } ?: "unknown"
        val input = "$androidId:com.rk.lavadashboard:v1".toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(input)
        return digest.joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun getPackageInstallTimeMs(context: Context): Long {
        return try {
            val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            pi.firstInstallTime
        } catch (_: Throwable) {
            0L
        }
    }

    private fun minPositive(vararg values: Long): Long {
        var best = 0L
        for (v in values) {
            if (v > 0L && (best == 0L || v < best)) {
                best = v
            }
        }
        return best
    }
}
