package dev.nocturne.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.media3.session.MediaController
import dev.nocturne.library.browse.Catalog
import dev.nocturne.library.browse.buildCatalog
import dev.nocturne.library.db.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Library with the mini-player under it; Now Playing and the queue slide over. */
@Composable
fun NocturneApp(
    controller: MediaController?,
    tracks: List<TrackEntity>,
    library: AppLibrary,
) {
    val nowPlaying = rememberNowPlaying(controller)
    val byId = remember(tracks) { tracks.associateBy { it.id.toString() } }
    val playerSheet = rememberSheetState()
    val queueSheet = rememberSheetState()
    val player = controller?.takeIf { nowPlaying.hasQueue }
    // Null until first built, so "no music" never flashes up.
    var catalog by remember { mutableStateOf<Catalog?>(null) }
    LaunchedEffect(tracks) {
        catalog = withContext(Dispatchers.Default) { buildCatalog(tracks, library.musicRoot) }
    }
    // Held on to, so the library is only redrawn when what it shows has changed.
    val actions = remember(controller) { LibraryActions(controller, library.rescan, library.setFavorite) }
    val libraryState =
        remember(catalog, nowPlaying.mediaId, library.isScanning) {
            catalog?.let { LibraryState(it, nowPlaying.mediaId, library.isScanning, library.musicRoot) }
        }

    Box(
        modifier =
            Modifier.onSizeChanged {
                playerSheet.heightPx = it.height.toFloat()
                queueSheet.heightPx = it.height.toFloat()
            },
    ) {
        Column {
            if (libraryState != null) {
                LibraryScreen(libraryState, actions, Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (player != null) MiniPlayer(player, nowPlaying, byId, playerSheet)
        }
        if (player != null) {
            Sheet(playerSheet, Modifier.playerDrag(playerSheet, queueSheet)) {
                NowPlayingScreen(
                    player,
                    nowPlaying,
                    byId,
                    library.setFavorite,
                    onClose = { playerSheet.show(false) },
                    onShowQueue = { queueSheet.show(true) },
                )
            }
            // The empty pointerInput stops touches reaching Now Playing underneath.
            Sheet(queueSheet, Modifier.pointerInput(Unit) {}) {
                QueueScreen(player, nowPlaying, byId, queueSheet)
            }
        }
    }
    // The handler declared last wins, so Back closes the queue first.
    BackHandler(enabled = player != null && playerSheet.isOpen) { playerSheet.show(false) }
    BackHandler(enabled = player != null && queueSheet.isOpen) { queueSheet.show(false) }
}
