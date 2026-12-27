package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import java.util.regex.PatternSyntaxException

/** Stands in the word list for the album with no version in its name. */
const val ORIGINAL_VERSION = "Original"

/** Which words in an album's name make it a version of another, the ones to show first listed first. */
data class VersionRules(
    /** The opening brackets looked inside: any of "([{". */
    val brackets: String = "([{",
    /** Used instead of [brackets] when set: what it matches is taken off the name, its first group naming it. */
    val pattern: String? = null,
    val words: List<String> = listOf(ORIGINAL_VERSION) + UsualVersionWords,
)

val UsualVersionWords = listOf("Deluxe", "Expanded", "Special", "Anniversary", "Remaster", "Instrumental")

/** How versions are grouped, and where. */
data class VersionGrouping(
    val rules: VersionRules = VersionRules(),
    val onArtistPages: Boolean = false,
    val inAlbumsTab: Boolean = false,
    /** An artist's song list leaves out the versions that aren't shown. */
    val hideSongs: Boolean = true,
)

/** An album name apart from which version of it it is; [label] is null for the original. */
data class AlbumName(
    val base: String,
    val label: String?,
    /** Lower is shown in preference. */
    val rank: Int,
)

/** One of an album's versions. */
data class AlbumVersion(
    val label: String,
    val rank: Int,
    val album: TrackGroup,
)

private val bracketPatterns =
    mapOf(
        '(' to "\\(([^()]*)\\)",
        '[' to "\\[([^\\[\\]]*)\\]",
        '{' to "\\{([^{}]*)\\}",
    )

/** Whether [pattern] is a regular expression at all. */
fun isUsablePattern(pattern: String): Boolean = compiled(pattern) != null

private fun compiled(pattern: String): Regex? =
    try {
        pattern.takeIf { it.isNotBlank() }?.let { Regex(it) }
    } catch (_: PatternSyntaxException) {
        null
    }

/** Reads album names by one set of [rules]. */
class VersionReader(rules: VersionRules) {
    private val patterns: List<Regex> =
        if (rules.pattern != null) {
            listOfNotNull(compiled(rules.pattern))
        } else {
            rules.brackets.mapNotNull { bracketPatterns[it]?.let(::Regex) }
        }

    private val originalRank = rules.words.indexOf(ORIGINAL_VERSION).coerceAtLeast(0)

    private val words: List<Pair<Int, Regex>> =
        rules.words.withIndex()
            .filter { (_, word) -> word != ORIGINAL_VERSION && word.isNotBlank() }
            // From the start of a word, so "Remaster" finds "Remastered".
            .map { (rank, word) ->
                rank to Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(word.trim()), RegexOption.IGNORE_CASE)
            }

    fun read(name: String): AlbumName {
        var base = name
        val labels = mutableListOf<String>()
        var rank = -1
        for (pattern in patterns) {
            base =
                pattern.replace(base) { match ->
                    val inside = match.groups.takeIf { it.size > 1 }?.get(1)?.value ?: match.value
                    val found = words.filter { it.second.containsMatchIn(inside) }.maxOfOrNull { it.first }
                    if (found == null) {
                        match.value
                    } else {
                        labels.add(inside.trim())
                        rank = maxOf(rank, found)
                        ""
                    }
                }
        }
        val rest = base.replace(spaces, " ").trim()
        return if (labels.isEmpty() || rest.isEmpty()) {
            AlbumName(name.trim(), null, originalRank)
        } else {
            AlbumName(rest, labels.joinToString(", "), rank)
        }
    }

    private companion object {
        val spaces = Regex("\\s+")
    }
}

/**
 * Each album that has other versions among [albums], by its key, to all of
 * them, the preferred one first. Albums are versions of one another when they
 * share a name without the version and the artist they're listed under.
 */
fun versionFamilies(
    albums: List<TrackGroup>,
    reader: VersionReader,
): Map<String, List<AlbumVersion>> {
    val read = albums.map { it to reader.read(it.name) }
    val families = HashMap<String, List<AlbumVersion>>()
    for (named in read.groupBy { (album, name) -> name.base.lowercase() + "\u0000" + owner(album) }.values) {
        val (originals, versions) = named.partition { it.second.label == null }
        if (versions.isEmpty()) continue
        // Two albums of the very same name are two albums, not versions: only one is the original.
        val family =
            (originals.take(1) + versions)
                .map { (album, name) -> AlbumVersion(name.label ?: ORIGINAL_VERSION, name.rank, album) }
                .sortedWith(compareBy({ it.rank }, { it.label.length }, { it.label }))
        if (family.size > 1) family.forEach { families[it.album.key] = family }
    }
    return families
}

/** A compilation's "Various artists" says nothing, so the folder above it has to. */
private fun owner(album: TrackGroup): String {
    val listed = album.detail.lowercase()
    if (listed != "various artists") return listed
    val folder = album.tracks.firstOrNull()?.folder.orEmpty()
    return listed + folder.substringBeforeLast('/')
}

/** [albums] with each family down to the best of its versions there, where the first of them stood. */
fun onePerFamily(
    albums: List<TrackGroup>,
    families: Map<String, List<AlbumVersion>>,
): List<TrackGroup> {
    val here = albums.associateBy { it.key }
    return albums
        .map { album ->
            families[album.key]?.firstNotNullOfOrNull { here[it.album.key] } ?: album
        }.distinctBy { it.key }
}

/** [tracks] without those of a version when a preferred one of the same album is among them. */
fun preferredVersionsOnly(
    tracks: List<TrackEntity>,
    families: Map<String, List<AlbumVersion>>,
): List<TrackEntity> {
    val held = tracks.mapTo(HashSet()) { albumKey(it) }
    return tracks.filter { track ->
        val key = albumKey(track)
        val best = families[key]?.first { it.album.key in held }
        best == null || best.album.key == key
    }
}

/** "N albums · M songs" for an artist with these [tracks], as their page lists them. */
fun artistTotals(
    tracks: List<TrackEntity>,
    families: Map<String, List<AlbumVersion>> = emptyMap(),
    grouping: VersionGrouping? = null,
): String {
    val grouped = grouping?.onArtistPages == true
    val preferred = if (grouped) preferredVersionsOnly(tracks, families) else tracks
    val albums = preferred.mapNotNull { it.album?.lowercase() }.distinct().size
    val songs = if (grouped && grouping?.hideSongs == true) preferred.size else tracks.size
    return "${count(albums, "album")} · ${count(songs, "song")}"
}
