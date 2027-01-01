package dev.nocturne.player.files

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import dev.nocturne.library.scan.measuring
import dev.nocturne.player.ScanService
import dev.nocturne.player.asked
import dev.nocturne.player.lyrics.LyricReading
import dev.nocturne.player.playlists.PlaylistPlaces
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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

    /** The scan asked for, for [ScanService] to wait on. */
    var asked: Job? = null
        private set

    /** When the files were last looked at, on the uptime clock. */
    var lastLook: Long? = null
        private set

    /** Goes up with every look, for what else is read from the files. */
    var looks by mutableIntStateOf(0)
        private set

    fun dismiss() {
        status = null
    }

    /**
     * A scan the user asked for, saying how it goes: every file again, or with
     * [rereadAll] off only those not yet read, to finish a scan cut short.
     */
    fun full(
        context: Context,
        dir: File,
        rereadAll: Boolean = true,
    ) {
        if (isScanning) return
        isScanning = true
        status = ScanStatus(dir.path)
        val app = context.applicationContext
        asked =
            scope.launch {
                try {
                    read(app, dir, rereadAll, telling = Telling(ScanNotifier(app)))
                } finally {
                    isScanning = false
                }
            }
        ScanService.start(app)
    }

    /**
     * A [quick] look, once any scan that was asked for is over: it may already
     * have passed what changed. [allowed] is asked after it, as a first scan is
     * what makes looking unasked allowed.
     */
    fun lookAgain(
        context: Context,
        dir: File,
        allowed: () -> Boolean = { true },
    ) {
        val app = context.applicationContext
        scope.launch {
            asked?.join()
            if (allowed()) quick(app, dir)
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
                if (!dir.isDirectory) {
                    telling?.note("The folder isn't there, so the library has been left as it was")
                    return@withContext
                }
                if (telling != null && MediaIndex.decidesWhatIsSeen(context)) {
                    telling.note("Asking Android to list the folder's files")
                    MediaIndex.refresh(context, dir)
                }
                val database = LibraryDatabase.getInstance(context)
                // The library is one folder: songs from a previous choice go.
                database.dao().allPaths()
                    .filterNot { isInside(it, dir.path) }
                    .chunked(SQL_BATCH)
                    .forEach { database.dao().deleteByPaths(it) }
                val store = RoomTrackStore.from(database)
                val choices = ScanChoices(context)
                catchUpChanged(context, database)
                val scanner =
                    LibraryScanner(skipMarked = choices.skipsMarked, changedCountsAsNew = choices.changedCountsAsNew)
                val report =
                    scanner.scan(dir.toPath(), store, rereadAll = rereadAll, onProgress = { progress ->
                        telling?.say(progress)
                    })
                context.getSharedPreferences("library", Context.MODE_PRIVATE)
                    .edit().putInt(TAGS_KEY, LibraryContract.TAGS_VERSION).apply()
                // Said to be finished only after this: it can take minutes, and the spinner turns all the while.
                if (report.filesParsed > 0) {
                    Durations.fill(context, database.dao()) { nth, total, path -> telling?.measure(nth, total, path) }
                }
                PlaylistPlaces(context).remember(report.playlists)
                telling?.end(report)
                LyricReading.readAhead(context)
            }
            lastLook = SystemClock.elapsedRealtime()
            looks++
        }
    }

    /**
     * Once: songs saved over in the last week were held at their old date by
     * earlier versions, which is what one just retagged would be looked for by.
     */
    private suspend fun catchUpChanged(
        context: Context,
        database: LibraryDatabase,
    ) {
        val kept = context.getSharedPreferences("library", Context.MODE_PRIVATE)
        if (kept.getBoolean(CAUGHT_UP_KEY, false)) return
        if (ScanChoices(context).changedCountsAsNew) {
            database.dao().arriveAgain(since = System.currentTimeMillis() - WEEK_MS)
        }
        kept.edit().putBoolean(CAUGHT_UP_KEY, true).apply()
    }

    /** Keeps the strip on screen and the notification up with a watched scan. */
    private class Telling(private val notifier: ScanNotifier) {
        private var told = 0L

        fun note(line: String) {
            status = status?.let { it.copy(log = it.log + line) }?.also(notifier::show)
        }

        fun say(progress: LibraryScanner.ScanProgress) {
            status?.after(progress)?.let(::move)
        }

        fun measure(
            nth: Int,
            total: Int,
            path: String,
        ) {
            status?.measuring(nth, total, File(path).name)?.let(::move)
        }

        private fun move(next: ScanStatus) {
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
    private const val CAUGHT_UP_KEY = "changed_caught_up"
    private const val WEEK_MS = 604_800_000L
    private const val SQL_BATCH = 500
    private const val NOTIFY_EVERY_MS = 500L
}

/** The choices about scanning, all on unless switched off. */
class ScanChoices(context: Context) {
    private val preferences = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    /** Whether new songs are looked for without being asked. */
    var findsNew: Boolean
        get() = preferences.getBoolean(FINDS_NEW, true)
        set(value) = preferences.edit().putBoolean(FINDS_NEW, value).apply()

    /** Whether folders holding a .nomedia file are left out. */
    var skipsMarked: Boolean
        get() = preferences.getBoolean(SKIPS_MARKED, true)
        set(value) = preferences.edit().putBoolean(SKIPS_MARKED, value).apply()

    /** Whether a song saved over from outside, as by retagging, counts as recently added. */
    var changedCountsAsNew: Boolean
        get() = preferences.getBoolean(CHANGED_NEW, true)
        set(value) = preferences.edit().putBoolean(CHANGED_NEW, value).apply()

    private companion object {
        const val CHANGED_NEW = "changed_counts_as_new"
        const val FINDS_NEW = "find_new_songs"
        const val SKIPS_MARKED = "skip_nomedia"
    }
}
