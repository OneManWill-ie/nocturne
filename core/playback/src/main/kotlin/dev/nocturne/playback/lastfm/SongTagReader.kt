package dev.nocturne.playback.lastfm

import android.content.Context
import dev.nocturne.library.browse.ArtistSeparators
import dev.nocturne.library.browse.splitArtists
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.tags.AllTags
import dev.nocturne.library.tags.FileTagSource
import java.io.File

/** Gathers everything a format may ask about a song. */
class SongTagReader(private val context: Context) {
    private val separators = ArtistSeparators(context)

    /** The file's own tags over what the queue knew, with the app's rating as stars. */
    suspend fun read(
        path: String,
        queued: Map<String, List<String>>,
    ): Map<String, List<String>> {
        val file = File(path)
        // A file that has gone or can't be read leaves what the queue knew.
        val own = runCatching { FileTagSource(file.toPath()).use(AllTags::extract) }.getOrDefault(emptyMap())
        val rating = LibraryDatabase.getInstance(context).dao().byPath(path)?.rating ?: 0
        return completed(queued + own, file.nameWithoutExtension, rating, separators.load())
    }
}

/** [tags] with its artists told apart, and the values that are not tags of their own added. */
fun completed(
    tags: Map<String, List<String>>,
    fileName: String,
    stars: Int,
    separators: Set<String>,
): Map<String, List<String>> {
    val all = tags.toMutableMap()
    for (name in listOf("ARTIST", "ALBUMARTIST")) {
        val joined = all[name]?.joinToString(";") ?: continue
        all[name] = splitArtists(joined, separators).orEmpty().split(';').map(String::trim).filter(String::isNotEmpty)
    }
    // The file's own rating is on whatever scale its tagger used; stars are what the app shows.
    if (stars > 0) all["RATING"] = listOf(stars.toString()) else all.remove("RATING")
    all["FILENAME"] = listOf(fileName)
    all["DATE"]?.firstOrNull()?.let { date -> year.find(date)?.let { all.putIfAbsent("YEAR", listOf(it.value)) } }
    all["TRACKNUMBER"]?.let { all.putIfAbsent("TRACK", it) }
    return all
}

private val year = Regex("""\d{4}""")
