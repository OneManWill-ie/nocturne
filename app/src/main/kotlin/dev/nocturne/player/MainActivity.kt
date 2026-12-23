@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.player

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.RoomTrackStore
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.scan.LibraryScanner
import dev.nocturne.playback.PlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * M2 now-playing: a minimal player screen fully driven by the Media3 session
 * state (the D9 push-state pattern — the UI is a session client, nothing
 * else). Scan-and-play covers the "plays local files" acceptance; the real
 * library UI is M3.
 */
class MainActivity : ComponentActivity() {
    private val controllerState = mutableStateOf<MediaController?>(null)
    private var controller: MediaController? = null

    private val permissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted -> if (granted) scanAndPlay() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    NowPlayingScreen(
                        controller = controllerState.value,
                        onScan = ::requestPermissionAndScan,
                    )
                }
            }
        }
        lifecycleScope.launch {
            val token =
                SessionToken(
                    this@MainActivity,
                    ComponentName(this@MainActivity, PlaybackService::class.java),
                )
            val future = MediaController.Builder(this@MainActivity, token).buildAsync()
            future.addListener(
                {
                    controller = future.get()
                    controllerState.value = controller
                },
                ContextCompat.getMainExecutor(this@MainActivity),
            )
        }
    }

    override fun onDestroy() {
        controller?.release()
        controller = null
        controllerState.value = null
        super.onDestroy()
    }

    private fun requestPermissionAndScan() {
        val permission =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
        val granted = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        if (granted) scanAndPlay() else permissionLauncher.launch(permission)
    }

    private fun scanAndPlay() {
        val mediaController = controller ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
            if (dir == null || !dir.isDirectory) return@launch
            val database = LibraryDatabase.getInstance(applicationContext)
            val store = RoomTrackStore.from(database)
            LibraryScanner().scan(dir.toPath(), store)
            val items = database.dao().all().map(TrackEntity::toMediaItem)
            withContext(Dispatchers.Main) {
                if (items.isNotEmpty()) {
                    mediaController.setMediaItems(items)
                    mediaController.prepare()
                    mediaController.play()
                }
            }
        }
    }
}

private fun TrackEntity.toMediaItem(): MediaItem =
    MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(Uri.fromFile(File(path)))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .build(),
        )
        .build()

@Composable
private fun NowPlayingScreen(
    controller: MediaController?,
    onScan: () -> Unit,
) {
    var isPlaying by remember { mutableStateOf(false) }
    var hasQueue by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf<String?>(null) }
    var artist by remember { mutableStateOf<String?>(null) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(controller) {
        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    title = mediaItem?.mediaMetadata?.title?.toString()
                    artist = mediaItem?.mediaMetadata?.artist?.toString()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    hasQueue = (controller?.mediaItemCount ?: 0) > 0
                }
            }
        controller?.addListener(listener)
        hasQueue = (controller?.mediaItemCount ?: 0) > 0
        onDispose { controller?.removeListener(listener) }
    }

    LaunchedEffect(controller, isPlaying) {
        while (isPlaying) {
            positionMs = controller?.currentPosition ?: 0L
            durationMs = controller?.duration ?: 0L
            delay(POSITION_POLL_MS)
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Gap, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title ?: "Nocturne",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = artist ?: NOT_SET,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = formatTime(positionMs) + " / " + formatTime(durationMs),
            style = MaterialTheme.typography.bodyMedium,
        )
        TransportRow(controller = controller, isPlaying = isPlaying, hasQueue = hasQueue)
        if (!hasQueue) {
            Button(onClick = onScan) { Text(text = "Scan Music folder and play") }
        }
    }
}

@Composable
private fun TransportRow(
    controller: MediaController?,
    isPlaying: Boolean,
    hasQueue: Boolean,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
        Button(
            onClick = { controller?.seekToPreviousMediaItem() },
            enabled = hasQueue,
        ) { Text(text = "Prev") }
        Button(
            onClick = {
                if (isPlaying) controller?.pause() else controller?.play()
            },
            enabled = hasQueue,
        ) { Text(text = if (isPlaying) "Pause" else "Play") }
        Button(
            onClick = { controller?.seekToNextMediaItem() },
            enabled = hasQueue,
        ) { Text(text = "Next") }
    }
}

internal fun formatTime(ms: Long): String {
    if (ms <= 0L) return ZERO_TIME
    val totalSeconds = ms / MS_PER_SECOND
    val minutes = totalSeconds / SECONDS_PER_MINUTE
    val seconds = totalSeconds % SECONDS_PER_MINUTE
    return minutes.toString() + ":" + seconds.toString().padStart(TWO_DIGITS, '0')
}

private const val NOT_SET = "—"
private const val ZERO_TIME = "0:00"
private const val POSITION_POLL_MS = 500L
private const val MS_PER_SECOND = 1000L
private const val SECONDS_PER_MINUTE = 60L
private const val TWO_DIGITS = 2
private val ScreenPadding = 24.dp
private val Gap = 12.dp
