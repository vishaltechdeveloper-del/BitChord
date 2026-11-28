package com.music.bitchord.security

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.music.bitchord.BuildConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Signing-key tamper check, ported from Shorty 1.9.44 (SignatureCheck).
 *
 * At launch, compute THIS build's signing-certificate SHA-256 and compare
 * it to the real release key ([REAL_FP]). Match = original, the app runs.
 * Mismatch = repackaged/resigned: report it to POST /api/tamper-report
 * first, then show the "Ye original app nahi hai" dialog (non-cancelable);
 * OK closes the app. Any error (no cert, no network) = fail-open, the app
 * runs normally — the check must never crash or block a legit install.
 *
 * Call from MainActivity.onCreate (it needs the Activity for the dialog).
 * Runs on its own thread and returns at once; the dialog is posted to the
 * main thread only on a mismatch.
 */
object SignatureCheck {

    /** SHA-256 of the real SHORTY PLAY release key, uppercase hex. */
    private const val REAL_FP = "7CE53604979AC333F0A65E4B67BF26C5D629CEEFC67FF0D8C9399562C2768FF7"
    private const val BASE_URL = "https://zeuvia.vishaltech.site"
    private const val CONNECT_TIMEOUT_MS = 5000
    private const val READ_TIMEOUT_MS = 5000

    private val checkStarted = AtomicBoolean(false)

    fun check(activity: Activity) {
        if (!checkStarted.compareAndSet(false, true)) return
        Thread({ runCheck(activity) }, "signature-check").start()
    }

    private fun runCheck(activity: Activity) {
        try {
            val fingerprint = certSha256(activity) ?: return
            if (fingerprint == REAL_FP) return
            reportTamper(activity, fingerprint)
            Handler(Looper.getMainLooper()).post { showTamperDialog(activity) }
        } catch (_: Exception) {
            // Fail-open: never crash, never block on error.
        }
    }

    private fun reportTamper(context: Context, fingerprint: String) {
        try {
            val body = JSONObject().apply {
                put("fingerprint", fingerprint)
                put("version", BuildConfig.VERSION_NAME)
                put("versionCode", BuildConfig.VERSION_CODE)
                put("deviceId", Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty())
            }
            val conn = (URL("$BASE_URL/api/tamper-report").openConnection() as HttpURLConnection).apply {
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
            // Reporting must never block or crash the app.
        }
    }

    /** Same custom dark card as 1.9.44: title, body, one OK that closes the app. */
    private fun showTamperDialog(activity: Activity) {
        try {
            if (activity.isFinishing || activity.isDestroyed) return
            val ctx = activity
            val layout = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(ctx, 24f), dp(ctx, 24f), dp(ctx, 24f), dp(ctx, 16f))
                background = GradientDrawable().apply {
                    setColor(-0x19e1e5e8)
                    cornerRadius = dp(ctx, 22f).toFloat()
                }
            }
            val title = TextView(ctx).apply {
                text = "Ye original app nahi hai"
                textSize = 20f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            }
            val body = TextView(ctx).apply {
                text = "Ye SHORTY PLAY ka original app nahi hai. Original app download karo."
                textSize = 15f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, dp(ctx, 12f), 0, dp(ctx, 16f))
            }
            val ok = Button(ctx).apply {
                text = "OK"
                setOnClickListener { activity.finish() }
            }
            layout.addView(title)
            layout.addView(body)
            layout.addView(ok, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            Dialog(ctx).apply {
                setContentView(layout)
                setCancelable(false)
                setOnCancelListener { activity.finish() }
                show()
            }
        } catch (_: Exception) {
            try { activity.finish() } catch (_: Exception) { }
        }
    }

    private fun dp(context: Context, value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics).toInt()

    /** SHA-256 of this build's own signing certificate, uppercase hex. */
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
