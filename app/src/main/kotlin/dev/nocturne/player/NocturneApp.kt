package dev.nocturne.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.media3.session.MediaController
import dev.nocturne.library.db.TrackEntity

/** Library with the mini-player under it; Now Playing and the queue slide over. */
@Composable
fun NocturneApp(
    controller: MediaController?,
    tracks: List<TrackEntity>,
    isScanning: Boolean,
    onScan: () -> Unit,
) {
    val nowPlaying = rememberNowPlaying(controller)
    val byId = remember(tracks) { tracks.associateBy { it.id.toString() } }
    val playerSheet = rememberSheetState()
    val queueSheet = rememberSheetState()
    val player = controller?.takeIf { nowPlaying.hasQueue }

    Box(
        modifier =
            Modifier.onSizeChanged {
                playerSheet.heightPx = it.height.toFloat()
                queueSheet.heightPx = it.height.toFloat()
            },
    ) {
        Column {
            LibraryScreen(controller, tracks, nowPlaying.mediaId, isScanning, onScan, Modifier.weight(1f))
            if (player != null) MiniPlayer(player, nowPlaying, byId, playerSheet)
        }
        if (player != null) {
            Sheet(playerSheet, Modifier.playerDrag(playerSheet, queueSheet)) {
                NowPlayingScreen(
                    player,
                    nowPlaying,
                    byId,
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
