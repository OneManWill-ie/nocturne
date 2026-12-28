package dev.nocturne.player.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.AudioBytes
import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.library.tags.Resolution
import dev.nocturne.library.tags.Resolutions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** What a file's own headers say about its sound. */
data class FileFacts(
    /** Bit depth and sample rate, for a lossless file only. */
    val resolution: Resolution?,
    /** Its size without the tags and cover art. */
    val audioBytes: Long,
)

// Kept, so a screen laid out again shows them at once while they are re-read.
private val alreadyRead = ConcurrentHashMap<String, FileFacts>()

/** Read off the main thread; null the first time until then. */
@Composable
fun rememberFileFacts(track: TrackEntity?): FileFacts? {
    val path = track?.path
    var found by remember(path) { mutableStateOf(path?.let(alreadyRead::get)) }
    LaunchedEffect(path) {
        if (path != null) {
            found =
                withContext(Dispatchers.IO) {
                    runCatching {
                        FileTagSource(File(path).toPath()).use {
                            FileFacts(Resolutions.of(it), AudioBytes.of(it))
                        }
                    }.getOrNull()?.also { alreadyRead[path] = it }
                }
        }
    }
    return found
}
