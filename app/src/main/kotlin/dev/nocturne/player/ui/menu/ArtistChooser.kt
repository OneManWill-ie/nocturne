package dev.nocturne.player.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.count
import dev.nocturne.library.browse.tagValues
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.pictures.GroupArt
import dev.nocturne.player.pictures.subjectOf
import dev.nocturne.player.ui.LocalAppearance

/** Which of the several artists [track] is by to go to; [known] are the library's. */
@Composable
fun ArtistChooser(
    track: TrackEntity,
    known: List<TrackGroup>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // Each with their songs, where the library lists them as an artist.
    val artists = tagValues(track.artist).map { name -> name to known.firstOrNull { it.key == name.lowercase() } }
    val header: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(Side, 0.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Go to artist", style = MaterialTheme.typography.titleMedium)
            Text(
                track.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    PopupSheet(track.path, onDismiss, header) { close ->
        val pick: (String) -> Unit = {
            onPick(it)
            close()
        }
        when (LocalAppearance.current.menuShape) {
            MenuShape.Tiles -> Cards(artists, pick)
            MenuShape.Round -> Listed(artists, pick)
            MenuShape.Art -> Faces(artists, pick)
        }
    }
}

/** An artist's name, and their songs if they are listed. */
private typealias Listing = Pair<String, TrackGroup?>

/** A card to each. */
@Composable
private fun Cards(
    artists: List<Listing>,
    pick: (String) -> Unit,
) {
    for (artist in artists) {
        val card =
            Modifier.padding(Side, CardGap).clip(RoundedCornerShape(CardCorner)).background(menuColours().block)
        Named(artist, SquareCorner, card) { pick(artist.first) }
    }
}

/** All in one block, with round pictures. */
@Composable
private fun Listed(
    artists: List<Listing>,
    pick: (String) -> Unit,
) {
    val block = Modifier.padding(Side, CardGap).clip(RoundedCornerShape(CardCorner)).background(menuColours().block)
    Column(block) {
        artists.forEachIndexed { index, artist ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = Side), color = Color.White.copy(LINE))
            Named(artist, Avatar, Modifier) { pick(artist.first) }
        }
    }
}

@Composable
private fun Named(
    artist: Listing,
    corner: Dp,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(Side, RowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Side),
    ) {
        Picture(artist, Avatar, corner)
        Column {
            val name = MaterialTheme.typography.bodyLarge
            Text(artist.first, style = name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            artist.second?.let {
                Text(
                    count(it.tracks.size, "song"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Large round pictures, three to a row. */
@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun Faces(
    artists: List<Listing>,
    pick: (String) -> Unit,
) {
    FlowRow(Modifier.fillMaxWidth().padding(FaceGap), horizontalArrangement = Arrangement.Center) {
        for (artist in artists) {
            Column(
                modifier = Modifier.width(FaceRoom).clickable { pick(artist.first) }.padding(FaceGap),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Picture(artist, Face, Face)
                Text(
                    artist.first,
                    Modifier.padding(top = FaceGap),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Their icon, else a cover of theirs. */
@Composable
private fun Picture(
    artist: Listing,
    size: Dp,
    corner: Dp,
) {
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val subject = artist.second?.let { subjectOf(it, true) }
    GroupArt(subject, artist.second?.let(::ownCover), pixels, corner, Modifier.size(size))
}

/** A song of theirs first and foremost, so that guesting on one doesn't lend them its cover. */
private fun ownCover(group: TrackGroup): String? {
    val own = group.tracks.firstOrNull { tagValues(it.artist).firstOrNull()?.lowercase() == group.key }
    return (own ?: group.tracks.firstOrNull())?.path
}

private val Side = 14.dp
private val CardGap = 4.dp
private val CardCorner = 16.dp
private val SquareCorner = 10.dp
private val RowPadding = 9.dp
private val Avatar = 42.dp
private val Face = 78.dp
private val FaceRoom = 112.dp
private val FaceGap = 8.dp
private const val LINE = 0.09f
