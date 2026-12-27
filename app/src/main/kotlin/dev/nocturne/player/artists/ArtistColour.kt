package dev.nocturne.player.artists

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** The colours offered for an artist's page: deep ones, and one light for dark logos. */
@Suppress("MagicNumber") // the colours themselves
enum class PageTint(val colour: Color) {
    Red(Color(0xFF9B2335)),
    Orange(Color(0xFFB0561F)),
    Gold(Color(0xFF9A7B22)),
    Green(Color(0xFF2E7044)),
    Teal(Color(0xFF156C70)),
    Blue(Color(0xFF26549A)),
    Violet(Color(0xFF583C99)),
    Pink(Color(0xFF953269)),
    Grey(Color(0xFF55555E)),
    Black(Color(0xFF000000)),
    Light(Color(0xFFD8D8DE)),
}

/** The colour the user gave each artist's page, kept on this phone (spec-ui §12). */
object ArtistColours {
    /** Goes up with each change, so what is on screen reads again. */
    var version by mutableIntStateOf(0)
        private set

    fun get(
        context: Context,
        artist: String,
    ): Color? {
        val kept = preferences(context)
        return if (kept.contains(artist)) Color(kept.getInt(artist, 0)) else null
    }

    fun set(
        context: Context,
        artist: String,
        colour: Int?,
    ) {
        val edit = preferences(context).edit()
        if (colour == null) edit.remove(artist) else edit.putInt(artist, colour)
        edit.apply()
        version++
    }

    private fun preferences(context: Context) = context.getSharedPreferences("artist_colours", Context.MODE_PRIVATE)
}

/** "#1A2B3C", with or without the #, as an opaque colour; null if it isn't one. */
fun hexColour(text: String): Int? {
    val digits = text.trim().removePrefix("#")
    val isHex = digits.length == HEX_DIGITS && digits.all { it.digitToIntOrNull(HEX) != null }
    return if (isHex) OPAQUE or digits.toInt(HEX) else null
}

/**
 * Whether a logo can be read straight off a page of [colour]; [light] says which
 * way its drawing leans, null for a picture with its own background.
 */
fun colourSuitsLogo(
    colour: Color,
    light: Boolean?,
): Boolean =
    when (light) {
        null -> true
        true -> colour.luminance() <= PALEST_UNDER_LIGHT
        false -> colour.luminance() >= DARKEST_UNDER_DARK
    }

private const val HEX = 16
private const val HEX_DIGITS = 6
private const val OPAQUE = 0xFF shl 24
private const val PALEST_UNDER_LIGHT = 0.6f
private const val DARKEST_UNDER_DARK = 0.35f
