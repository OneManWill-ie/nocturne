package dev.nocturne.player.lyrics

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.browse.searchPattern
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.lyrics.LyricIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The words of every song's lyrics, one index for the process. It is brought up
 * to date after scans, so that a search finds it ready.
 */
object LyricReading {
    private var kept: LyricIndex? = null
    private val scope = MainScope()
    private val turn = Mutex()

    /** How many songs have been looked at, by whoever is looking. */
    var read by mutableIntStateOf(0)
        private set

    @Synchronized
    fun index(context: Context): LyricIndex =
        kept ?: LyricIndex(File(context.applicationContext.filesDir, "lyric_lines"), LyricShelf.kept(context))
            .also { kept = it }

    suspend fun bringUpToDate(
        context: Context,
        paths: List<String>,
    ) = turn.withLock {
        withContext(Dispatchers.IO) {
            index(context).refresh(paths, keepGoing = { isActive }) { done ->
                if (done % REPORT_EVERY == 0 || done == paths.size) read = done
            }
        }
    }

    /** Does it out of anyone's way, unless that is switched off. */
    fun readAhead(context: Context) {
        val app = context.applicationContext
        if (!LyricStore(app).load().readAhead) return
        scope.launch {
            val paths = withContext(Dispatchers.IO) { LibraryDatabase.getInstance(app).dao().allPaths() }
            bringUpToDate(app, paths)
        }
    }

    private const val REPORT_EVERY = 50
}

/** Songs found by their lyrics, and how far reading the lyrics has got. */
data class LyricMatches(
    val songs: List<TrackEntity> = emptyList(),
    /** For each of [songs], the line that matched. */
    val lines: List<String> = emptyList(),
    val read: Int = 0,
    val total: Int = 0,
) {
    val isReading: Boolean get() = read < total
}

/** Lyric search for [query] among [tracks]; does nothing unless [on]. */
@Composable
fun rememberLyricMatches(
    query: String,
    on: Boolean,
    byPattern: Boolean,
    tracks: List<TrackEntity>,
): LyricMatches {
    val context = LocalContext.current
    LaunchedEffect(on, tracks) {
        if (on) LyricReading.bringUpToDate(context, tracks.map { it.path })
    }
    val byPath = remember(tracks) { tracks.associateBy { it.path } }
    val read = LyricReading.read.coerceAtMost(tracks.size)
    var found by remember { mutableStateOf(LyricMatches()) }
    LaunchedEffect(query, on, byPattern, byPath, read) {
        found =
            withContext(Dispatchers.Default) {
                val index = LyricReading.index(context)
                val all =
                    when {
                        !on -> emptyList()
                        byPattern -> searchPattern(query)?.let(index::matching).orEmpty()
                        else -> index.find(query)
                    }
                val hits = all.filter { it.path in byPath }
                LyricMatches(hits.mapNotNull { byPath[it.path] }, hits.map { it.line })
            }
    }
    return if (on) found.copy(read = read, total = tracks.size) else LyricMatches()
}
