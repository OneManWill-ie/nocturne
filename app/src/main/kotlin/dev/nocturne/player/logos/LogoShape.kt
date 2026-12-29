@file:Suppress("MatchingDeclarationName") // the sums behind how a logo is laid out

package dev.nocturne.player.logos

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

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

/**
 * How much of its box a drawing should take to look as big as a circle filling
 * it. [pixels] (ARGB), [width] across, are trimmed to what is drawn. The outer
 * edge is measured all the way round: where on average it lies further out than
 * a circle's would, as a square's corners do, the drawing is made smaller. A
 * circle, and anything spikier or thinner, fills the box.
 */
fun drawnFill(
    pixels: IntArray,
    width: Int,
): Float {
    val height = pixels.size / width
    val edge = FloatArray(DIRECTIONS)
    for (i in pixels.indices) {
        if (pixels[i] ushr ALPHA_AT <= HALF_THERE) continue
        val x = i % width + PIXEL_MIDDLE - width / 2f
        val y = i / width + PIXEL_MIDDLE - height / 2f
        val direction = ((atan2(y, x) + PI) / (2 * PI) * DIRECTIONS).toInt() % DIRECTIONS
        edge[direction] = maxOf(edge[direction], hypot(x, y))
    }
    val found = edge.filter { it > 0f }
    if (found.isEmpty()) return 1f
    val usual = found.average().toFloat() / (maxOf(width, height) / 2f)
    return minOf(1f, 1f / usual)
}

/** A logo so wide that the artist's counts go under it rather than beside it. */
fun isLongLogo(aspect: Float): Boolean = aspect > LONG

private const val ALPHA_AT = 24

// Fainter than this is a shadow's edge or a stray pixel, not the drawing.
private const val FAINT = 16

// The edge that counts towards size: a soft glow round it doesn't.
private const val HALF_THERE = 128
private const val DIRECTIONS = 72
private const val PIXEL_MIDDLE = 0.5f
private const val LONG = 5f
