@file:Suppress("MagicNumber") // bit offsets of the colour channels

package dev.nocturne.player.art

private const val PASSES = 2
private const val CHANNEL = 0xFF

/** A repeated box blur over opaque ARGB pixels; edges repeat the border pixel. */
fun boxBlur(
    pixels: IntArray,
    width: Int,
    height: Int,
    radius: Int,
): IntArray {
    var current = pixels
    repeat(PASSES) {
        current = pass(current, width, height, radius, horizontal = true)
        current = pass(current, width, height, radius, horizontal = false)
    }
    return current
}

@Suppress("LongParameterList") // an image and the direction to average along
private fun pass(
    source: IntArray,
    width: Int,
    height: Int,
    radius: Int,
    horizontal: Boolean,
): IntArray {
    val out = IntArray(source.size)
    val last = if (horizontal) width - 1 else height - 1
    for (i in source.indices) {
        val x = i % width
        val y = i / width
        var red = 0
        var green = 0
        var blue = 0
        for (step in -radius..radius) {
            val at = ((if (horizontal) x else y) + step).coerceIn(0, last)
            val pixel = source[if (horizontal) y * width + at else at * width + x]
            red += (pixel shr 16) and CHANNEL
            green += (pixel shr 8) and CHANNEL
            blue += pixel and CHANNEL
        }
        val count = radius * 2 + 1
        out[i] = (CHANNEL shl 24) or ((red / count) shl 16) or ((green / count) shl 8) or (blue / count)
    }
    return out
}
