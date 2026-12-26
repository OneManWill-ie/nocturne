package dev.nocturne.player

/** What goes behind a logo on an artist page that has no cover picture. */
enum class LogoBacking { Brightness, Dark, Tinted, Glow, None }

/**
 * What a drawing on a clear background is made of, as far as what goes behind it
 * cares: its average [brightness] out of 255, how much of it is [nearBlack], and
 * the [hue] of its main colour, null when it is black, white or grey.
 */
data class Ink(val brightness: Double, val nearBlack: Double, val hue: Float?)

/** The colour (ARGB) to put behind a logo made of [ink], or null for nothing. */
fun washBehind(
    backing: LogoBacking,
    ink: Ink,
): Int? =
    when (backing) {
        LogoBacking.Brightness -> if (ink.brightness >= MIDDLE) DARK_WASH else LIGHT_WASH
        LogoBacking.Dark -> if (ink.nearBlack > VANISHES) LIGHT_WASH else DARK_WASH
        LogoBacking.Tinted -> ink.hue?.let { tinted(it, ink) } ?: washBehind(LogoBacking.Dark, ink)
        LogoBacking.Glow, LogoBacking.None -> null
    }

/** Whether a logo made of [ink] needs a glow round it to be seen on the dark page. */
fun needsGlow(
    backing: LogoBacking,
    ink: Ink,
): Boolean = backing == LogoBacking.Glow && ink.nearBlack > MOSTLY_BLACK

/** A deep shade of [hue], or a pale one where the logo would be lost on the deep one. */
private fun tinted(
    hue: Float,
    ink: Ink,
): Int =
    // Stricter than on the plain page: dark red is lost on a deep red sooner than on black.
    if (ink.nearBlack > MOSTLY_BLACK) {
        shade(hue, PALE_SATURATION, PALE_VALUE, PALE_ALPHA)
    } else {
        shade(hue, DEEP_SATURATION, DEEP_VALUE, DEEP_ALPHA)
    }

/** ARGB from a hue in degrees, and saturation and value from 0 to 1. */
private fun shade(
    hue: Float,
    saturation: Float,
    value: Float,
    alpha: Int,
): Int {
    fun channel(offset: Int): Int {
        val at = (offset + hue / SIXTH) % SIXTHS
        val dip = minOf(at, FALLING - at, 1f).coerceAtLeast(0f)
        return ((value - value * saturation * dip) * FULL).toInt()
    }
    val red = channel(RED_OFFSET) shl RED_AT
    return (alpha shl ALPHA_AT) or red or (channel(GREEN_OFFSET) shl GREEN_AT) or channel(BLUE_OFFSET)
}

const val DARK_WASH = 0x99000000.toInt()
const val LIGHT_WASH = 0xB3FFFFFF.toInt()

private const val VANISHES = 0.7
private const val MOSTLY_BLACK = 0.5
private const val DEEP_SATURATION = 0.8f
private const val DEEP_VALUE = 0.3f
private const val DEEP_ALPHA = 0xE6
private const val PALE_SATURATION = 0.2f
private const val PALE_VALUE = 0.95f
private const val PALE_ALPHA = 0xD9
private const val FULL = 255
private const val ALPHA_AT = 24
private const val RED_AT = 16
private const val GREEN_AT = 8
private const val SIXTH = 60f
private const val SIXTHS = 6f
private const val FALLING = 4f
private const val RED_OFFSET = 5
private const val GREEN_OFFSET = 3
private const val BLUE_OFFSET = 1
