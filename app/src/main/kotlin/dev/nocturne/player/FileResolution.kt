package dev.nocturne.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.library.tags.FlacParser
import dev.nocturne.library.tags.Resolution
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** A FLAC file's bit depth and sample rate, read from its header; null for anything else. */
@Composable
fun rememberResolution(track: TrackEntity?): Resolution? {
    val path = track?.path?.takeIf { it.endsWith(".flac", ignoreCase = true) }
    var found by remember(path) { mutableStateOf<Resolution?>(null) }
    LaunchedEffect(path) {
        if (path != null) {
            found =
                withContext(Dispatchers.IO) {
                    runCatching { FileTagSource(File(path).toPath()).use(FlacParser::resolution) }.getOrNull()
                }
        }
    }
    return found
}
