package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/** A run of years in a band, both ends counted; [to] is [STILL] while it goes on. */
data class Stint(
    val from: Int,
    val to: Int,
) {
    operator fun contains(year: Int): Boolean = year >= from && (to == STILL || year <= to)

    val words: String
        get() =
            when (to) {
                STILL -> "$from–present"
                from -> "$from"
                else -> "$from–$to"
            }

    companion object {
        const val STILL = 0
    }
}

/** One line of a BANDMEMBERS tag: a person, what they did, and when. */
data class MemberLine(
    val name: String,
    val instrument: String?,
    val stints: List<Stint>,
) {
    val years: String get() = stints.joinToString(", ") { it.words }
}

/** Someone in a band, with a line for each thing or time they were in it. */
data class Member(
    val name: String,
    val roles: List<MemberLine>,
) {
    private val stints: List<Stint> get() = roles.flatMap { it.stints }

    val isCurrent: Boolean get() = stints.any { it.to == Stint.STILL }

    /** The last year they were in it, later than any year while they still are. */
    val lastYear: Int get() = stints.maxOf { if (it.to == Stint.STILL) Int.MAX_VALUE else it.to }

    /** Whether they were in it in [year]; with no year to go by, everyone counts. */
    fun wasIn(year: Int?): Boolean = year == null || stints.any { year in it }

    /** "drums, 2014–present", one for each line of theirs. */
    val role: String
        get() = roles.joinToString("; ") { listOfNotNull(it.instrument, it.years).joinToString(", ") }
}

/** A group and the people its tag names, singers first. */
data class Band(
    val name: String,
    val members: List<Member>,
) {
    val key: String get() = name.lowercase()
}

/** Someone's time in one band. */
data class Membership(
    val band: Band,
    val member: Member,
)

/** Every band that says who is in it, and every person any of them names. */
class Bands(
    /** By the group's name, lower-cased. */
    val byBand: Map<String, Band>,
) {
    /** By the person's name, lower-cased. */
    val byPerson: Map<String, List<Membership>> =
        byBand.values
            .flatMap { band -> band.members.map { Membership(band, it) } }
            .groupBy { it.member.name.lowercase() }
}

private val RANGE = Regex("""(\d{4})(?:\s*([-–—])\s*(\d{4}|present)?)?""", RegexOption.IGNORE_CASE)

/** The lines of a BANDMEMBERS tag that say something; "Name|instrument|dates", the instrument optional. */
fun parseBandMembers(tag: String?): List<MemberLine> = tag.orEmpty().lineSequence().mapNotNull(::memberLine).toList()

private fun memberLine(line: String): MemberLine? {
    val parts = line.split('|').map(String::trim)
    val stints = if (parts.size < 2) emptyList() else parts.last().split(',').mapNotNull(::stint)
    if (stints.isEmpty() || parts.first().isEmpty()) return null
    val instrument = parts[1].takeIf { parts.size > 2 && it.isNotEmpty() }
    return MemberLine(parts.first(), instrument, stints)
}

private fun stint(text: String): Stint? =
    RANGE.matchEntire(text.trim())?.destructured?.let { (from, dash, to) ->
        val end = if (dash.isEmpty()) from.toInt() else to.toIntOrNull() ?: Stint.STILL
        Stint(from.toInt(), end)
    }

/**
 * Who is in what, from the tags [tracks] carry. A tag belongs to the file's album
 * artist, or its artist without one, and of a group's differing lists the one
 * in the most recently changed file is used whole: they are never merged.
 */
fun bandsIn(tracks: List<TrackEntity>): Bands {
    val newestFirst = compareByDescending<TrackEntity> { it.lastModifiedMs }.thenBy { it.path }
    val bands = LinkedHashMap<String, Band>()
    tracks
        .filter { !it.bandMembers.isNullOrBlank() }
        .sortedWith(newestFirst)
        .forEach { track ->
            val name = tagValues(track.albumArtist).firstOrNull() ?: tagValues(track.artist).firstOrNull()
            if (name != null && name.lowercase() !in bands) {
                val lines = parseBandMembers(track.bandMembers)
                if (lines.isNotEmpty()) bands[name.lowercase()] = Band(name, membersOf(lines))
            }
        }
    return Bands(bands)
}

private fun membersOf(lines: List<MemberLine>): List<Member> =
    lines
        .groupBy { it.name.lowercase() }
        .map { (_, theirs) -> Member(theirs.first().name, theirs) }
        .sortedBy { member -> member.roles.minOf { instrumentPlace(it.instrument) } }

// Listed as singers, guitarists, bassists, drummers and then the rest.
private const val SINGERS = 0
private const val GUITARS = 1
private const val BASSES = 2
private const val DRUMS = 3
private const val OTHERS = 4

// Looked through in this order, so a "bass drum" is a drum.
private val PLACES =
    listOf(
        listOf("vocal", "voice", "sing") to SINGERS,
        listOf("drum", "percussion") to DRUMS,
        listOf("bass") to BASSES,
        listOf("guitar") to GUITARS,
    )

private fun instrumentPlace(instrument: String?): Int {
    val said = instrument?.lowercase() ?: return OTHERS
    return PLACES.firstOrNull { (words, _) -> words.any { it in said } }?.second ?: OTHERS
}

/** What is wanted of the BANDMEMBERS tags. */
data class BandInfo(
    /** Everyone any tag names is listed among the artists. */
    val membersAsArtists: Boolean = false,
)

/** [artists] with an entry for each member who has none, once each. */
internal fun withMembers(
    artists: List<TrackGroup>,
    albumArtists: List<TrackGroup>,
    bands: Bands,
): List<TrackGroup> {
    val known = artists.mapTo(HashSet()) { it.key }
    val owned = albumArtists.associateBy { it.key }
    val added =
        bands.byPerson.filterKeys { it !in known }.map { (key, theirs) ->
            owned[key] ?: TrackGroup(
                key,
                theirs.first().member.name,
                "Member of ${theirs.joinToString(" and ") { it.band.name }}",
                emptyList(),
            )
        }
    return (artists + added).sortedWith(compareBy(byName) { it.name })
}
