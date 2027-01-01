package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/** What goes between several artists where they are shown; [ArtistSeparators] keeps the choice. */
@Volatile
var artistMark: String = ", "

/** A ';'-joined artist tag as it reads on screen and in the notification. */
fun joinArtists(
    joined: String?,
    mark: String = artistMark,
): String? = joined?.split(';')?.map(String::trim)?.filter(String::isNotEmpty)?.joinToString(mark)?.ifEmpty { null }

/** The names in [joined] other than [owners]', still ';'-joined; null when none is left. */
fun artistsBesides(
    joined: String?,
    owners: Collection<String>,
): String? {
    val said = owners.mapTo(HashSet()) { it.trim().lowercase() }
    return tagValues(joined).filterNot { it.lowercase() in said }.joinToString(";").ifEmpty { null }
}

/** Stands for "feat.", "ft." and "featuring" among the separators. */
const val FEATURING = "feat."

// The full stop keeps a name ending in "Feat" whole.
private const val FEAT_WORDS = """(?:feat\.|ft\.|featuring(?=\s))\s*"""

// "(feat. B)" or "[ft. B]": the guest is what's inside, brackets within it and all.
private val bracketedGuest =
    Regex("""\s*[(\[]\s*$FEAT_WORDS((?:[^()\[\]]|\([^()]*\))*)[)\]]""", RegexOption.IGNORE_CASE)

/**
 * One artist tag as the names in it, joined with ';' like any tag that holds
 * several. [separators] are the marks the user says come between names; one that
 * is a word ("x", "vs") only counts with space around it.
 */
fun splitArtists(
    joined: String?,
    separators: Collection<String>,
): String? {
    val pattern = separatorPattern(separators)
    if (joined == null || pattern == null) return joined
    val unbracketed = if (FEATURING in separators) bracketedGuest.replace(joined, ";$1") else joined
    val names =
        unbracketed.split(';')
            .flatMap { it.split(pattern) }
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinctBy(String::lowercase)
    return if (names.isEmpty()) joined else names.joinToString(";")
}

/** [tracks] with their artist and album artist tags split. */
fun withSplitArtists(
    tracks: List<TrackEntity>,
    separators: Collection<String>,
): List<TrackEntity> =
    if (separators.isEmpty()) {
        tracks
    } else {
        tracks.map {
            it.copy(
                artist = splitArtists(it.artist, separators),
                albumArtist = splitArtists(it.albumArtist, separators),
            )
        }
    }

private fun separatorPattern(separators: Collection<String>): Regex? {
    val parts =
        separators.filter(String::isNotBlank).map {
            val word = it.trim()
            when {
                it == FEATURING -> """\s+$FEAT_WORDS"""
                word.first().isLetterOrDigit() && word.last().isLetterOrDigit() -> """\s+${Regex.escape(word)}\s+"""
                else -> Regex.escape(word)
            }
        }
    return if (parts.isEmpty()) null else Regex(parts.joinToString("|"), RegexOption.IGNORE_CASE)
}
