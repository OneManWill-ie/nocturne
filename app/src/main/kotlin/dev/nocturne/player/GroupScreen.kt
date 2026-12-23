package dev.nocturne.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.TrackGroup

/** The songs of one album, artist, genre, folder or playlist. */
@Composable
fun GroupScreen(
    group: TrackGroup,
    currentId: String?,
    actions: LibraryActions,
    menus: MenuTargets,
    onBack: () -> Unit,
) {
    // The empty pointerInput stops touches reaching the pages underneath.
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).pointerInput(Unit) {}) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = HeaderPadding, bottom = HeaderPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Glyphs.Down, contentDescription = "Back", modifier = Modifier.rotate(BACK_ROTATION))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    group.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    group.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { actions.shuffle(group.tracks) }) {
                Icon(Glyphs.Shuffle, contentDescription = "Shuffle")
            }
            IconButton(onClick = { actions.play(group.tracks) }) {
                Icon(Glyphs.Play, contentDescription = "Play", tint = MaterialTheme.colorScheme.primary)
            }
        }
        GroupSongs(group, currentId, actions, menus)
    }
}

@Composable
private fun GroupSongs(
    group: TrackGroup,
    currentId: String?,
    actions: LibraryActions,
    menus: MenuTargets,
) {
    val lines = group.lines
    // For a playlist, where each line's song sits among the ones that were found.
    val positions = lines?.runningFold(0) { found, line -> if (line.track == null) found else found + 1 }
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(lines ?: group.tracks) { row, _ ->
            val track = if (lines == null) group.tracks[row] else lines[row].track
            if (track == null) {
                MissingRow(lines!![row].path)
            } else {
                TrackRow(
                    track = track,
                    isCurrent = currentId == track.id.toString(),
                    onClick = { actions.play(group.tracks, positions?.get(row) ?: row) },
                    onLongClick = { menus.track(track) },
                )
            }
        }
    }
}

private const val BACK_ROTATION = 90f
private val HeaderPadding = 8.dp
