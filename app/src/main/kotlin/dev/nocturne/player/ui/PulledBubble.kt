package dev.nocturne.player.ui

import android.content.Context

/** The bubble's size, in dp. */
internal const val BUBBLE_DP = 64f

/** The width it is centred in when it follows the finger; two wide letters fit. */
internal const val SPOT_DP = 128f

/** From the list's left edge to the bubble beside the second bar. */
private const val BESIDE_BAR = 24f

/** How far from the middle of a fingertip it hides things. */
private const val REACH = 48f

/** From the fingertip up to the bubble's foot. */
private const val CLEAR = 40f

/** Where the letters show while the grip is pulled out. */
enum class PulledBubble(val label: String) {
    BesideBar("On the left"),
    AboveFinger("Above your finger"),
    ;

    companion object {
        private const val KEY = "second_letter_place"

        fun of(name: String?): PulledBubble = entries.firstOrNull { it.name == name } ?: BesideBar

        fun saved(context: Context): PulledBubble = of(store(context).getString(KEY, null))

        fun save(
            context: Context,
            place: PulledBubble,
        ) {
            store(context).edit().putString(KEY, place.name).apply()
        }

        private fun store(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    }
}

/** The bubble's top left corner, in dp from the list's. */
data class Spot(val left: Float, val top: Float)

/**
 * Where the letters go so that the hand doesn't hide them, with the finger at
 * [fingerX], [fingerY] on a list [width] by [height]; all in dp. Beside the bar
 * they keep level with the finger until it gets there, then move above it; with
 * no room above, below.
 */
fun pulledSpot(
    place: PulledBubble,
    fingerX: Float,
    fingerY: Float,
    width: Float,
    height: Float,
): Spot {
    val over = fingerY - CLEAR - BUBBLE_DP
    val above = if (over >= 0f) over else fingerY + CLEAR
    return when (place) {
        PulledBubble.BesideBar -> {
            val level = (fingerY - BUBBLE_DP / 2).coerceIn(0f, (height - BUBBLE_DP).coerceAtLeast(0f))
            Spot(BESIDE_BAR, if (fingerX < BESIDE_BAR + BUBBLE_DP + REACH) above else level)
        }
        PulledBubble.AboveFinger -> {
            val widest = (width - SPOT_DP).coerceAtLeast(0f)
            Spot((fingerX - SPOT_DP / 2).coerceIn(0f, widest), above)
        }
    }
}
