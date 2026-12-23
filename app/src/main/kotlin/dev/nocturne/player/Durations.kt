package dev.nocturne.player

import android.content.Context
import android.provider.MediaStore
import dev.nocturne.library.browse.durationsToFill
import dev.nocturne.library.db.LibraryDao

/** Song lengths, which the tag reader doesn't work out: Android has already measured them. */
object Durations {
    /** Call off the main thread, with permission to read music. */
    suspend fun fill(
        context: Context,
        dao: LibraryDao,
    ) {
        val tracks = dao.all()
        if (tracks.none { it.durationMs == null }) return
        val found = durationsToFill(tracks, measured(context))
        if (found.isNotEmpty()) dao.setDurations(found)
    }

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
