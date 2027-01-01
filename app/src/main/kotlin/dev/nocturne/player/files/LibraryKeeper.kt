package dev.nocturne.player.files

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
import dev.nocturne.library.scan.pickedFolder
import dev.nocturne.player.lyrics.LyricReading
import dev.nocturne.player.ui.picked
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    val isScanning get() = Scans.isScanning
    val status get() = Scans.status
    private val notifier = ScanNotifier(activity)

    // Set once a folder is chosen, so that screens redraw.
    private var picked by mutableStateOf<String?>(null)

    /** Where the library is: the chosen folder, or the phone's Music folder. */
    val musicDir: File
        get() = picked?.let(::File) ?: folderIn(activity)

    private val preferences get() = activity.getSharedPreferences("library", Context.MODE_PRIVATE)

    private val permissionLauncher =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) scan()
        }

    private val notifyPermission =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    private val folderPicker =
        activity.registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) use(uri)
        }

    private val canReadMusic: Boolean
        get() = canRead(activity)

    private val tagsOutdated: Boolean
        get() = preferences.getInt(Scans.TAGS_KEY, 0) < LibraryContract.TAGS_VERSION

    fun dismissStatus() = Scans.dismiss()

    fun chooseFolder() {
        if (!isScanning) folderPicker.launch(null)
    }

    private fun use(tree: Uri) {
        val path = folderPicked(activity, tree) ?: return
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
                // With no version noted, the first scan never finished: carry it on.
                scan(rereadAll = preferences.contains(Scans.TAGS_KEY))
            } else {
                withContext(Dispatchers.IO) { Durations.fill(activity, dao) }
                LyricReading.readAhead(activity)
            }
        }
    }

    /**
     * Looks for new, changed and removed files, quietly: on coming back to the
     * app, and every so often while it stays open. [MediaWatch] looks sooner
     * when Android says something changed.
     */
    fun keepFresh() {
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val since = Scans.lastLook?.let { SystemClock.elapsedRealtime() - it }
                if (since == null || since >= BACK_AGAIN_MS) refresh()
                while (true) {
                    delay(WHILE_OPEN_MS)
                    refresh()
                }
            }
        }
    }

    private fun refresh() {
        if (mayLook(activity)) Scans.quick(activity, musicDir)
    }

    private fun scan(rereadAll: Boolean = true) {
        if (isScanning) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifier.allowed) {
            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        Scans.full(activity, musicDir, rereadAll)
    }

    companion object {
        /** Where the chosen folder is kept in the "library" preferences. */
        const val FOLDER_KEY = "music_folder"

        fun folderIn(context: Context): File =
            context.getSharedPreferences("library", Context.MODE_PRIVATE).getString(FOLDER_KEY, null)?.let(::File)
                ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)

        /**
         * Whether the files may be looked over unasked. Only for a library that
         * has been scanned: the first scan is the user's to ask for.
         */
        fun mayLook(context: Context): Boolean {
            val kept = context.getSharedPreferences("library", Context.MODE_PRIVATE)
            val scanned = kept.getInt(Scans.TAGS_KEY, 0) >= LibraryContract.TAGS_VERSION
            return scanned && canRead(context) && ScanChoices(context).findsNew
        }

        private val audioPermission: String
            get() =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.READ_MEDIA_AUDIO
                } else {
                    Manifest.permission.READ_EXTERNAL_STORAGE
                }

        private fun canRead(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED

        /** The folder behind what the system's picker gave back; null, and said so, if there is none. */
        fun folderPicked(
            context: Context,
            tree: Uri,
        ): String? {
            val path =
                tree.takeIf { it.authority == STORAGE_PROVIDER }?.let {
                    val id = DocumentsContract.getTreeDocumentId(it)
                    pickedFolder(id, Environment.getExternalStorageDirectory().path)
                }
            if (path != null && File(path).isDirectory) return path
            val message = "Choose a folder on the phone's storage or SD card"
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            return null
        }

        private const val STORAGE_PROVIDER = "com.android.externalstorage.documents"
        private const val BACK_AGAIN_MS = 30_000L
        private const val WHILE_OPEN_MS = 600_000L
    }
}
