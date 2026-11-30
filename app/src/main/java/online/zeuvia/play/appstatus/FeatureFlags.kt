package online.zeuvia.play.appstatus

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Server-side feature flags (Automix + DJ effects), from GET /api/features.
 *
 * The server ON only means the feature is AVAILABLE — the user still has to
 * turn Automix on in the app (no auto-enable, no tricks). Fail-open: any
 * error, timeout or non-200 response keeps every flag ON, and the last
 * fetched flags are cached in prefs so offline launches keep working.
 */
object FeatureFlags {

    private const val BASE_URL = "https://zeuvia.vishaltech.site"
    private const val PREFS = "zeuvia_play_features"
    private const val KEY_FLAGS = "features_json"
    private const val KEY_XFADE = "dj_crossfade_seconds"
    private const val KEY_BEATS = "dj_max_beats"

    const val AUTOMIX = "automix"
    const val MIX_LENGTH = "mix_length"
    const val DJ_BASS_SWAP = "dj_bass_swap"
    const val DJ_ECHO_OUT = "dj_echo_out"
    const val DJ_RISER = "dj_riser"
    const val DJ_DOUBLE_DROP = "dj_double_drop"
    const val DJ_FILTER_SWEEP = "dj_filter_sweep"
    const val DJ_LOOP_ROLL = "dj_loop_roll"

    /** DJ crossfade length in seconds, from the server (Features menu slider). */
    const val DJ_CROSSFADE_DEFAULT_SECONDS = 12.0
    const val DJ_CROSSFADE_MIN_SECONDS = 4.0
    const val DJ_CROSSFADE_MAX_SECONDS = 32.0

    /** DJ max beats, from the server (Features menu slider). 16 = today's workflow. */
    const val DJ_MAX_BEATS_DEFAULT = 32
    const val DJ_MAX_BEATS_MIN = 16
    const val DJ_MAX_BEATS_MAX = 64

    private val _flags = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val flags: StateFlow<Map<String, Boolean>> = _flags.asStateFlow()

    private val _djCrossfadeSeconds = MutableStateFlow(DJ_CROSSFADE_DEFAULT_SECONDS)
    val djCrossfadeSeconds: StateFlow<Double> = _djCrossfadeSeconds.asStateFlow()

    private val _djMaxBeats = MutableStateFlow(DJ_MAX_BEATS_DEFAULT)
    val djMaxBeats: StateFlow<Int> = _djMaxBeats.asStateFlow()

    /** True unless the server explicitly turned this flag off. Missing = ON. */
    fun isEnabled(key: String): Boolean = _flags.value[key] != false

    /** Load cached flags (call on app start, before refresh). */
    fun loadCached(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val xfade = prefs.getFloat(KEY_XFADE, DJ_CROSSFADE_DEFAULT_SECONDS.toFloat())
            _djCrossfadeSeconds.value = xfade.toDouble()
                .coerceIn(DJ_CROSSFADE_MIN_SECONDS, DJ_CROSSFADE_MAX_SECONDS)
            _djMaxBeats.value = prefs.getInt(KEY_BEATS, DJ_MAX_BEATS_DEFAULT)
                .coerceIn(DJ_MAX_BEATS_MIN, DJ_MAX_BEATS_MAX)
            val json = prefs.getString(KEY_FLAGS, null) ?: return
            val obj = JSONObject(json)
            val map = mutableMapOf<String, Boolean>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optBoolean(k, true)
            }
            if (map.isNotEmpty()) _flags.value = map
        } catch (_: Exception) {
        }
    }

    /** Fetch flags from the server (background thread). Fail-open on any error. */
    fun refresh(context: Context) {
        try {
            val conn = (URL("$BASE_URL/api/features").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 10000
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val obj = json.optJSONObject("features") ?: return
            val map = mutableMapOf<String, Boolean>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optBoolean(k, true)
            }
            if (map.isNotEmpty()) {
                _flags.value = map
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_FLAGS, JSONObject(map as Map<*, *>).toString()).apply()
            }
            // DJ crossfade length: server value, clamped; missing = keep current.
            val xfade = json.optDouble(KEY_XFADE, Double.NaN)
            if (xfade.isFinite()) {
                val seconds = xfade.coerceIn(DJ_CROSSFADE_MIN_SECONDS, DJ_CROSSFADE_MAX_SECONDS)
                _djCrossfadeSeconds.value = seconds
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putFloat(KEY_XFADE, seconds.toFloat()).apply()
            }
            // DJ max beats: server value, clamped; missing = keep current.
            val beats = json.optDouble(KEY_BEATS, Double.NaN)
            if (beats.isFinite()) {
                val b = beats.toInt().coerceIn(DJ_MAX_BEATS_MIN, DJ_MAX_BEATS_MAX)
                _djMaxBeats.value = b
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putInt(KEY_BEATS, b).apply()
            }
        } catch (_: Exception) {
        }
    }
}
