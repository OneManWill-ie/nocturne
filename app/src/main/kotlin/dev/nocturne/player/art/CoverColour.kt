@file:Suppress("MagicNumber") // the arithmetic of turning RGB into hue and back

package dev.nocturne.player.art

private const val HUES = 24
private const val CHANNEL = 255f
private const val TURN = 360f
private const val SIXTH = 60f

// Below this share of colourful pixels, a cover counts as grey.
private const val LEAST_COLOURED = 0.04f
private const val LEAST_SATURATION = 0.25f
private const val LEAST_VALUE = 0.2f

// An accent has to read as text on a dark ground.
private const val SHOWN_VALUE = 0.95f
private const val MIN_SHOWN_SATURATION = 0.35f
private const val MAX_SHOWN_SATURATION = 0.65f

private class Bucket {
    var weight = 0f
    var hue = 0f
    var saturation = 0f
}

/**
 * The colour a cover is mostly made of, brightened enough to use as the accent,
 * as opaque ARGB. Null for a cover with next to no colour in it.
 */
fun coverColour(pixels: IntArray): Int? {
    val buckets = Array(HUES) { Bucket() }
    var coloured = 0
    for (pixel in pixels) {
        val (hue, saturation, value) = hsv(pixel)
        if (saturation < LEAST_SATURATION || value < LEAST_VALUE) continue
        coloured++
        val bucket = buckets[(hue / TURN * HUES).toInt().coerceIn(0, HUES - 1)]
        val weight = saturation * value
        bucket.weight += weight
        bucket.hue += hue * weight
        bucket.saturation += saturation * weight
    }
    if (coloured < pixels.size * LEAST_COLOURED) return null
    val best = buckets.maxBy { it.weight }
    val saturation = (best.saturation / best.weight).coerceIn(MIN_SHOWN_SATURATION, MAX_SHOWN_SATURATION)
    return argb(best.hue / best.weight, saturation, SHOWN_VALUE)
}

/** Hue in degrees, then saturation and value from 0 to 1. */
private fun hsv(pixel: Int): Triple<Float, Float, Float> {
    val red = (pixel shr 16 and 0xFF) / CHANNEL
    val green = (pixel shr 8 and 0xFF) / CHANNEL
    val blue = (pixel and 0xFF) / CHANNEL
    val high = maxOf(red, green, blue)
    val spread = high - minOf(red, green, blue)
    if (spread == 0f) return Triple(0f, 0f, high)
    val sixths =
        when (high) {
            red -> (green - blue) / spread
            green -> (blue - red) / spread + 2
            else -> (red - green) / spread + 4
        }
    val hue = (sixths * SIXTH + TURN) % TURN
    return Triple(hue, spread / high, high)
}

private fun argb(
    hue: Float,
    saturation: Float,
    value: Float,
): Int {
    fun channel(offset: Int): Int {
        val k = (offset + hue / SIXTH) % 6
        val share = minOf(k, 4 - k, 1f).coerceAtLeast(0f)
        return (value * (1 - saturation * share) * CHANNEL).toInt()
    }
    return (0xFF shl 24) or (channel(5) shl 16) or (channel(3) shl 8) or channel(1)
}
