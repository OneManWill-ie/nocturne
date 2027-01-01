package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/** Something a member of a band has done outside it. */
sealed interface Outside {
    /** Membership of another band. */
    data class InBand(val membership: Membership) : Outside

    /** A song they are featured on, or one of their own that is on no album. */
    data class Song(val track: TrackEntity, val year: Int?) : Outside

    /** A release of their own, or a various-artists album they are on every song of. */
    data class Album(val album: TrackGroup, val own: Boolean) : Outside
}

data class MemberActivity(
    val member: Member,
    val items: List<Outside>,
)

private val VARIOUS_NAMES = setOf("various artists", "various", "va")

/** Everyone [track] names as artist or album artist, lower-cased. */
private fun namesOn(track: TrackEntity): List<String> {
    val both = tagValues(track.artist) + tagValues(track.albumArtist)
    return both.map(String::lowercase)
}

/** The catalogue as the questions about members need it. */
class BandLibrary(
    val bands: Bands,
    private val artists: List<TrackGroup>,
    private val albumArtists: List<TrackGroup>,
    albums: List<TrackGroup>,
) {
    private val albumsByKey = albums.associateBy { it.key }
    private val artistsByKey by lazy { artists.associateBy { it.key } }
    private val albumArtistsByKey by lazy { albumArtists.associateBy { it.key } }

    /** Every song naming [key] as artist or album artist. */
    private fun songsNaming(key: String): List<TrackEntity> =
        (artistsByKey[key]?.tracks.orEmpty() + albumArtistsByKey[key]?.tracks.orEmpty()).distinctBy { it.id }

    fun album(track: TrackEntity): TrackGroup? = albumKey(track)?.let(albumsByKey::get)

    /** The year of the song's album; its own when it is on none. */
    fun year(track: TrackEntity): Int? = album(track)?.let(::albumYear) ?: track.year.takeIf { albumKey(track) == null }

    /** Whose release [album] is: its album artists, or whoever it is listed under. */
    fun owners(album: TrackGroup): List<String> {
        val tagged = album.tracks.firstNotNullOfOrNull { tagValues(it.albumArtist).takeIf(List<String>::isNotEmpty) }
        return (tagged ?: listOf(album.detail)).map(String::lowercase)
    }

    /**
     * For each of [band]'s members who were in it in [year] (all of them without
     * one), what else they have done; those with nothing are left out.
     */
    fun activity(
        band: Band,
        year: Int? = null,
    ): List<MemberActivity> =
        band.members
            .filter { it.wasIn(year) }
            .map { MemberActivity(it, outside(it.name.lowercase(), band)) }
            .filter { it.items.isNotEmpty() }

    private fun outside(
        person: String,
        band: Band,
    ): List<Outside> {
        val others = bands.byPerson[person].orEmpty().filter { it.band.key != band.key }
        val (onAlbums, loose) =
            songsNaming(person).filterNot { band.key in namesOn(it) }.partition { album(it) != null }
        val grouped = onAlbums.groupBy { album(it)!! }.filterKeys { band.key !in owners(it) }
        val own = grouped.keys.filter { person in owners(it) }
        val whole = grouped.keys.filter { it !in own && isVariousThroughout(it, person) }
        val featured =
            (grouped.filterKeys { it !in own && it !in whole }.values.flatten() + loose)
                .filterNot { creditedThrough(others, it) }
                .map { Outside.Song(it, year(it)) }
                .sortedWith(compareBy(nullsLast<Int>()) { it.year })
        val byYear = compareBy<TrackGroup, Int?>(nullsLast()) { albumYear(it) }.thenBy { it.name.lowercase() }
        return others.map(Outside::InBand) +
            featured +
            whole.sortedWith(byYear).map { Outside.Album(it, own = false) } +
            own.sortedWith(byYear).map { Outside.Album(it, own = true) }
    }

    private fun isVariousThroughout(
        album: TrackGroup,
        person: String,
    ): Boolean =
        owners(album).any { it in VARIOUS_NAMES } &&
            album.tracks.all { track -> person in tagValues(track.artist).map(String::lowercase) }

    /** A song of one of their other bands, from their time in it, is already covered by naming the band. */
    private fun creditedThrough(
        others: List<Membership>,
        track: TrackEntity,
    ): Boolean {
        val named = namesOn(track)
        val year = year(track)
        return others.any { it.band.key in named && year != null && it.member.wasIn(year) }
    }

    /** The group's songs from albums dated within [membership]: undated ones are no one's. */
    fun songsWith(membership: Membership): List<TrackEntity> =
        songsNaming(membership.band.key)
            .mapNotNull { track -> year(track)?.takeIf { membership.member.wasIn(it) }?.let { track to it } }
            .sortedWith(
                compareBy<Pair<TrackEntity, Int>> { it.second }
                    .thenBy { it.first.album?.lowercase() }
                    .then { a, b -> albumOrder.compare(a.first, b.first) },
            ).map { it.first }

    /**
     * "(of Band)" for a featured [name] on [track]: the band or bands they were in
     * in its album's year, or else their latest. None when that is only the band
     * whose album it is.
     */
    fun ofBands(
        name: String,
        track: TrackEntity,
    ): String? {
        val theirs = bands.byPerson[name.lowercase()].orEmpty()
        val year = year(track)
        val then = theirs.filter { year != null && it.member.wasIn(year) }
        val chosen = then.ifEmpty { listOfNotNull(theirs.maxByOrNull { it.member.lastYear }) }
        val owners = album(track)?.let(::owners).orEmpty()
        val onlyTheirOwn = chosen.singleOrNull()?.band?.key in owners
        if (chosen.isEmpty() || onlyTheirOwn) return null
        return chosen.joinToString(" and ", OF_BAND, ")") { it.band.name }
    }
}

/** The group's own albums from [membership]'s time in it, for the person's list of albums. */
fun BandLibrary.albumsWith(membership: Membership): List<TrackGroup> =
    songsWith(membership)
        .mapNotNull(::album)
        .distinctBy { it.key }
        .filter { membership.band.key in owners(it) }

/** The members a stopped band ended with. */
fun lastLineUp(band: Band): List<Member> {
    val end = band.members.maxOfOrNull { it.lastYear } ?: return emptyList()
    return band.members.filter { it.lastYear == end }
}
