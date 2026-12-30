package dev.nocturne.player.files

import android.content.Context
import android.media.MediaMetadataRetriever
import android.provider.MediaStore
import dev.nocturne.library.browse.durationsFromFiles
import dev.nocturne.library.browse.durationsToFill
import dev.nocturne.library.browse.firstLength
import dev.nocturne.library.db.LibraryDao
import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.library.tags.HeaderLength
import java.io.File

/** Song lengths, which the tag reader doesn't work out: Android has usually measured them already. */
object Durations {
    private const val SAVE_EVERY = 100

    /**
     * Call off the main thread, with permission to read music. [onOpening] is
     * told of each file Android knew no length for, as it is about to be opened.
     */
    suspend fun fill(
        context: Context,
        dao: LibraryDao,
        onOpening: (nth: Int, total: Int, path: String) -> Unit = { _, _, _ -> },
    ) {
        val tracks = dao.all()
        if (tracks.none { it.durationMs == null }) return
        val found = durationsToFill(tracks, measured(context))
        if (found.isNotEmpty()) dao.setDurations(found)
        // Some phones' indexes leave many files out; those are opened one at a time.
        val missed = tracks.filter { it.durationMs == null && it.id !in found }
        var opened = 0
        for (some in missed.chunked(SAVE_EVERY)) {
            val read =
                durationsFromFiles(some) { path ->
                    onOpening(++opened, missed.size, path)
                    lengthOf(path)
                }
            if (read.isNotEmpty()) dao.setDurations(read)
        }
    }

    private fun lengthOf(path: String): Long? = firstLength(path, ::fromAndroid, ::fromHeader)

    private fun fromHeader(path: String): Long? {
        return runCatching { FileTagSource(File(path).toPath()).use(HeaderLength::millis) }.getOrNull()
    }

    private fun fromAndroid(path: String): Long? =
        runCatching {
            val reader = MediaMetadataRetriever()
            try {
                reader.setDataSource(path)
                reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            } finally {
                reader.release()
            }
        }.getOrNull()

    // DATA is the file's path, which is what the library is keyed by.
    @Suppress("DEPRECATION")
    private fun measured(context: Context): Map<String, Long> {
        val columns = arrayOf(MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.DURATION)
        val lengths = HashMap<String, Long>()
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        context.contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val path = cursor.getString(0) ?: continue
                lengths[path] = cursor.getLong(1)
            }
        }
        return lengths
    }
}
