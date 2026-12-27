package dev.nocturne.player.nowplaying

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nocturne.player.art.LocalCover
import dev.nocturne.player.library.MarkedTitle
import dev.nocturne.player.ui.LocalAppearance

/** The song, then its artists and album, each leading to its own page. */
@Composable
fun Titles(
    nowPlaying: NowPlaying,
    onArtist: () -> Unit,
    onAlbum: () -> Unit,
    topGap: Dp,
    modifier: Modifier = Modifier,
) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val small = MaterialTheme.typography.bodyMedium.copy(color = quiet)
    Column(modifier = modifier.fillMaxWidth().padding(top = topGap)) {
        SongTitle(nowPlaying.title)
        val artistLink = Modifier.clickable(onClick = onArtist).padding(vertical = Tap)
        val artist = @Composable { Name(displayArtist(nowPlaying.artist), small, artistLink) }
        val album = nowPlaying.album
        if (album == null) {
            artist()
        } else {
            SharedRow(artist, { Text(" · ", style = small) }) {
                Name(album, small, Modifier.clickable(onClick = onAlbum).padding(vertical = Tap))
            }
        }
    }
}

/** The title, with a translated or original one in grey beside it when the tags have one. */
@Composable
private fun SongTitle(title: String?) {
    val large = MaterialTheme.typography.titleLarge
    if (title == null) {
        Name("Not playing", large)
        return
    }
    val context = LocalContext.current
    val choices = remember(context) { TitleStore(context).load() }
    val playing = LocalCover.current
    val shown = titled(title, rememberTitleTags(playing.takeIf { choices.shown }, title, choices), choices)
    val aside = shown.aside
    val name = @Composable { MarkedTitle(playing, title) { Name(shown.title, large, it) } }
    if (aside == null) {
        name()
    } else {
        val grey = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
        TitleRow(name) { Name(aside, grey) }
    }
}

/** One line: scrolling past when it doesn't fit, if so chosen, or cut short. */
@OptIn(ExperimentalFoundationApi::class) // marquee
@Composable
private fun Name(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val scrolls = LocalAppearance.current.scrollNames
    Text(
        text = text,
        style = style,
        maxLines = 1,
        softWrap = false,
        overflow = if (scrolls) TextOverflow.Clip else TextOverflow.Ellipsis,
        modifier = if (scrolls) modifier.basicMarquee(iterations = Int.MAX_VALUE) else modifier,
    )
}

/**
 * The title and what is beside it. A title that fits on the line keeps all of
 * itself and the other has what is left, or the line below if that is too little
 * to read.
 */
@Composable
private fun TitleRow(
    title: @Composable () -> Unit,
    aside: @Composable () -> Unit,
) {
    Layout(contents = listOf(title, aside), modifier = Modifier.fillMaxWidth()) { parts, constraints ->
        val (one, two) = parts.map { it.first() }
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val gap = AsideGap.roundToPx()
        val (left, right) =
            titleWidths(
                one.maxIntrinsicWidth(Constraints.Infinity),
                two.maxIntrinsicWidth(Constraints.Infinity),
                constraints.maxWidth,
                gap,
                LeastAside.roundToPx(),
            )
        val start = one.measure(loose.copy(maxWidth = left))
        val end = two.measure(loose.copy(maxWidth = right ?: constraints.maxWidth))
        val height = if (right == null) start.height + end.height else maxOf(start.height, end.height)
        layout(constraints.maxWidth, height) {
            if (right == null) {
                start.placeRelative(0, 0)
                end.placeRelative(0, start.height)
            } else {
                start.placeRelative(0, (height - start.height) / 2)
                end.placeRelative(start.width + gap, (height - end.height) / 2)
            }
        }
    }
}

/**
 * The widths of a title and of what is beside it, of [room] on one line; no
 * second width means it goes underneath.
 */
fun titleWidths(
    title: Int,
    aside: Int,
    room: Int,
    gap: Int,
    least: Int,
): Pair<Int, Int?> {
    if (title > room) return shareWidth(title, aside, (room - gap).coerceAtLeast(0))
    val left = room - title - gap
    return title to if (left >= minOf(aside, least)) minOf(aside, left) else null
}

/** Two names on a line, sharing it by [shareWidth] rather than half and half. */
@Composable
private fun SharedRow(
    first: @Composable () -> Unit,
    between: @Composable () -> Unit,
    second: @Composable () -> Unit,
) {
    Layout(contents = listOf(first, between, second), modifier = Modifier.fillMaxWidth()) { parts, constraints ->
        val (one, mark, two) = parts.map { it.first() }
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val dot = mark.measure(loose)
        val (left, right) =
            shareWidth(
                one.maxIntrinsicWidth(Constraints.Infinity),
                two.maxIntrinsicWidth(Constraints.Infinity),
                (constraints.maxWidth - dot.width).coerceAtLeast(0),
            )
        val start = one.measure(loose.copy(maxWidth = left))
        val end = two.measure(loose.copy(maxWidth = right))
        val height = maxOf(start.height, dot.height, end.height)
        layout(constraints.maxWidth, height) {
            start.placeRelative(0, (height - start.height) / 2)
            dot.placeRelative(start.width, (height - dot.height) / 2)
            end.placeRelative(start.width + dot.width, (height - end.height) / 2)
        }
    }
}

/**
 * The widths two names get out of [room]: their own when both fit. Otherwise one
 * needing no more than half keeps its length and the other has the rest.
 */
fun shareWidth(
    first: Int,
    second: Int,
    room: Int,
): Pair<Int, Int> {
    val half = room / 2
    return when {
        first + second <= room -> first to second
        second <= half -> (room - second) to second
        first <= half -> first to (room - first)
        else -> (room - half) to half
    }
}

private val Tap = 8.dp
private val AsideGap = 10.dp
private val LeastAside = 56.dp
