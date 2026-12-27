package dev.nocturne.player.nowplaying

import android.content.Context
import android.media.MediaScannerConnection
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.tags.TranslatedTitleWriter
import dev.nocturne.player.files.FileAccess
import dev.nocturne.player.library.RatingSaver
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Writes a found translation into the song's own tags, when that is wanted and allowed. */
object TranslationSaver {
    fun save(
        context: Context,
        path: String,
        title: String,
    ) {
        val app = context.applicationContext
        if (!FileAccess.canWrite(app)) return
        // Shares the rating saver's queue, so two edits never meet in one file.
        RatingSaver.scope.launch {
            val file = File(path)
            if (withContext(RatingSaver.writer) { TranslatedTitleWriter.write(file.toPath(), title) }) {
                val dao = LibraryDatabase.getInstance(app).dao()
                dao.byPath(path)?.let { dao.setSize(it.id, file.length()) }
                MediaScannerConnection.scanFile(app, arrayOf(path), null, null)
            }
        }
    }
}
