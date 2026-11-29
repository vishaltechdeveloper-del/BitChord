package com.music.bitchord.appstatus

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.music.bitchord.BuildConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Play heartbeat, ported from Shorty 1.9.44.
 *
 * On every launch, POST {deviceId, version, versionCode, abi, fp} to
 * /api/play-ping. The server records the device under its version, which
 * is what Stats → "Users by version" counts. Without this ping, a version
 * never appears there, no matter how many users open it.
 *
 * Fail-open: any error (no internet, timeout, non-200) = silently skip.
 * The ping must never block startup or crash the app.
 */
object PlayPing {

    private const val BASE_URL = "https://zeuvia.vishaltech.site"
    private const val CONNECT_TIMEOUT_MS = 5000
    private const val READ_TIMEOUT_MS = 5000

    private val pingStarted = AtomicBoolean(false)

    /** Call from BitChordApplication.onCreate, alongside the other checks. */
    fun check(context: Context) {
        if (!pingStarted.compareAndSet(false, true)) return
        Thread({ runPing(context.applicationContext) }, "play-ping").start()
    }

    private fun runPing(context: Context) {
        try {
            val deviceId = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ANDROID_ID
            ).orEmpty()
            if (deviceId.isEmpty()) return
            val body = JSONObject().apply {
                put("deviceId", deviceId)
                put("version", BuildConfig.VERSION_NAME)
                put("versionCode", BuildConfig.VERSION_CODE)
                put("abi", Build.SUPPORTED_ABIS.firstOrNull().orEmpty())
                certSha256(context)?.let { put("fp", it) }
            }
            val conn = (URL("$BASE_URL/api/play-ping").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            conn.responseCode
            conn.disconnect()
        } catch (_: Exception) {
            // Fail-open: a missed ping is just a missed count, never a crash.
        }
    }

    /** Signing cert SHA-256, uppercase hex. Null on error. */
    private fun certSha256(context: Context): String? {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }
            val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                info.signatures
            }
            val cert = certs?.firstOrNull()?.toByteArray() ?: return null
            MessageDigest.getInstance("SHA-256").digest(cert)
                .joinToString("") { "%02X".format(it) }
        } catch (_: Exception) {
            null
        }
    }
}
