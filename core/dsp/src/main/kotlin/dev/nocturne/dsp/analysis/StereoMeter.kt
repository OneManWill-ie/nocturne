@file:Suppress("MagicNumber") // mid and side are halves

package dev.nocturne.dsp.analysis

import kotlin.math.sqrt

internal class StereoMeter {
    private var left = 0.0
    private var right = 0.0
    private var both = 0.0

    fun add(
        l: Float,
        r: Float,
    ) {
        left += l.toDouble() * l
        right += r.toDouble() * r
        both += l.toDouble() * r
    }

    fun stereo(): Stereo {
        val scale = sqrt(left * right)
        val mid = (left + right + 2 * both) / 4
        val side = (left + right - 2 * both) / 4
        return Stereo(
            correlation = if (scale > 0) (both / scale).coerceIn(-1.0, 1.0) else 0.0,
            balanceDb = if (left > 0 && right > 0) powerDb(left) - powerDb(right) else 0.0,
            sideToMidDb = if (mid > 0) powerDb(side.coerceAtLeast(0.0) / mid) else 0.0,
        )
    }
}
