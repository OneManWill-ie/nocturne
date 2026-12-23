@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.player

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.RoomTrackStore
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.scan.LibraryScanner
import dev.nocturne.playback.PlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * M3: library browse + queue persistence. The UI is a session client (D9);
 * the service owns the player and the queue sync (PlayerQueueSync).
 */
class MainActivity : ComponentActivity() {
    private val controllerState = mutableStateOf<MediaController?>(null)
    private val tracksState = mutableStateOf<List<TrackEntity>>(emptyList())
    private val scanningState = mutableStateOf(false)
    private var controllerFuture: ListenableFuture<MediaController>? = null

    private val permissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted -> if (granted) scan() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContent {
            NocturneTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    NocturneApp(
                        controller = controllerState.value,
                        tracks = tracksState.value,
                        isScanning = scanningState.value,
                        onScan = ::requestPermissionAndScan,
                    )
                }
            }
        }
        buildController()
        loadTracks()
    }

    override fun onDestroy() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        controllerState.value = null
        super.onDestroy()
    }

    private fun buildController() {
        lifecycleScope.launch {
            val token =
                SessionToken(
                    this@MainActivity,
                    ComponentName(this@MainActivity, PlaybackService::class.java),
                )
            val future = MediaController.Builder(this@MainActivity, token).buildAsync()
            controllerFuture = future
            future.addListener(
                {
                    if (!future.isCancelled) controllerState.value = future.get()
                },
                ContextCompat.getMainExecutor(this@MainActivity),
            )
        }
    }

    private fun loadTracks() {
        lifecycleScope.launch(Dispatchers.IO) {
            val dao = LibraryDatabase.getInstance(applicationContext).dao()
            tracksState.value = dao.allByTitle()
        }
    }

    private fun requestPermissionAndScan() {
        val permission =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
        val granted = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        if (granted) scan() else permissionLauncher.launch(permission)
    }

    private fun scan() {
        if (scanningState.value) return
        scanningState.value = true
        lifecycleScope.launch(Dispatchers.IO) {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
            if (dir != null && dir.isDirectory) {
                val database = LibraryDatabase.getInstance(applicationContext)
                val store = RoomTrackStore.from(database)
                LibraryScanner().scan(dir.toPath(), store)
            }
            tracksState.value =
                LibraryDatabase.getInstance(applicationContext).dao().allByTitle()
            withContext(Dispatchers.Main) {
                scanningState.value = false
            }
        }
    }
}
