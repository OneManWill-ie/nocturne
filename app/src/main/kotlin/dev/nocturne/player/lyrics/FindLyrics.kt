package dev.nocturne.player.lyrics

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.library.RatingSaver
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long a song has to have been on before it is looked up by itself. */
private const val SETTLE_MS = 2_000L

/** The button under "No lyrics found", and what came of pressing it. */
@Composable
fun FindOnline(
    track: TrackEntity,
    durationMs: () -> Long,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var looking by remember(track.path) { mutableStateOf(false) }
    var came by remember(track.path) { mutableStateOf<Finding?>(null) }
    when {
        looking -> Text("Looking…", color = Color.White)
        came == Finding.Nothing -> Text("LRCLIB has none for this song", color = Color.White)
        else -> {
            if (came == Finding.Unreachable) Text("Couldn't reach LRCLIB", color = Color.White)
            TextButton(
                onClick = {
                    val length = track.durationMs ?: durationMs()
                    if (length > 0) {
                        looking = true
                        scope.launch {
                            came = LyricSearch.find(context, track, length)
                            looking = false
                        }
                    }
                },
            ) { Text("Find lyrics online") }
        }
    }
}

/** Offered only for lyrics that were looked up, in case they are the wrong ones. */
@Composable
fun RemoveFound(path: String) {
    val context = LocalContext.current.applicationContext
    val back = LyricShelf.justSaved.holds(path)
    val ours = remember(path, LyricShelf.version, back) { LyricShelf.isFound(context, path) }
    if (!ours) return
    TextButton(onClick = { RatingSaver.scope.launch { LyricShelf.remove(context, path) } }) {
        Text("Remove found lyrics")
    }
}

/**
 * Notes each change of song, after which saved lyrics are no longer offered for
 * removal. It listens to the player, so that changes with the screen off count.
 */
@Composable
private fun SettleSavedLyrics(player: Player?) {
    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) = LyricShelf.justSaved.nowOn(mediaItem?.mediaId)
            }
        player?.let {
            it.addListener(listener)
            LyricShelf.justSaved.nowOn(it.currentMediaItem?.mediaId)
        }
        onDispose { player?.removeListener(listener) }
    }
}

/** Looks up the playing song's lyrics when it has none, if that is switched on. */
@Composable
fun LyricAutoFind(
    player: Player?,
    track: TrackEntity?,
    playing: Boolean,
) {
    SettleSavedLyrics(player)
    val on = rememberLyricSettings().autoFind
    val context = LocalContext.current.applicationContext
    LaunchedEffect(track?.path, on, playing) {
        if (!on || !playing || track == null) return@LaunchedEffect
        // Songs skipped past are not asked about.
        delay(SETTLE_MS)
        val length = track.durationMs ?: player?.duration ?: 0L
        if (length > 0 && LyricSearch.wanted(context, track.path)) LyricSearch.find(context, track, length)
    }
}
