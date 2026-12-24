package dev.nocturne.player

/**
 * Whether the pixels (ARGB) are a dark drawing on a clear background. A picture
 * with its own background is left alone, however dark.
 */
fun darkOnClear(pixels: IntArray): Boolean = drawingBrightness(pixels)?.let { it < DARK } == true

/**
 * Whether a drawing on a clear background is nearer white than black, so what
 * goes behind it can be the other. Null for a picture with its own background.
 */
fun lightOnClear(pixels: IntArray): Boolean? = drawingBrightness(pixels)?.let { it >= MIDDLE }

private fun drawingBrightness(pixels: IntArray): Double? {
    val solid = pixels.filter { (it ushr ALPHA) > HALF }
    if (solid.isEmpty() || solid.size > pixels.size * MOSTLY_SOLID) return null
    return solid.sumOf(::brightness) / solid.size
}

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
private const val MIDDLE = 115.0
