package dev.nocturne.player.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.playback.lastfm.SongTagReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Every tag of the file at [path], once it has been read; null until then. */
@Composable
fun rememberFileTags(path: String?): Map<String, List<String>>? {
    val context = LocalContext.current
    var tags by remember(path) { mutableStateOf<Map<String, List<String>>?>(null) }
    LaunchedEffect(path) {
        if (path != null) tags = withContext(Dispatchers.IO) { SongTagReader(context).read(path, emptyMap()) }
    }
    return tags
}
