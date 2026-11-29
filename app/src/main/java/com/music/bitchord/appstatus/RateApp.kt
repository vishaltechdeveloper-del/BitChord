package com.music.bitchord.appstatus

import android.content.Context
import android.provider.Settings
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * App rating, ported from Shorty 1.9.44 ("Rate SHORTY PLAY" row).
 *
 * POST {deviceId, stars} to /api/play-rate. One rating per device;
 * re-rating overwrites the old one. The server counts it in
 * Stats → Ratings.
 *
 * Fail-open: any error = onDone(false), never a crash. onDone runs on a
 * background thread; post to the main thread before touching the UI.
 */
object RateApp {

    private const val BASE_URL = "https://zeuvia.vishaltech.site"
    private const val CONNECT_TIMEOUT_MS = 5000
    private const val READ_TIMEOUT_MS = 5000

    fun submit(context: Context, stars: Int, onDone: (Boolean) -> Unit) {
        Thread({
            var ok = false
            try {
                val deviceId = Settings.Secure.getString(
                    context.contentResolver, Settings.Secure.ANDROID_ID
                ).orEmpty()
                if (deviceId.isNotEmpty()) {
                    val body = JSONObject().apply {
                        put("deviceId", deviceId)
                        put("stars", stars.coerceIn(1, 5))
                    }
                    val conn = (URL("$BASE_URL/api/play-rate").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = CONNECT_TIMEOUT_MS
                        readTimeout = READ_TIMEOUT_MS
                        setRequestProperty("Content-Type", "application/json")
                        doOutput = true
                    }
                    conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    ok = conn.responseCode == HttpURLConnection.HTTP_OK
                    conn.disconnect()
                }
            } catch (_: Exception) {
                // Fail-open: a missed rating is just a missed count.
            }
            onDone(ok)
        }, "rate-app").start()
    }
}
