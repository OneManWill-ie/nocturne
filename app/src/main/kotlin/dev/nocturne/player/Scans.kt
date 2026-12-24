package dev.nocturne.player

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.LibraryContract
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.RoomTrackStore
import dev.nocturne.library.scan.LibraryScanner
import dev.nocturne.library.scan.ScanStatus
import dev.nocturne.library.scan.after
import dev.nocturne.library.scan.finished
import dev.nocturne.library.scan.isInside
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Scanning belongs to the app, not to a screen: turning the phone or leaving
 * the app doesn't stop one.
 */
object Scans {
    private val scope = MainScope()

    // One scan at a time, asked for or not.
    private val lock = Mutex()

    var isScanning by mutableStateOf(false)
        private set

    /** The scan asked for, while it runs and until its result is put away. */
    var status by mutableStateOf<ScanStatus?>(null)
        private set

    /** When the files were last looked at, on the uptime clock. */
    var lastLook: Long? = null
        private set

    fun dismiss() {
        status = null
    }

    /** A scan the user asked for: every file again, saying how it goes. */
    fun full(
        context: Context,
        dir: File,
    ) {
        if (isScanning) return
        isScanning = true
        status = ScanStatus(dir.path)
        val app = context.applicationContext
        scope.launch {
            try {
                read(app, dir, rereadAll = true, telling = Telling(ScanNotifier(app)))
            } finally {
                isScanning = false
            }
        }
    }

    /** A quiet look for new, changed and removed files. */
    fun quick(
        context: Context,
        dir: File,
    ) {
        if (isScanning) return
        val app = context.applicationContext
        scope.launch { read(app, dir, rereadAll = false, telling = null) }
    }

    private suspend fun read(
        context: Context,
        dir: File,
        rereadAll: Boolean,
        telling: Telling?,
    ) {
        lock.withLock {
            withContext(Dispatchers.IO) {
                if (!dir.isDirectory) return@withContext
                val database = LibraryDatabase.getInstance(context)
                // The library is one folder: songs from a previous choice go.
                database.dao().allPaths()
                    .filterNot { isInside(it, dir.path) }
                    .chunked(SQL_BATCH)
                    .forEach { database.dao().deleteByPaths(it) }
                val store = RoomTrackStore.from(database)
                val report =
                    LibraryScanner().scan(dir.toPath(), store, rereadAll = rereadAll, onProgress = { progress ->
                        telling?.say(progress)
                    })
                telling?.end(report)
                context.getSharedPreferences("library", Context.MODE_PRIVATE)
                    .edit().putInt(TAGS_KEY, LibraryContract.TAGS_VERSION).apply()
                if (report.filesParsed > 0) Durations.fill(context, database.dao())
                LyricReading.readAhead(context)
            }
            lastLook = SystemClock.elapsedRealtime()
        }
    }

    /** Keeps the strip on screen and the notification up with a watched scan. */
    private class Telling(private val notifier: ScanNotifier) {
        private var told = 0L

        fun say(progress: LibraryScanner.ScanProgress) {
            val next = status?.after(progress) ?: return
            status = next
            val now = SystemClock.elapsedRealtime()
            // Android drops notifications that come too fast.
            if (now - told >= NOTIFY_EVERY_MS) {
                told = now
                notifier.show(next)
            }
        }

        fun end(report: LibraryScanner.ScanReport) {
            status = status?.finished(report)?.also(notifier::show)
        }
    }

    const val TAGS_KEY = "tags_version"
    private const val SQL_BATCH = 500
    private const val NOTIFY_EVERY_MS = 500L
}

/** Whether new songs are looked for without being asked; on unless switched off. */
class AutoFind(context: Context) {
    private val preferences = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    var on: Boolean
        get() = preferences.getBoolean(KEY, true)
        set(value) = preferences.edit().putBoolean(KEY, value).apply()

    private companion object {
        const val KEY = "find_new_songs"
    }
}
