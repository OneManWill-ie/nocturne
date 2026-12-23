package dev.nocturne.player

import android.content.Context
import android.media.MediaScannerConnection
import android.widget.Toast
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.RatingWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Records a rating in the library and, when allowed, in the file's own tags. */
object RatingSaver {
    // Outlives the screen: a half-finished save should still finish.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // One file at a time, so two quick taps can't rewrite the same file at once.
    private val writer = Dispatchers.IO.limitedParallelism(1)

    fun save(
        context: Context,
        track: TrackEntity,
        stars: Int,
        intoFile: Boolean,
    ) {
        val app = context.applicationContext
        scope.launch {
            val dao = LibraryDatabase.getInstance(app).dao()
            dao.setRating(track.id, stars)
            if (!intoFile) return@launch
            val file = File(track.path)
            if (withContext(writer) { RatingWriter.write(file.toPath(), stars) }) {
                dao.setSize(track.id, file.length())
                MediaScannerConnection.scanFile(app, arrayOf(track.path), null, null)
            } else {
                val message = "Couldn't write to this file, so the rating is kept in the app only"
                Toast.makeText(app, message, Toast.LENGTH_LONG).show()
            }
        }
    }
}
