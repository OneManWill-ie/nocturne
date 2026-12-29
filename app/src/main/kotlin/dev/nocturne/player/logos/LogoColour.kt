package dev.nocturne.player.logos

/**
 * Whether the pixels (ARGB) are a black or nearly black drawing on a clear
 * background, to be drawn in white. Colours are left as they are, deep ones
 * too, and so is a picture with its own background, however dark.
 */
fun darkOnClear(pixels: IntArray): Boolean = inkOf(pixels)?.let { it.strongest < DARK } == true

/**
 * Whether a drawing on a clear background is nearer white than black, so what
 * goes behind it can be the other. Null for a picture with its own background.
 */
fun lightOnClear(pixels: IntArray): Boolean? = inkOf(pixels)?.let { it.brightness >= MIDDLE }

/** What a drawing on a clear background is made of; null for a picture with its own background. */
fun inkOf(pixels: IntArray): Ink? {
    val solid = pixels.filter { (it ushr ALPHA) > HALF }
    if (solid.isEmpty() || solid.size > pixels.size * MOSTLY_SOLID) return null
    val levels = solid.map(::brightness)
    val dim = levels.count { it < NEAR_BLACK }.toDouble() / solid.size
    return Ink(levels.average(), dim, mainHue(solid), solid.map(::strongest).average())
}

/** The hue most of the coloured pixels share, or null where there is little colour. */
private fun mainHue(solid: List<Int>): Float? {
    val weights = FloatArray(HUES)
    val sums = FloatArray(HUES)
    var coloured = 0
    for (argb in solid) {
        val red = (argb shr RED_AT) and BYTE
        val green = (argb shr GREEN_AT) and BYTE
        val blue = argb and BYTE
        val most = maxOf(red, green, blue)
        val spread = most - minOf(red, green, blue)
        if (most < DIM || spread < most * COLOURED) continue
        val turn =
            when (most) {
                red -> (green - blue).toFloat() / spread
                green -> FROM_GREEN + (blue - red).toFloat() / spread
                else -> FROM_BLUE + (red - green).toFloat() / spread
            }
        val hue = (turn * SIXTH + CIRCLE) % CIRCLE
        val slot = (hue / CIRCLE * HUES).toInt() % HUES
        coloured++
        weights[slot] += spread.toFloat()
        sums[slot] += hue * spread
    }
    if (coloured < solid.size * ENOUGH_COLOUR) return null
    val best = weights.indices.maxBy { weights[it] }
    return sums[best] / weights[best]
}

private fun strongest(argb: Int): Int = maxOf((argb shr RED_AT) and BYTE, (argb shr GREEN_AT) and BYTE, argb and BYTE)

/** How light a colour looks, out of 255. */
private fun brightness(argb: Int): Double {
    val red = (argb shr RED_AT) and BYTE
    val green = (argb shr GREEN_AT) and BYTE
    return RED * red + GREEN * green + BLUE * (argb and BYTE)
}

private const val ALPHA = 24
private const val RED_AT = 16
private const val GREEN_AT = 8
private const val BYTE = 0xff
private const val HALF = 0x80
private const val MOSTLY_SOLID = 0.9
private const val RED = 0.299
private const val GREEN = 0.587
private const val BLUE = 0.114
private const val DARK = 70.0
const val MIDDLE = 115.0
private const val NEAR_BLACK = 50.0
private const val DIM = 50
private const val COLOURED = 0.35f
private const val ENOUGH_COLOUR = 0.15
private const val HUES = 12
private const val SIXTH = 60f
private const val FROM_GREEN = 2f
private const val FROM_BLUE = 4f
private const val CIRCLE = 360f
