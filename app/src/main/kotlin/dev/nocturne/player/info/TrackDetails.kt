package dev.nocturne.player.info

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.AllTags
import dev.nocturne.library.tags.ArtExtractor
import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.library.tags.FolderArt
import dev.nocturne.playback.analysis.AudioShape
import dev.nocturne.playback.analysis.shapeOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** What has to be read from the file itself; the library has the rest. */
data class TrackDetails(
    val tags: Map<String, List<String>> = emptyMap(),
    /** The cover described; null when there is none. */
    val cover: String? = null,
    val shape: AudioShape? = null,
)

@Composable
fun rememberTrackDetails(track: TrackEntity): TrackDetails {
    var details by remember(track.path) { mutableStateOf(TrackDetails()) }
    LaunchedEffect(track.path) {
        details = withContext(Dispatchers.IO) { read(track.path) }
    }
    return details
}

private fun read(path: String): TrackDetails {
    val file = File(path).toPath()
    val inside =
        runCatching {
            FileTagSource(file).use { AllTags.extract(it) to ArtExtractor.extract(it) }
        }.getOrNull()
    val embedded = inside?.second
    val beside = if (embedded == null && FolderArt.enabled) FolderArt.beside(file) else null
    val cover = embedded?.let { described(it, "in the file") } ?: beside?.let { described(it, "from the folder") }
    return TrackDetails(inside?.first.orEmpty(), cover, shapeOf(path))
}

private fun described(
    picture: ByteArray,
    where: String,
): String {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(picture, 0, picture.size, bounds)
    return InfoText.picture(bounds.outWidth, bounds.outHeight, bounds.outMimeType, picture.size, where)
}
