package dev.nocturne.player.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.art.AlbumArt
import dev.nocturne.player.logos.LogoRow
import dev.nocturne.player.logos.rememberListLogo
import dev.nocturne.player.nowplaying.displayArtist
import dev.nocturne.player.nowplaying.formatTime
import dev.nocturne.player.pictures.GroupArt
import dev.nocturne.player.pictures.IconImage
import dev.nocturne.player.pictures.Subject
import dev.nocturne.player.pictures.rememberIcon
import dev.nocturne.player.pictures.subjectOf
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.picked
import dev.nocturne.player.ui.rowTaps

/** A two-line row with a thumbnail: the shape of every list in the library. */
@OptIn(ExperimentalFoundationApi::class)
@Suppress("LongParameterList") // what a row shows and what it does
@Composable
internal fun MediaRow(
    artPath: String?,
    corner: Dp,
    title: String,
    subtitle: String,
    titleColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    selected: Boolean = false,
    /** Whose icon goes in place of the cover, where they have one. */
    subject: Subject? = null,
    /** The title is a song's, so carries its marks. */
    song: Boolean = false,
    trailing: @Composable () -> Unit = {},
) {
    val thumbnailPx = with(LocalDensity.current) { Thumbnail.roundToPx() }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .picked(selected)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(RowSide, RowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        Box(Modifier.size(Thumbnail), contentAlignment = Alignment.Center) {
            GroupArt(subject, artPath, thumbnailPx, corner, Modifier.size(Thumbnail))
            if (selected) PickedMark(Modifier.size(Thumbnail), corner)
        }
        Column(modifier = Modifier.weight(1f)) {
            MarkedTitle(artPath.takeIf { song }, title) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = it,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

/** A folder to open, drawn as one rather than by a cover from inside it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderRow(
    name: String,
    detail: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(RowSide, RowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        Box(Modifier.size(Thumbnail), contentAlignment = Alignment.Center) {
            Icon(Glyphs.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A song's length, down the right-hand side of every list of songs. */
@Composable
fun TrackLength(
    ms: Long?,
    modifier: Modifier = Modifier,
) {
    if (ms == null) return
    Text(
        text = formatTime(ms),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
fun TrackRow(
    track: TrackEntity,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    /** Said under the title in place of the artist and album. */
    detail: String? = null,
) {
    val taps = rowTaps(track.id.toString(), onClick, onLongClick)
    MediaRow(
        artPath = track.path,
        corner = RowCorner,
        title = track.title,
        subtitle = detail ?: listOfNotNull(displayArtist(track.artist), track.album).joinToString(" · "),
        titleColor = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        onClick = taps.onClick,
        onLongClick = taps.onLongClick,
        selected = taps.selected,
        song = true,
        trailing = { TrackLength(track.durationMs) },
    )
}

/** A tick over the cover of a picked song. */
@Composable
fun PickedMark(
    modifier: Modifier,
    corner: Dp,
) {
    val color = MaterialTheme.colorScheme.primary.copy(alpha = MARK_ALPHA)
    Box(modifier.background(color, RoundedCornerShape(corner)), contentAlignment = Alignment.Center) {
        Icon(Glyphs.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.onPrimary)
    }
}

@Composable
fun GroupRow(
    group: TrackGroup,
    round: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    subtitle: String = group.detail,
) {
    // A round row is an artist's.
    val logo = if (round) rememberListLogo(group) else null
    if (logo != null) {
        // The logo stands for the name. An icon of their own keeps its place beside it.
        val icon = rememberIcon(subjectOf(group, round))
        LogoRow(logo, group.name, subtitle, onClick, onLongClick) {
            if (icon != null) IconImage(icon, Thumbnail / 2, Modifier.size(Thumbnail))
        }
    } else {
        MediaRow(
            artPath = group.tracks.firstOrNull()?.path,
            subject = subjectOf(group, round),
            corner = if (round) Thumbnail / 2 else RowCorner,
            title = group.name,
            subtitle = subtitle,
            titleColor = MaterialTheme.colorScheme.onSurface,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    }
}

/** A playlist line with no file behind it: shown, dimmed, never dropped. */
@Composable
fun MissingRow(path: String) {
    val faded = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MISSING_ALPHA)
    Column(modifier = Modifier.fillMaxWidth().padding(RowSide, RowPadding)) {
        Text(path.substringAfterLast('/'), color = faded, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            "Not in the library",
            style = MaterialTheme.typography.bodySmall,
            color = faded,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumTile(
    album: TrackGroup,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    subtitle: String = album.detail,
) {
    Column(
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(TilePadding),
    ) {
        AlbumArt(
            path = album.tracks.firstOrNull()?.path,
            sizePx = TILE_ART_PX,
            corner = TileCorner,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
        )
        Text(
            text = album.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = TilePadding),
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val TILE_ART_PX = 360
private const val MARK_ALPHA = 0.85f
private const val MISSING_ALPHA = 0.55f
private val RowSide = 16.dp
private val RowPadding = 8.dp
private val RowGap = 12.dp
internal val Thumbnail = 52.dp
internal val RowCorner = 8.dp
private val TileCorner = 12.dp
private val TilePadding = 6.dp
