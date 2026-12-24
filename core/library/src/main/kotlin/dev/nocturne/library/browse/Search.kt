package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import java.text.Normalizer

private val accents = Regex("[\\u0300-\\u036f]+")
private val joiners = Regex("['\u2019./-]")
private val gaps = Regex("\\s+")

/**
 * [text] as searching compares it: lower case, without accents or the marks
 * that join a name, so "acdc" finds AC/DC and "beyonce" finds Beyoncé.
 */
fun foldForSearch(text: String): String =
    Normalizer.normalize(
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(accents, ""),
        Normalizer.Form.NFC,
    ).lowercase().replace(joiners, "")

/** The words of a query, each of which has to be found somewhere. */
fun searchWords(query: String): List<String> = foldForSearch(query).split(gaps).filter(String::isNotEmpty)

data class SearchResults(
    val artists: List<TrackGroup> = emptyList(),
    val albums: List<TrackGroup> = emptyList(),
    val playlists: List<TrackGroup> = emptyList(),
    val songs: List<TrackEntity> = emptyList(),
) {
    val isEmpty: Boolean get() = artists.isEmpty() && albums.isEmpty() && playlists.isEmpty() && songs.isEmpty()
}

/** [query] as a regular expression that ignores case, or null while it isn't a valid one. */
fun searchPattern(query: String): Regex? {
    if (query.isEmpty()) return null
    return runCatching { Regex(query, RegexOption.IGNORE_CASE) }.getOrNull()
}

/** The library folded once, so each keystroke only compares. */
class SearchIndex(
    tracks: List<TrackEntity>,
    artists: List<TrackGroup> = emptyList(),
    albums: List<TrackGroup> = emptyList(),
) {
    private class Entry<T>(val item: T, val name: String, val all: String)

    private val songs =
        tracks.map { track ->
            val title = foldForSearch(track.title)
            val others = listOfNotNull(track.artist, track.album, track.albumArtist).joinToString("\n")
            Entry(track, title, "$title\n${foldForSearch(others)}")
        }
    private val artists = artists.map { foldForSearch(it.name).let { name -> Entry(it, name, name) } }
    private val albums =
        albums.map { album ->
            val name = foldForSearch(album.name)
            Entry(album, name, "$name\n${foldForSearch(album.detail)}")
        }

    /** Songs whose title matches come first, those starting with the query before the rest. */
    fun find(
        query: String,
        playlists: List<TrackGroup> = emptyList(),
    ): SearchResults {
        val words = searchWords(query)
        if (words.isEmpty()) return SearchResults()
        val phrase = words.joinToString(" ")
        return SearchResults(
            artists = artists.matching(words),
            albums = albums.matching(words),
            playlists = playlists.filter { list -> foldForSearch(list.name).let { name -> words.all { it in name } } },
            songs =
                songs.filter { entry -> words.all { it in entry.all } }
                    .sortedBy { entry ->
                        when {
                            entry.name.startsWith(phrase) -> 0
                            words.all { it in entry.name } -> 1
                            else -> 2
                        }
                    }.map { it.item },
        )
    }

    /**
     * The same by regular expression. It is tried on each tag as written, so ^ and
     * $ mean the start and end of a title or name, and accents count.
     */
    fun matching(
        pattern: Regex,
        playlists: List<TrackGroup> = emptyList(),
    ): SearchResults {
        fun found(text: String?) = text != null && pattern.containsMatchIn(text)
        return SearchResults(
            artists = artists.map { it.item }.filter { found(it.name) },
            albums = albums.map { it.item }.filter { found(it.name) },
            playlists = playlists.filter { found(it.name) },
            songs =
                songs.map { it.item }
                    .filter { track ->
                        found(track.title) || found(track.album) || found(track.albumArtist) ||
                            track.artist?.split(';')?.any(::found) == true
                    }.sortedBy { !found(it.title) },
        )
    }

    // An album found by its artist alone would be every album of theirs; the name has to take part.
    private fun List<Entry<TrackGroup>>.matching(words: List<String>): List<TrackGroup> =
        filter { entry -> words.all { it in entry.all } && words.any { it in entry.name } }.map { it.item }
}
