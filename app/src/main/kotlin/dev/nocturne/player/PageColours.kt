package dev.nocturne.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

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

/** The cover of the page that is open over the library, when it has one. */
class PageCover {
    var path by mutableStateOf<String?>(null)

    /** A colour the user gave the page. */
    var tint by mutableStateOf<Color?>(null)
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
