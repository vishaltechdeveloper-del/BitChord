package online.zeuvia.play.appstatus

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
 * Auto-prompt, like 1.9.44: every launch bumps "launches" in the local
 * "zeuvia_play_rating" prefs. From the 3rd launch, while the user has not
 * rated and fewer than 3 prompts have shown, the app asks for a rating.
 * Once rated it never asks again. Dismissing counts as a shown prompt,
 * so at most 3 prompts ever appear.
 *
 * Fail-open: any error = onDone(false), never a crash. onDone runs on a
 * background thread; post to the main thread before touching the UI.
 */
object RateApp {

    private const val BASE_URL = "https://zeuvia.vishaltech.site"
    private const val CONNECT_TIMEOUT_MS = 5000
    private const val READ_TIMEOUT_MS = 5000

    private const val PREFS = "zeuvia_play_rating"
    private const val KEY_LAUNCHES = "launches"
    private const val KEY_RATED = "rated"
    private const val KEY_STARS = "stars"
    private const val KEY_PROMPTS_SHOWN = "prompts_shown"
    private const val FIRST_PROMPT_LAUNCH = 3
    private const val MAX_PROMPTS = 3

    /** Has this device rated? Used for the Settings row subtitle. */
    fun isRated(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_RATED, false)

    /** Stars this device gave, 0 when unrated. */
    fun ratedStars(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_STARS, 0)

    /**
     * Call once per launch. Bumps the launch count and answers whether the
     * auto-prompt should show. When true, the prompt is counted as shown.
     */
    fun shouldPrompt(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val launches = prefs.getInt(KEY_LAUNCHES, 0) + 1
        prefs.edit().putInt(KEY_LAUNCHES, launches).apply()
        if (prefs.getBoolean(KEY_RATED, false)) return false
        if (prefs.getInt(KEY_PROMPTS_SHOWN, 0) >= MAX_PROMPTS) return false
        if (launches < FIRST_PROMPT_LAUNCH) return false
        prefs.edit().putInt(KEY_PROMPTS_SHOWN, prefs.getInt(KEY_PROMPTS_SHOWN, 0) + 1).apply()
        return true
    }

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
                    if (ok) {
                        // Rated: the auto-prompt never asks again, and the
                        // Settings row shows "You rated X/5 stars".
                        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                            .putBoolean(KEY_RATED, true)
                            .putInt(KEY_STARS, stars.coerceIn(1, 5))
                            .apply()
                    }
                }
            } catch (_: Exception) {
                // Fail-open: a missed rating is just a missed count.
            }
            onDone(ok)
        }, "rate-app").start()
    }
}
