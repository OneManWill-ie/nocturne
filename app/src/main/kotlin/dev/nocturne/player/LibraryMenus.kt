package dev.nocturne.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity

private class MenuAction(val label: String, val run: () -> Unit)

@Composable
private fun ActionDialog(
    title: String,
    actions: List<MenuAction>,
    onDismiss: () -> Unit,
    footer: @Composable () -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                for (action in actions) {
                    TextButton(
                        onClick = {
                            action.run()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(action.label) }
                }
                footer()
            }
        },
        confirmButton = {},
    )
}

@Composable
fun TrackMenu(
    track: TrackEntity,
    actions: LibraryActions,
    onDismiss: () -> Unit,
) {
    val favorite = if (track.favorite) "Remove from favorites" else "Add to favorites"
    ActionDialog(
        title = track.title,
        actions =
            listOf(
                MenuAction("Play next") { actions.playNext(listOf(track)) },
                MenuAction("Add to queue") { actions.addToQueue(listOf(track)) },
                MenuAction(favorite) { actions.track.setFavorite(track, !track.favorite) },
            ),
        onDismiss = onDismiss,
    ) {
        StarBar(rating = track.rating, onRate = {
            actions.track.rate(track, it)
            onDismiss()
        })
    }
}

/** For an album, artist, genre, folder or playlist. */
@Composable
fun GroupMenu(
    group: TrackGroup,
    actions: LibraryActions,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    ActionDialog(
        title = group.name,
        actions =
            listOf(
                MenuAction("View songs", onOpen),
                MenuAction("Play") { actions.play(group.tracks) },
                MenuAction("Shuffle") { actions.shuffle(group.tracks) },
                MenuAction("Play next") { actions.playNext(group.tracks) },
                MenuAction("Add to queue") { actions.addToQueue(group.tracks) },
            ),
        onDismiss = onDismiss,
    )
}
