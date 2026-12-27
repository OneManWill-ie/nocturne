@file:Suppress("MatchingDeclarationName") // the sums behind how a logo is laid out

package dev.nocturne.player.logos

/** Part of a picture, in pixels. */
data class Bounds(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * The smallest part of a picture [width] pixels across that holds everything
 * drawn in it; null if there is nothing to cut off, or nothing there at all.
 */
fun drawnBounds(
    pixels: IntArray,
    width: Int,
): Bounds? {
    val height = pixels.size / width
    var left = width
    var right = -1
    var top = height
    var bottom = -1
    for (y in 0 until height) {
        for (x in 0 until width) {
            if (pixels[y * width + x] ushr ALPHA_AT <= FAINT) continue
            left = minOf(left, x)
            right = maxOf(right, x)
            top = minOf(top, y)
            bottom = y
        }
    }
    val found = if (right < 0) null else Bounds(left, top, right - left + 1, bottom - top + 1)
    return found?.takeIf { it.width < width || it.height < height }
}

/** A logo so wide that the artist's counts go under it rather than beside it. */
fun isLongLogo(aspect: Float): Boolean = aspect > LONG

private const val ALPHA_AT = 24

// Fainter than this is a shadow's edge or a stray pixel, not the drawing.
private const val FAINT = 16
private const val LONG = 5f
