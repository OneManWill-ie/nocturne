package dev.nocturne.player

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.player.art.coverBitmap
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileNotFoundException

/**
 * A song's cover, by its library id, for the car's screen. Read-only, and
 * covers are all it gives out: never a path, a tag or the music.
 */
class ArtProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(
        uri: Uri,
        mode: String,
    ): ParcelFileDescriptor {
        val context = context ?: throw FileNotFoundException()
        val id = uri.lastPathSegment?.toLongOrNull()
        if (mode != "r" || id == null) throw FileNotFoundException(uri.toString())
        val file = cover(context, id) ?: throw FileNotFoundException(uri.toString())
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    /** Called off the main thread, so it may wait for the database and the file. */
    private fun cover(
        context: Context,
        id: Long,
    ): File? =
        runBlocking {
            val track = LibraryDatabase.getInstance(context).dao().byIds(listOf(id)).firstOrNull()
            track?.let {
                val folder = File(context.cacheDir, "car_art").apply { mkdirs() }
                // A retagged file gets a new name, so an old cover is never shown.
                val file = File(folder, "$id-${it.lastModifiedMs}.jpg")
                if (!file.exists()) {
                    val art = coverBitmap(it.path, COVER_PX) ?: return@runBlocking null
                    val half = File(folder, "${file.name}.part")
                    half.outputStream().use { out -> art.compress(Bitmap.CompressFormat.JPEG, QUALITY, out) }
                    half.renameTo(file)
                }
                file
            }
        }

    override fun getType(uri: Uri): String = "image/jpeg"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    private companion object {
        const val COVER_PX = 320
        const val QUALITY = 85
    }
}
