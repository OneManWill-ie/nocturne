package dev.nocturne.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
        SharedRow(name, { Spacer(Modifier.width(AsideGap)) }) { Name(aside, grey) }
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
