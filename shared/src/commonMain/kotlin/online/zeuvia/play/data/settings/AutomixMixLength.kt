package online.zeuvia.play.data.settings

/** Fixed Automix blend length, in bars of the outgoing track's 4/4 grid. */
enum class AutomixMixLength(val phraseBars: Int) {
    SHORT(2),
    MEDIUM(4),
    LONG(8),
    ;

    /** The blend length in beats (4 beats per bar). */
    val beats: Int get() = phraseBars * 4
}
