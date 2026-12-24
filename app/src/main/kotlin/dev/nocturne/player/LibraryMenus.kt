package dev.nocturne.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumKey
import dev.nocturne.library.browse.tagValues
import dev.nocturne.library.db.TrackEntity

/**
 * A long-pressed song; [remove] takes it out of the playlist it was pressed in,
 * [rest] is it and what follows it in that list, and [select] starts picking songs from there.
 */
class TrackTarget(
    val track: TrackEntity,
    val remove: (() -> Unit)? = null,
    val rest: List<TrackEntity> = emptyList(),
    val select: (() -> Unit)? = null,
)

class GroupTarget(val kind: DetailKind, val group: TrackGroup)

/** Which menu or chooser is up. One holder for the library and Now Playing. */
class Menus {
    var track by mutableStateOf<TrackTarget?>(null)
    var group by mutableStateOf<GroupTarget?>(null)

    /** Songs waiting for a playlist to go into. */
    var adding by mutableStateOf<List<TrackEntity>?>(null)

    /** Artists to choose between, for a song by several. */
    var artists by mutableStateOf<List<String>?>(null)

    fun track(
        track: TrackEntity,
        remove: (() -> Unit)? = null,
        rest: List<TrackEntity> = emptyList(),
        select: (() -> Unit)? = null,
    ) {
        this.track = TrackTarget(track, remove, rest, select)
    }

    fun group(
        kind: DetailKind,
        group: TrackGroup,
    ) {
        this.group = GroupTarget(kind, group)
    }

    /** Straight there for one artist, a choice for several. */
    fun goToArtist(
        track: TrackEntity,
        actions: LibraryActions,
        onNavigate: () -> Unit,
    ) {
        val names = tagValues(track.artist)
        if (names.size > 1) {
            artists = names
        } else {
            names.firstOrNull()?.let {
                actions.openArtist(it)
                onNavigate()
            }
        }
    }
}

class MenuAction(val label: String, val run: () -> Unit)

/** A dialog of one-tap choices. */
@Composable
fun ActionDialog(
    title: String,
    actions: List<MenuAction>,
    onDismiss: () -> Unit,
    footer: @Composable () -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                for (action in actions) {
                    TextButton(
                        onClick = {
                            // Closed first, so an action can open another dialog.
                            onDismiss()
                            action.run()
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

/** Draws whichever of [menus] is up. */
@Composable
fun MenuHost(
    menus: Menus,
    actions: LibraryActions,
    state: LibraryState,
    onNavigate: () -> Unit,
) {
    menus.track?.let { target ->
        // Not the song's own mark: a playlist's copy of it doesn't carry the list's say.
        val isFavorite = state.catalog.favorites.any { it.id == target.track.id }
        TrackMenu(target, isFavorite, menus, actions, onNavigate)
    }
    menus.group?.let { GroupMenu(it, menus, actions, onNavigate) }
    menus.adding?.let { AddToPlaylistDialog(it, state.playlists, actions.playlists) { menus.adding = null } }
    menus.artists?.let { names ->
        ActionDialog(
            title = "Go to artist",
            actions =
                names.map { name ->
                    MenuAction(name) {
                        actions.openArtist(name)
                        onNavigate()
                    }
                },
            onDismiss = { menus.artists = null },
        )
    }
}

@Composable
private fun TrackMenu(
    target: TrackTarget,
    isFavorite: Boolean,
    menus: Menus,
    actions: LibraryActions,
    onNavigate: () -> Unit,
) {
    val track = target.track
    val favorite = if (isFavorite) "Remove from favorites" else "Add to favorites"
    val dismiss = { menus.track = null }
    ActionDialog(
        title = track.title,
        actions =
            listOfNotNull(
                target.select?.let { MenuAction("Select", it) },
                MenuAction("Play next") { actions.playNext(listOf(track)) },
                MenuAction("Add to queue") { actions.addToQueue(listOf(track)) },
                target.rest.takeIf { it.size > 1 }?.let { rest ->
                    MenuAction("Add this and ${rest.size - 1} below to queue") { actions.addToQueue(rest) }
                },
                MenuAction("Add to playlist") { menus.adding = listOf(track) },
                albumKey(track)?.let {
                    MenuAction("Go to album") {
                        actions.openAlbum(track)
                        onNavigate()
                    }
                },
                tagValues(track.artist).firstOrNull()?.let {
                    MenuAction("Go to artist") { menus.goToArtist(track, actions, onNavigate) }
                },
                MenuAction(favorite) { actions.track.setFavorite(listOf(track), !isFavorite) },
                target.remove?.let { MenuAction("Remove from playlist", it) },
            ),
        onDismiss = dismiss,
    ) {
        StarBar(rating = track.rating, onRate = {
            actions.track.rate(track, it)
            dismiss()
        })
    }
}

/** For an album, artist, genre, folder or playlist. */
@Composable
private fun GroupMenu(
    target: GroupTarget,
    menus: Menus,
    actions: LibraryActions,
    onNavigate: () -> Unit,
) {
    val group = target.group
    // An album's artist is the album artist, else the first song's.
    val artist =
        group.tracks.firstOrNull()
            ?.takeIf { target.kind == DetailKind.Album }
            ?.let { tagValues(it.albumArtist).firstOrNull() ?: tagValues(it.artist).firstOrNull() }
    ActionDialog(
        title = group.name,
        actions =
            listOfNotNull(
                MenuAction("Play") { actions.play(group.tracks) },
                MenuAction("Shuffle") { actions.shuffle(group.tracks) },
                MenuAction("Play next") { actions.playNext(group.tracks) },
                MenuAction("Add to queue") { actions.addToQueue(group.tracks) },
                MenuAction("Add to playlist") { menus.adding = group.tracks },
                artist?.let {
                    MenuAction("Go to artist") {
                        actions.openArtist(it)
                        onNavigate()
                    }
                },
            ),
        onDismiss = { menus.group = null },
    )
}
