package dev.nocturne.player.ui

import android.content.Context

private const val SLOW = 600f
private const val NORMAL = 1200f
private const val FAST = 2400f

/** How fast a list moves under a row held at one of its ends, as dp a second before it picks up. */
enum class DragSpeed(
    val label: String,
    val dpPerSecond: Float,
) {
    Slow("Slow", SLOW),
    Normal("Normal", NORMAL),
    Fast("Fast", FAST),
    ;

    companion object {
        const val KEY = "drag_scroll"

        fun of(name: String?): DragSpeed = entries.firstOrNull { it.name == name } ?: Normal

        fun saved(context: Context): DragSpeed = of(store(context).getString(KEY, null))

        fun save(
            context: Context,
            speed: DragSpeed,
        ) {
            store(context).edit().putString(KEY, speed.name).apply()
        }

        private fun store(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    }
}

/**
 * Whether, and how far, a list should move because a row is being held near one
 * of its ends. Lengths are pixels: [zone] is how close counts, [speed] is a second's worth.
 */
class EdgeScroll(
    private val zone: Float,
    private val speed: Float,
) {
    private var upReady = false
    private var downReady = false
    private var pressed = 0f

    fun reset() {
        upReady = false
        downReady = false
        pressed = 0f
    }

    /**
     * Pixels to move the list this frame, negative towards its start. [centre] is
     * the middle of the held row as drawn, [view] the list's ends, [travel] how far
     * the finger has gone since the pick-up and [seconds] the length of the frame.
     */
    fun step(
        centre: Float,
        view: ClosedFloatingPointRange<Float>,
        travel: Float,
        seconds: Float,
    ): Float {
        val above = (view.start + zone - centre) / zone
        val below = (centre - (view.endInclusive - zone)) / zone
        // A row picked up near an end mustn't set the list going until it has been taken that way.
        if (above <= 0f || travel < -zone * TAKEN) upReady = true
        if (below <= 0f || travel > zone * TAKEN) downReady = true
        val up = upReady && above > 0f
        val depth =
            when {
                up -> above
                downReady && below > 0f -> below
                else -> 0f
            }
        // Held right against an end, it picks up speed for a long list.
        pressed = if (depth >= AGAINST) pressed + seconds else 0f
        val boost = 1f + ((pressed - BOOST_AFTER) / BOOST_OVER).coerceIn(0f, 1f) * (BOOST - 1f)
        // Gentle just inside the zone, so a row can still be placed there.
        val share = depth.coerceIn(0f, 1f).let { it * it }
        val pixels = speed * share * boost * seconds
        return if (up) -pixels else pixels
    }

    private companion object {
        const val TAKEN = 0.25f
        const val AGAINST = 0.75f
        const val BOOST_AFTER = 1f
        const val BOOST_OVER = 1.5f
        const val BOOST = 2.5f
    }
}
