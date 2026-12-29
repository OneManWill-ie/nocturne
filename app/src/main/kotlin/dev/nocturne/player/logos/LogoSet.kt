package dev.nocturne.player.logos

import android.content.Context
import dev.nocturne.library.online.libraryLogo
import dev.nocturne.library.online.moreLogos
import dev.nocturne.library.online.safeFileName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * An artist's logos, of which one shows. There is only ever one unless more than
 * one is asked for in settings.
 */
object LogoSet {
    private val scope = CoroutineScope(Dispatchers.IO)

    fun all(
        context: Context,
        artist: String,
        paths: List<String>,
        musicRoot: String,
    ): List<File> {
        val choices = LogoStore(context).load()
        val own = LogoShelf.chosen(context, artist).takeIf(File::isFile)
        val beside = libraryLogo(paths, artist, musicRoot)
        val fetched = LogoShelf.fetched(context, artist).takeIf(File::isFile)
        if (!choices.several) return listOfNotNull(own ?: beside ?: fetched)
        val numbered = moreLogos(paths, artist, musicRoot, choices.more)
        val kept = listOfNotNull(own) + ownMore(context, artist) + listOfNotNull(beside) + numbered
        // A fetched one stands in only while there is nothing else.
        return kept.ifEmpty { listOfNotNull(fetched) }
    }

    /** The one showing. */
    fun current(
        context: Context,
        artist: String,
        paths: List<String>,
        musicRoot: String,
    ): File? {
        val all = all(context, artist, paths, musicRoot)
        val picked = picks(context).getString(artist.lowercase(), null)
        return all.firstOrNull { it.path == picked } ?: all.firstOrNull()
    }

    fun pick(
        context: Context,
        artist: String,
        logo: File,
    ) {
        picks(context).edit().putString(artist.lowercase(), logo.path).apply()
        LogoShelf.changed()
    }

    fun next(
        context: Context,
        artist: String,
        paths: List<String>,
        musicRoot: String,
    ) {
        val all = all(context, artist, paths, musicRoot)
        if (all.size < 2) return
        val showing = all.indexOf(current(context, artist, paths, musicRoot))
        pick(context, artist, all[(showing + 1) % all.size])
    }

    /** Picks another than the one showing, for next time, where that was asked for. */
    fun shuffle(
        context: Context,
        artist: String,
        paths: List<String>,
        musicRoot: String,
    ) {
        val app = context.applicationContext
        scope.launch {
            val choices = LogoStore(app).load()
            if (!choices.several || !choices.random) return@launch
            val showing = current(app, artist, paths, musicRoot)
            val others = all(app, artist, paths, musicRoot).filter { it != showing }
            others.randomOrNull()?.let { pick(app, artist, it) }
        }
    }

    /** Where the app keeps one more of its own: the first place, then numbered ones. */
    fun freeOwn(
        context: Context,
        artist: String,
    ): File {
        val first = LogoShelf.chosen(context, artist)
        if (!first.isFile) return first
        return generateSequence(2) { it + 1 }.map { File(moreFolder(context, artist), "$it") }.first { !it.isFile }
    }

    /** Whether [logo] is one Nocturne keeps itself, rather than a file among the music. */
    fun isOwn(
        context: Context,
        logo: File,
    ): Boolean = logo.startsWith(context.filesDir)

    /** One was removed: with none left, the same one mustn't be fetched straight back. */
    fun removed(
        context: Context,
        artist: String,
        paths: List<String>,
        musicRoot: String,
    ) {
        if (all(context, artist, paths, musicRoot).isEmpty()) LogoMisses(context).never(artist)
        LogoShelf.changed()
    }

    private fun ownMore(
        context: Context,
        artist: String,
    ): List<File> = moreFolder(context, artist).listFiles().orEmpty().sortedBy { it.name.toIntOrNull() }

    private fun moreFolder(
        context: Context,
        artist: String,
    ) = File(context.filesDir, "logos/more/${safeFileName(artist.lowercase())}")
}

private fun picks(context: Context) = context.getSharedPreferences("logo_picks", Context.MODE_PRIVATE)
