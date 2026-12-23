package dev.nocturne.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.media3.session.MediaController
import dev.nocturne.library.db.TrackEntity

/** Library with the mini-player under it, and Now Playing sliding over both. */
@Composable
fun NocturneApp(
    controller: MediaController?,
    tracks: List<TrackEntity>,
    isScanning: Boolean,
    onScan: () -> Unit,
) {
    val nowPlaying = rememberNowPlaying(controller)
    val byId = remember(tracks) { tracks.associateBy { it.id.toString() } }
    val track = byId[nowPlaying.mediaId]
    var expanded by rememberSaveable { mutableStateOf(false) }

    Box {
        Column {
            LibraryScreen(controller, tracks, nowPlaying.mediaId, isScanning, onScan, Modifier.weight(1f))
            if (controller != null && nowPlaying.hasQueue) {
                MiniPlayer(controller, nowPlaying, track?.path, onOpen = { expanded = true })
            }
        }
        AnimatedVisibility(
            visible = expanded && controller != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            controller?.let { NowPlayingScreen(it, nowPlaying, track, onClose = { expanded = false }) }
        }
    }
    BackHandler(enabled = expanded) { expanded = false }
}
