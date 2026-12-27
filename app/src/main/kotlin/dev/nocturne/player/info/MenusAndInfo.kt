package dev.nocturne.player.info

import androidx.compose.runtime.Composable
import androidx.media3.session.MediaController
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.library.LibraryActions
import dev.nocturne.player.library.LibraryState
import dev.nocturne.player.library.MenuHost
import dev.nocturne.player.library.Menus
import dev.nocturne.player.nowplaying.appliedGainDb

/** Everything that opens over a page: the menus, and the info page for a song. */
@Suppress("LongParameterList") // what they read and where they can lead
@Composable
fun MenusAndInfo(
    menus: Menus,
    actions: LibraryActions,
    state: LibraryState,
    player: MediaController?,
    byId: Map<String, TrackEntity>,
    /** Puts the player and queue away so that a page gone to can be seen. */
    uncover: () -> Unit,
) {
    // Under the menus, so that one can still open over it.
    menus.info?.let { track ->
        // The gain in force is only known for the song that is playing.
        val playing = player?.currentMediaItem?.mediaId == track.id.toString()
        val applied = if (player != null && playing) appliedGainDb(player, byId) else null
        val links =
            InfoLinks(track, actions, state) {
                menus.info = null
                uncover()
            }
        TrackInfo(track, applied, links) { menus.info = null }
    }
    MenuHost(menus, actions, state, uncover)
}
