package dev.nocturne.player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import dev.nocturne.library.LibraryContract
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.RoomTrackStore
import dev.nocturne.library.scan.LibraryScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The music folder, the permission to read it, and the scan that fills the
 * library from it. Create it while the activity is being constructed: it
 * registers for results.
 */
class LibraryKeeper(private val activity: ComponentActivity) {
    var isScanning by mutableStateOf(false)
        private set

    val musicDir: File get() = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)

    private val preferences get() = activity.getSharedPreferences("library", Context.MODE_PRIVATE)

    private val permissionLauncher =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) scan()
        }

    private val audioPermission: String
        get() =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

    private val canReadMusic: Boolean
        get() = ContextCompat.checkSelfPermission(activity, audioPermission) == PackageManager.PERMISSION_GRANTED

    private val tagsOutdated: Boolean
        get() = preferences.getInt(TAGS_KEY, 0) < LibraryContract.TAGS_VERSION

    fun rescan() {
        if (canReadMusic) scan() else permissionLauncher.launch(audioPermission)
    }

    /**
     * For a library that already exists: asks for permission again if it has
     * gone (Android can take it back), and reads the files once more, in the
     * background, if an older parser scanned them.
     */
    fun checkOnStart() {
        activity.lifecycleScope.launch {
            val dao = LibraryDatabase.getInstance(activity.applicationContext).dao()
            if (withContext(Dispatchers.IO) { dao.count() } == 0) return@launch
            if (!canReadMusic) {
                permissionLauncher.launch(audioPermission)
            } else if (tagsOutdated) {
                scan()
            } else {
                withContext(Dispatchers.IO) { Durations.fill(activity, dao) }
            }
        }
    }

    private fun scan() {
        if (isScanning) return
        isScanning = true
        activity.lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                val dir = musicDir
                if (dir.isDirectory) {
                    val database = LibraryDatabase.getInstance(activity.applicationContext)
                    LibraryScanner().scan(dir.toPath(), RoomTrackStore.from(database), rereadAll = tagsOutdated)
                    preferences.edit().putInt(TAGS_KEY, LibraryContract.TAGS_VERSION).apply()
                    Durations.fill(activity, database.dao())
                }
            }
            isScanning = false
        }
    }

    private companion object {
        const val TAGS_KEY = "tags_version"
    }
}
