@file:Suppress("MatchingDeclarationName") // the filter and what applies it

package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/**
 * What a library page is narrowed to. [genres] are lower-case and any one of
 * them will do, while any of [without] rules a song out. A null bound is open.
 * The years and the lengths say what to keep, or with [butYears] or [butLength]
 * what to leave out: each way round shows exactly what the other hides.
 */
data class LibraryFilter(
    val genres: Set<String> = emptySet(),
    val fromYear: Int? = null,
    val toYear: Int? = null,
    val minMs: Long? = null,
    val maxMs: Long? = null,
    val without: Set<String> = emptySet(),
    val butYears: Boolean = false,
    val butLength: Boolean = false,
) {
    val isOn: Boolean
        get() = genres.isNotEmpty() || without.isNotEmpty() || asksYears || asksLength

    internal val asksYears: Boolean get() = fromYear != null || toYear != null
    internal val asksLength: Boolean get() = minMs != null || maxMs != null

    /** For keeping between runs; [decodeFilter] reads it back. */
    fun encode(): String =
        listOf(
            genres.joinToString(GENRE_GAP),
            fromYear,
            toYear,
            minMs,
            maxMs,
            without.joinToString(GENRE_GAP),
            butYears,
            butLength,
        ).joinToString(FIELD_GAP) { it?.toString().orEmpty() }
}

fun decodeFilter(saved: String?): LibraryFilter {
    val fields = saved.orEmpty().split(FIELD_GAP)
    val field = { at: Int -> fields.getOrElse(at) { "" } }
    val names = { at: Int -> field(at).split(GENRE_GAP).filter(String::isNotEmpty).toSet() }
    return LibraryFilter(
        genres = names(0),
        fromYear = field(FROM).toIntOrNull(),
        toYear = field(TO).toIntOrNull(),
        minMs = field(MIN).toLongOrNull(),
        maxMs = field(MAX).toLongOrNull(),
        without = names(WITHOUT),
        butYears = field(BUT_YEARS).toBoolean(),
        butLength = field(BUT_LENGTH).toBoolean(),
    )
}

fun filterTracks(
    tracks: List<TrackEntity>,
    filter: LibraryFilter,
): List<TrackEntity> =
    if (!filter.isOn) {
        tracks
    } else {
        tracks.filter { filter.keeps(listOf(it), it.durationMs) }
    }

/**
 * A group stays if any of its songs has one of the genres, any of them is from
 * the years, and all of them together are the length. One song with a genre or
 * year being left out is enough to leave out the group. It keeps all its songs.
 */
fun filterGroups(
    groups: List<TrackGroup>,
    filter: LibraryFilter,
): List<TrackGroup> =
    if (!filter.isOn) {
        groups
    } else {
        groups.filter { filter.keeps(it.tracks, groupLength(it)) }
    }

private fun LibraryFilter.keeps(
    songs: List<TrackEntity>,
    length: Long?,
): Boolean =
    (genres.isEmpty() || songs.any { it.isOneOf(genres) }) &&
        songs.none { it.isOneOf(without) } &&
        (!asksYears || songs.any(::inYears) != butYears) &&
        (!asksLength || inLength(length) != butLength)

private fun TrackEntity.isOneOf(genres: Set<String>): Boolean {
    if (genres.isEmpty()) return false
    return tagValues(genre).any { it.lowercase() in genres }
}

private fun LibraryFilter.inYears(track: TrackEntity): Boolean {
    val year = track.year
    return year != null && year >= (fromYear ?: year) && year <= (toYear ?: year)
}

// To the second, as lengths are shown: a song listed as 3:30 is "at most 3:30".
private fun LibraryFilter.inLength(ms: Long?): Boolean {
    val length = ms?.let { it / MS_PER_SECOND * MS_PER_SECOND }
    return length != null && length >= (minMs ?: length) && length <= (maxMs ?: length)
}

/**
 * A typed length: whole minutes ("45"), or "3:30" and "1:05:00". A dot or comma
 * does for the colon, which number keypads lack, so seconds take two digits and
 * "2.5" is not read as either two and a half minutes or 2:05.
 */
fun parseLength(text: String): Long? {
    val parts = text.trim().split(':', '.', ',')
    val numbers = parts.mapNotNull { it.toIntOrNull()?.takeIf { n -> n >= 0 } }
    // Only the first may run past a minute's worth.
    val sound =
        parts.size <= MOST_PARTS &&
            numbers.size == parts.size &&
            parts.drop(1).all { it.length == 2 } &&
            numbers.drop(1).all { it < SECONDS_PER_MINUTE } &&
            numbers.first() <= MOST_MINUTES
    if (!sound) return null
    val typed = numbers.fold(0L) { total, part -> total * SECONDS_PER_MINUTE + part }
    return (if (parts.size == 1) typed * SECONDS_PER_MINUTE else typed) * MS_PER_SECOND
}

/** [ms] as [parseLength] would take it: whole minutes plainly, else with seconds. */
fun typedLength(ms: Long): String {
    val seconds = ms / MS_PER_SECOND
    if (seconds % SECONDS_PER_MINUTE == 0L) return (seconds / SECONDS_PER_MINUTE).toString()
    return "%d:%02d".format(seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
}

private const val FIELD_GAP = "\u001F"
private const val GENRE_GAP = "\u001E"
private const val FROM = 1
private const val TO = 2
private const val MIN = 3
private const val MAX = 4
private const val WITHOUT = 5
private const val BUT_YEARS = 6
private const val BUT_LENGTH = 7
private const val MOST_PARTS = 3
private const val MOST_MINUTES = 100_000
private const val SECONDS_PER_MINUTE = 60
private const val MS_PER_SECOND = 1000L
