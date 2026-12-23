package dev.nocturne.player

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.lyrics.LyricIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File

/** One index for the process, so its file is only read once. */
private object Indexes {
    private var index: LyricIndex? = null

    @Synchronized
    fun get(context: Context): LyricIndex =
        index ?: LyricIndex(File(context.applicationContext.filesDir, "lyric_lines")).also { index = it }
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
    tracks: List<TrackEntity>,
): LyricMatches {
    val context = LocalContext.current
    val index = remember { Indexes.get(context) }
    var read by remember(tracks) { mutableIntStateOf(0) }
    LaunchedEffect(on, tracks) {
        if (!on) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            index.refresh(tracks.map { it.path }, keepGoing = { isActive }) { done ->
                if (done % REPORT_EVERY == 0 || done == tracks.size) read = done
            }
        }
    }
    val byPath = remember(tracks) { tracks.associateBy { it.path } }
    var found by remember { mutableStateOf(LyricMatches()) }
    LaunchedEffect(query, on, byPath, read) {
        found =
            withContext(Dispatchers.Default) {
                val hits = if (on) index.find(query).filter { it.path in byPath } else emptyList()
                LyricMatches(hits.mapNotNull { byPath[it.path] }, hits.map { it.line })
            }
    }
    return if (on) found.copy(read = read, total = tracks.size) else LyricMatches()
}

private const val REPORT_EVERY = 50
