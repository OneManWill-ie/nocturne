package dev.nocturne.player.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumYear
import dev.nocturne.library.browse.count
import dev.nocturne.library.browse.discHeadings
import dev.nocturne.library.browse.tagValues
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.DetailKind
import dev.nocturne.player.art.AlbumArt
import dev.nocturne.player.art.ShowsCover
import dev.nocturne.player.artists.BandRows
import dev.nocturne.player.artists.memberActivity
import dev.nocturne.player.artists.rememberAlbumBands
import dev.nocturne.player.ui.BackRow
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.GrippedColumn
import dev.nocturne.player.ui.LocalSelection
import dev.nocturne.player.ui.PlayButtons
import dev.nocturne.player.ui.SectionTitle
import dev.nocturne.player.ui.isWide
import dev.nocturne.player.ui.picked
import dev.nocturne.player.ui.picks
import dev.nocturne.player.ui.rowTaps

/** The cover, then the album's songs by their numbers. */
@Composable
fun AlbumPage(
    album: TrackGroup,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
) {
    val currentId = state.currentId
    val bands = rememberAlbumBands(album, BandRows(state, actions, menus), BandChoices.settings)
    val tracks = album.tracks
    val selection = LocalSelection.current
    val named = DiscTitles.shown
    val headings = remember(tracks, named) { discHeadings(tracks, named) }
    ShowsCover(tracks.firstOrNull()?.path)
    val parts = rememberPartRows(tracks)
    val others: @Composable () -> Unit = { OtherVersions(album, state, actions) }
    val rows: LazyListScope.() -> Unit = {
        // No songs until their parts are known, or titles would change under the eye.
        if (parts != null) {
            itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                headings[index]?.let { SectionTitle(it) }
                PartOfSong(parts[index], headings[index]) { shape ->
                    NumberedRow(
                        track = track,
                        title = parts[index]?.title ?: track.title,
                        shape = shape,
                        albumArtist = album.detail,
                        after = { bands.after(it, track) },
                        isCurrent = currentId == track.id.toString(),
                        onClick = { actions.play(tracks, index) },
                        onLongClick = {
                            menus.track(track, rest = tracks.drop(index)) {
                                selection.start(picks(tracks), track.id.toString())
                            }
                        },
                    )
                }
            }
            memberActivity(bands.activity, bands.rows)
        }
    }
    if (isWide()) {
        // The cover and buttons stay put on the left while the songs scroll.
        Row(Modifier.fillMaxSize()) {
            // Back sits beside the header rather than over it: height is what's short.
            Row(Modifier.weight(WIDE_HEADER).fillMaxHeight()) {
                IconButton(onClick = actions.navigator::back) {
                    Icon(Glyphs.Down, contentDescription = "Back", modifier = Modifier.rotate(BACK_ROTATION))
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = Gap)) {
                    AlbumHeader(album, actions, menus, WIDE_COVER_WIDTH)
                }
                others()
            }
            GrippedColumn(Modifier.weight(1f - WIDE_HEADER).fillMaxHeight(), content = rows)
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            BackRow(actions.navigator::back, buttons = others)
            GrippedColumn(Modifier.fillMaxSize()) {
                item { AlbumHeader(album, actions, menus, COVER_WIDTH) }
                rows()
            }
        }
    }
}

/** The way to this album's other versions, where it has any. */
@Composable
private fun OtherVersions(
    album: TrackGroup,
    state: LibraryState,
    actions: LibraryActions,
) {
    val versions = state.catalog.versions[album.key].orEmpty()
    VersionPicker(versions, album.key) { actions.navigator.replace(DetailKind.Album, it) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumHeader(
    album: TrackGroup,
    actions: LibraryActions,
    menus: Menus,
    coverWidth: Float,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        AlbumArt(
            path = album.tracks.firstOrNull()?.path,
            sizePx = COVER_PX,
            corner = CoverCorner,
            modifier =
                Modifier
                    .fillMaxWidth(coverWidth)
                    .aspectRatio(1f)
                    .combinedClickable(onClick = {}, onLongClick = { menus.group(DetailKind.Album, album) }),
        )
        Text(
            album.name,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = Side, end = Side, top = Side),
        )
        val first = album.tracks.firstOrNull()
        val artist = tagValues(first?.albumArtist).firstOrNull() ?: tagValues(first?.artist).firstOrNull()
        val linked = artist != null && album.detail != VARIOUS
        Text(
            album.detail,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier =
                Modifier
                    .clickable(enabled = linked) { actions.openArtist(artist.orEmpty()) }
                    .padding(Side, Gap),
        )
        Text(
            albumFacts(album),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PlayButtons(
            onPlay = { actions.play(album.tracks) },
            onShuffle = { actions.shuffle(album.tracks) },
            onQueue = { actions.addToQueue(album.tracks) },
        )
    }
}

/** "2019 · 12 songs · 48 min" */
private fun albumFacts(album: TrackGroup): String {
    val minutes = album.tracks.sumOf { it.durationMs ?: 0L } / MS_PER_MINUTE
    return listOfNotNull(
        albumYear(album)?.toString(),
        count(album.tracks.size, "song"),
        "$minutes min".takeIf { minutes > 0 },
    ).joinToString(" · ")
}

@Suppress("LongParameterList") // one row and what its taps do
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NumberedRow(
    track: TrackEntity,
    title: String,
    shape: RowShape,
    albumArtist: String,
    after: (String) -> String?,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val taps = rowTaps(track.id.toString(), onClick, onLongClick)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .picked(taps.selected)
                .combinedClickable(onClick = taps.onClick, onLongClick = taps.onLongClick)
                .padding(shape.side, shape.vertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Gap),
    ) {
        if (taps.selected) {
            Icon(Glyphs.Check, contentDescription = "Selected", modifier = Modifier.width(NumberWidth))
        } else {
            Text(track.trackNumber?.toString() ?: "-", color = quiet, modifier = Modifier.width(NumberWidth))
        }
        Column(Modifier.weight(1f)) {
            MarkedTitle(track.path, track.title) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = it,
                )
            }
            // Only worth a line when it isn't simply the album's artist.
            val artist = AlbumArtistLine.under(track, albumArtist, after)
            if (artist != null) {
                Text(
                    artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = quiet,
                    // "(of Band)" makes for a long line.
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        TrackLength(track.durationMs)
    }
}

private const val VARIOUS = "Various artists"
private const val COVER_PX = 720
private const val COVER_WIDTH = 0.7f
private const val WIDE_COVER_WIDTH = 0.38f
private const val BACK_ROTATION = 90f
private const val WIDE_HEADER = 0.48f
private const val MS_PER_MINUTE = 60_000L
private val CoverCorner = 16.dp
private val Side = 16.dp
private val Gap = 8.dp
private val NumberWidth = 28.dp
