package dev.nocturne.player.logos

/** What goes behind a logo on an artist page that has no cover picture. */
enum class LogoBacking(val label: String, val detail: String?) {
    Brightness("Light or dark", "By how bright the logo is on the whole"),
    Dark("Dark unless it would vanish", "Light only behind a logo that is nearly all black"),
    Tinted("A page of its colour", "Colours the page from the logo; a page colour you choose replaces it"),
    Glow("A glow round dark logos", "The page stays as it is"),
    None("Nothing", null),
}

/**
 * What a drawing on a clear background is made of, as far as what goes behind it
 * cares: its average [brightness] out of 255, how much of it is [nearBlack], and
 * the [hue] of its main colour, null when it is black, white or grey.
 */
data class Ink(
    val brightness: Double,
    val nearBlack: Double,
    val hue: Float?,
    /** The strongest of red, green and blue, on average: low only for black and nearly black. */
    val strongest: Double = brightness,
)

/**
 * The shade (ARGB) for the top of the page behind a logo made of [ink], or null
 * for none. [coloured] is whether the page has a colour of its own, and [suits]
 * whether the logo already stands out from it.
 */
fun washBehind(
    backing: LogoBacking,
    ink: Ink,
    coloured: Boolean = false,
    suits: Boolean = false,
): Int? =
    when (backing.takeUnless { suits }) {
        LogoBacking.Brightness -> if (ink.brightness >= MIDDLE) DARK_WASH else LIGHT_WASH
        LogoBacking.Dark -> darkUnlessLost(ink)
        // The page's colour is the background: only a logo lost on it needs more.
        LogoBacking.Tinted -> if (coloured) LIGHT_WASH.takeIf { ink.nearBlack > VANISHES } else darkUnlessLost(ink)
        LogoBacking.Glow, LogoBacking.None, null -> null
    }

private fun darkUnlessLost(ink: Ink): Int = if (ink.nearBlack > VANISHES) LIGHT_WASH else DARK_WASH

/** Whether a logo made of [ink] needs a glow round it to be seen on the dark page. */
fun needsGlow(
    backing: LogoBacking,
    ink: Ink,
): Boolean = backing == LogoBacking.Glow && ink.nearBlack > MOSTLY_BLACK

/**
 * The page colour (ARGB) a logo suggests: a deep shade of its main colour, or a
 * pale one where the logo would be lost on the deep one. Null for a logo in
 * black, white or grey.
 */
fun colourFrom(ink: Ink): Int? {
    val hue = ink.hue ?: return null
    // Stricter than on the plain page: dark red is lost on a deep red sooner than on black.
    return if (ink.nearBlack > MOSTLY_BLACK) {
        shade(hue, PALE_SATURATION, PALE_VALUE)
    } else {
        shade(hue, DEEP_SATURATION, DEEP_VALUE)
    }
}

/** ARGB from a hue in degrees, and saturation and value from 0 to 1. */
private fun shade(
    hue: Float,
    saturation: Float,
    value: Float,
): Int {
    fun channel(offset: Int): Int {
        val at = (offset + hue / SIXTH) % SIXTHS
        val dip = minOf(at, FALLING - at, 1f).coerceAtLeast(0f)
        return ((value - value * saturation * dip) * FULL).toInt()
    }
    val red = channel(RED_OFFSET) shl RED_AT
    return OPAQUE or red or (channel(GREEN_OFFSET) shl GREEN_AT) or channel(BLUE_OFFSET)
}

const val DARK_WASH = 0x99000000.toInt()
const val LIGHT_WASH = 0xB3FFFFFF.toInt()

private const val VANISHES = 0.7
private const val MOSTLY_BLACK = 0.5
private const val DEEP_SATURATION = 0.8f
private const val DEEP_VALUE = 0.3f
private const val PALE_SATURATION = 0.2f
private const val PALE_VALUE = 0.95f
private const val FULL = 255
private const val OPAQUE = 0xFF shl 24
private const val RED_AT = 16
private const val GREEN_AT = 8
private const val SIXTH = 60f
private const val SIXTHS = 6f
private const val FALLING = 4f
private const val RED_OFFSET = 5
private const val GREEN_OFFSET = 3
private const val BLUE_OFFSET = 1
