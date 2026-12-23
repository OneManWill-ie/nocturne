package dev.nocturne.player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.nocturne.library.LibraryContract
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.RoomTrackStore
import dev.nocturne.library.scan.LibraryScanner
import dev.nocturne.library.scan.isInside
import dev.nocturne.library.scan.pickedFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The music folder, the permission to read it, and the scan that fills the
 * library from it. Create it while the activity is being constructed: it
 * registers for results.
 */
class LibraryKeeper(
    private val activity: ComponentActivity,
    private val onFolderChanged: () -> Unit,
) {
    var isScanning by mutableStateOf(false)
        private set

    // One scan at a time, asked for or not.
    private val scanning = Mutex()
    private var lastLook: Long? = null

    // Set once a folder is chosen, so that screens redraw.
    private var picked by mutableStateOf<String?>(null)

    /** Where the library is: the chosen folder, or the phone's Music folder. */
    val musicDir: File
        get() =
            (picked ?: preferences.getString(FOLDER_KEY, null))?.let(::File)
                ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)

    private val preferences get() = activity.getSharedPreferences("library", Context.MODE_PRIVATE)

    private val permissionLauncher =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) scan()
        }

    private val folderPicker =
        activity.registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) use(uri)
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

    fun chooseFolder() {
        if (!isScanning) folderPicker.launch(null)
    }

    private fun use(tree: Uri) {
        val path =
            tree.takeIf { it.authority == STORAGE_PROVIDER }?.let {
                val id = DocumentsContract.getTreeDocumentId(it)
                pickedFolder(id, Environment.getExternalStorageDirectory().path)
            }
        if (path == null || !File(path).isDirectory) {
            val message = "Choose a folder on the phone's storage or SD card"
            Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
            return
        }
        preferences.edit().putString(FOLDER_KEY, path).apply()
        picked = path
        onFolderChanged()
        rescan()
    }

    /** Reads every file again. New and changed ones are otherwise found by [keepFresh]. */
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

    /**
     * Looks for new, changed and removed files, quietly: on coming back to the
     * app, and every so often while it stays open.
     */
    fun keepFresh() {
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val since = lastLook?.let { SystemClock.elapsedRealtime() - it }
                if (since == null || since >= BACK_AGAIN_MS) refresh()
                while (true) {
                    delay(WHILE_OPEN_MS)
                    refresh()
                }
            }
        }
    }

    /** Only for a library that has been scanned: the first scan is the user's to ask for. */
    private fun refresh() {
        val ready = preferences.contains(TAGS_KEY) && canReadMusic && !tagsOutdated
        if (!ready || isScanning) return
        activity.lifecycleScope.launch { update(rereadAll = false) }
    }

    private fun scan() {
        if (isScanning) return
        isScanning = true
        activity.lifecycleScope.launch {
            update(rereadAll = true)
            isScanning = false
        }
    }

    private suspend fun update(rereadAll: Boolean) {
        scanning.withLock {
            withContext(Dispatchers.IO) {
                val dir = musicDir
                if (dir.isDirectory) {
                    val database = LibraryDatabase.getInstance(activity.applicationContext)
                    // The library is one folder: songs from a previous choice go.
                    database.dao().allPaths()
                        .filterNot { isInside(it, dir.path) }
                        .chunked(SQL_BATCH)
                        .forEach { database.dao().deleteByPaths(it) }
                    val store = RoomTrackStore.from(database)
                    val report = LibraryScanner().scan(dir.toPath(), store, rereadAll = rereadAll)
                    preferences.edit().putInt(TAGS_KEY, LibraryContract.TAGS_VERSION).apply()
                    if (report.filesParsed > 0) Durations.fill(activity, database.dao())
                }
            }
            lastLook = SystemClock.elapsedRealtime()
        }
    }

    private companion object {
        const val TAGS_KEY = "tags_version"
        const val FOLDER_KEY = "music_folder"
        const val STORAGE_PROVIDER = "com.android.externalstorage.documents"
        const val SQL_BATCH = 500
        const val BACK_AGAIN_MS = 30_000L
        const val WHILE_OPEN_MS = 600_000L
    }
}
