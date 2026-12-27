package dev.nocturne.player.art

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Whose cover colours the background of an artist or album page. */
enum class PageColours(val label: String) {
    Blend("The page's cover at the top, the playing song's below"),
    Page("The page's cover"),
    Playing("The playing song's cover"),
}

/** The covers behind a page: the one all over, and one laid over its top, fading downwards. */
data class Covers(val behind: String?, val top: String?)

fun coversFor(
    mode: PageColours,
    playing: String?,
    page: String?,
): Covers =
    when (mode) {
        PageColours.Blend -> Covers(playing, page)
        PageColours.Page -> Covers(page ?: playing, null)
        PageColours.Playing -> Covers(playing, null)
    }

/** About where the back arrow ends; a header's shade has faded away by the time it is this short. */
val ShadeGoneAt = 96.dp

/** How much of a header's shade is left when it reaches [end] down the screen, 0 to 1. */
fun shadeStrength(
    end: Float,
    goneAt: Float,
): Float = ((end - goneAt) / goneAt).coerceIn(0f, 1f)

/** The cover of the page that is open over the library, when it has one. */
class PageCover {
    var path by mutableStateOf<String?>(null)

    /** A colour the user gave the page. */
    var tint by mutableStateOf<Color?>(null)

    /** A shade from the top of the screen down to [shadeEnd] pixels, behind a header. */
    var shade by mutableStateOf<Color?>(null)
    var shadeEnd by mutableFloatStateOf(0f)
}

val LocalPageCover = compositionLocalOf { PageCover() }

/**
 * While this is on screen, the library's backdrop may take its colour from
 * [path], and is washed with [tint] if there is one.
 */
@Composable
fun ShowsCover(
    path: String?,
    tint: Color? = null,
) {
    val page = LocalPageCover.current
    DisposableEffect(path, tint) {
        page.path = path
        page.tint = tint
        onDispose {
            if (page.path == path) page.path = null
            if (page.tint == tint) page.tint = null
        }
    }
}
