package dev.nocturne.player.logos

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.online.libraryLogo
import dev.nocturne.library.online.safeFileName
import dev.nocturne.library.online.savedCopy
import java.io.File
import java.io.IOException

/** Where band logos are kept: the one picked by hand, then one among the music, then one fetched. */
object LogoShelf {
    /** Counts changes, so that whatever shows a logo looks again. */
    var version by mutableIntStateOf(0)
        private set

    fun changed() {
        version++
    }

    private fun chosen(
        context: Context,
        artist: String,
    ) = File(context.filesDir, "logos/chosen/${safeFileName(artist.lowercase())}")

    fun fetched(
        context: Context,
        artist: String,
    ) = File(context.filesDir, "logos/fetched/${safeFileName(artist.lowercase())}")

    fun find(
        context: Context,
        artist: String,
        paths: List<String>,
        musicRoot: String,
    ): File? =
        chosen(context, artist).takeIf(File::isFile)
            ?: libraryLogo(paths, artist, musicRoot)
            ?: fetched(context, artist).takeIf(File::isFile)

    /** Whether there is one here that Nocturne can take away again. */
    fun removable(
        context: Context,
        artist: String,
    ) = chosen(context, artist).isFile || fetched(context, artist).isFile

    /** Whether fetching is on and gave up on this one, or was told to leave it. */
    fun lookedInVain(
        context: Context,
        artist: String,
    ) = LogoStore(context).load().fetch && LogoMisses(context).missed(artist)

    fun lookAgain(
        context: Context,
        artist: String,
    ) {
        LogoMisses(context).forget(artist)
        changed()
    }

    /** Takes a copy of the picture at [from] as [artist]'s logo. */
    fun choose(
        context: Context,
        artist: String,
        from: Uri,
    ) {
        val target = chosen(context, artist)
        target.parentFile?.mkdirs()
        try {
            context.contentResolver.openInputStream(from)?.use { input ->
                target.outputStream().use(input::copyTo)
            }
        } catch (ignored: IOException) {
            target.delete()
        }
        LogoMisses(context).forget(artist)
        changed()
    }

    /**
     * Removes Nocturne's own copies, the one it saved among the music included,
     * and stops the same one being fetched straight back.
     */
    fun remove(
        context: Context,
        artist: String,
        paths: List<String>,
        musicRoot: String,
    ) {
        savedCopy(paths, artist, musicRoot, fetched(context, artist))?.delete()
        chosen(context, artist).delete()
        fetched(context, artist).delete()
        LogoMisses(context).never(artist)
        changed()
    }
}

/** Artists not worth asking about again just yet: nothing was found, or the user said no. */
class LogoMisses(context: Context) {
    private val preferences = context.getSharedPreferences("logo_misses", Context.MODE_PRIVATE)

    fun missed(artist: String): Boolean = System.currentTimeMillis() < preferences.getLong(artist.lowercase(), 0L)

    fun miss(artist: String) = until(artist, System.currentTimeMillis() + ASK_AGAIN_MS)

    fun never(artist: String) = until(artist, Long.MAX_VALUE)

    fun forget(artist: String) = until(artist, 0L)

    /** Lets those that weren't found be asked about again; a "no" from the user stands. */
    fun retry() {
        val edit = preferences.edit()
        preferences.all.filterValues { it != Long.MAX_VALUE }.keys.forEach { edit.remove(it) }
        edit.apply()
    }

    private fun until(
        artist: String,
        time: Long,
    ) {
        preferences.edit().putLong(artist.lowercase(), time).apply()
    }

    private companion object {
        const val ASK_AGAIN_MS = 30L * 24 * 60 * 60 * 1000
    }
}
