package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.db.arrivedMs
import dev.nocturne.library.playlist.PlaylistLine
import java.io.File

/** An album, artist, genre or folder: a named, ordered list of tracks. */
data class TrackGroup(
    /** Stable identity within its page. */
    val key: String,
    val name: String,
    val detail: String,
    val tracks: List<TrackEntity>,
    /** Playlists only: every line of the file in order, including ones not found. */
    val lines: List<PlaylistLine>? = null,
)

/** The library cut every way the pages show it (spec-ui §1). */
data class Catalog(
    val tracks: List<TrackEntity>,
    val favorites: List<TrackEntity>,
    val albums: List<TrackGroup>,
    val recentAlbums: List<TrackGroup>,
    val artists: List<TrackGroup>,
    val genres: List<TrackGroup>,
    val folders: List<TrackGroup>,
    /** Lists Nocturne makes itself, such as "Top rated", when anything falls in them. */
    val smart: List<TrackGroup> = emptyList(),
    val albumArtists: List<TrackGroup> = emptyList(),
    val years: List<TrackGroup> = emptyList(),
    val decades: List<TrackGroup> = emptyList(),
    /** [folders] as they nest: every one with songs somewhere beneath it, holding all of them. */
    val folderTree: List<TrackGroup> = emptyList(),
    /** How album versions are grouped, if they are. */
    val grouping: VersionGrouping? = null,
    /** Each album with other versions, by key, to all of them. */
    val versions: Map<String, List<AlbumVersion>> = emptyMap(),
    /** Who is in which band, when the user wants to know and any tag says. */
    val bands: BandLibrary? = null,
) {
    companion object {
        val Empty = Catalog(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    }
}

internal val byName =
    Comparator<String> { a, b -> String.CASE_INSENSITIVE_ORDER.compare(NameOrder.filed(a), NameOrder.filed(b)) }
internal val albumOrder =
    compareBy<TrackEntity>({ it.discNumber ?: 1 }, { it.trackNumber ?: Int.MAX_VALUE })
        .thenBy(byName) { it.title }

/**
 * Builds every page from [tracks], which must already be in title order.
 * [musicRoot] is stripped from folder names. Favorites follow [favoriteOrder]
 * when given, a playlist's order, and title order otherwise. With [grouping],
 * versions of an album are noted, and counted once for artists where grouped.
 * With [bandInfo], band members are worked out from the tags.
 */
fun buildCatalog(
    tracks: List<TrackEntity>,
    musicRoot: String,
    favoriteOrder: List<TrackEntity>? = null,
    grouping: VersionGrouping? = null,
    bandInfo: BandInfo? = null,
): Catalog {
    // Title order comes from the database, which knows nothing of passing over words.
    val songs = if (NameOrder.skipped.isNotEmpty()) tracks.sortedWith(compareBy(byName) { it.title }) else tracks
    val albums = albumsOf(songs)
    val albumLabels = albums.associate { it.key to it.detail }
    val folders = foldersOf(songs, musicRoot)
    val versions = grouping?.let { versionFamilies(albums, VersionReader(it.rules)) }.orEmpty()
    val totals: (List<TrackEntity>) -> String = { artistTotals(it, versions, grouping) }
    val tagged = tagGroups(songs, totals) { tagValues(it.artist) }
    val albumArtists = tagGroups(songs, totals) { albumArtistsOf(it, albumLabels) }
    val bands = bandInfo?.let { bandsIn(songs) }?.takeIf { it.byBand.isNotEmpty() }
    val artists =
        if (bands != null && bandInfo.membersAsArtists) withMembers(tagged, albumArtists, bands) else tagged
    return Catalog(
        tracks = songs,
        favorites = favorites(songs, favoriteOrder),
        albums = albums,
        recentAlbums = albums.sortedByDescending { album -> album.tracks.maxOf { it.arrivedMs } },
        artists = artists,
        genres = tagGroups(songs) { tagValues(it.genre) },
        albumArtists = albumArtists,
        folders = folders,
        folderTree = folderTree(folders, musicRoot),
        years = yearGroups(songs),
        decades = decadeGroups(songs),
        smart =
            listOfNotNull(
                ratedGroup("Top rated", songs.filter { it.rating >= 2 }.sortedByDescending { it.rating }),
                ratedGroup("Low rated", songs.filter { it.rating == 1 }),
            ),
        grouping = grouping,
        versions = versions,
        bands = bands?.let { BandLibrary(it, artists, albumArtists, albums) },
    )
}

private fun ratedGroup(
    name: String,
    tracks: List<TrackEntity>,
): TrackGroup? = if (tracks.isEmpty()) null else TrackGroup("rated:$name", name, count(tracks.size, "song"), tracks)

/** Multi-value tags are stored joined with ';'. */
fun tagValues(joined: String?): List<String> = joined.orEmpty().split(';').map(String::trim).filter(String::isNotEmpty)

/** Which album a track belongs to, or null if it names none. */
fun albumKey(track: TrackEntity): String? {
    val album = track.album?.trim()?.takeIf(String::isNotEmpty) ?: return null
    val owner = track.albumArtist?.takeIf(String::isNotBlank) ?: track.folder
    return "${album.lowercase()}\u0000${owner.lowercase()}"
}

/*
 * Tracks share an album when the name matches and so does the album artist; a
 * compilation without one is held together by its folder instead.
 */
private fun albumsOf(tracks: List<TrackEntity>): List<TrackGroup> =
    tracks
        .filter { albumKey(it) != null }
        .groupBy { albumKey(it)!! }
        .map { (key, members) ->
            val ordered = members.sortedWith(albumOrder)
            TrackGroup(key, ordered.first().album!!.trim(), albumArtistLabel(ordered), ordered)
        }.sortedWith(compareBy(byName) { it.name })

private fun albumArtistLabel(tracks: List<TrackEntity>): String {
    tracks.firstNotNullOfOrNull { it.albumArtist?.takeIf(String::isNotBlank) }?.let {
        return tagValues(it).joinToString(", ")
    }
    val leads = tracks.map { tagValues(it.artist).firstOrNull().orEmpty() }.distinct()
    return leads.singleOrNull()?.takeIf(String::isNotEmpty) ?: "Various artists"
}

/** The album artist tag; without one, whoever the song's album is listed under. */
private fun albumArtistsOf(
    track: TrackEntity,
    albumLabels: Map<String, String>,
): List<String> {
    val tagged = tagValues(track.albumArtist)
    if (tagged.isNotEmpty()) return tagged
    val label = albumKey(track)?.let(albumLabels::get)
    return if (label != null) listOf(label) else tagValues(track.artist).take(1)
}

/** One group per value of a multi-value tag, matched case-insensitively. */
private fun tagGroups(
    tracks: List<TrackEntity>,
    /** The line under each name. */
    totals: (List<TrackEntity>) -> String = { artistTotals(it) },
    valuesOf: (TrackEntity) -> List<String>,
): List<TrackGroup> {
    val names = HashMap<String, String>()
    val members = HashMap<String, MutableList<TrackEntity>>()
    for (track in tracks) {
        for (value in valuesOf(track).distinctBy(String::lowercase)) {
            val key = value.lowercase()
            names.putIfAbsent(key, value)
            members.getOrPut(key) { mutableListOf() }.add(track)
        }
    }
    return members
        .map { (key, list) ->
            val byAlbum = compareBy<TrackEntity, String>(byName) { it.album.orEmpty() }.then(albumOrder)
            val ordered = list.sortedWith(byAlbum)
            TrackGroup(key, names.getValue(key), totals(list), ordered)
        }.sortedWith(compareBy(byName) { it.name })
}

private fun foldersOf(
    tracks: List<TrackEntity>,
    musicRoot: String,
): List<TrackGroup> =
    tracks
        .groupBy { it.folder }
        .map { (folder, members) ->
            val relative = folder.removePrefix(musicRoot).trim(File.separatorChar, '/')
            val name = relative.substringAfterLast(File.separatorChar).substringAfterLast('/')
            val parent = relative.dropLast(name.length).trim(File.separatorChar, '/')
            val detail = listOf(parent, count(members.size, "song")).filter(String::isNotEmpty).joinToString(" · ")
            TrackGroup(folder, name.ifEmpty { "Music" }, detail, members.sortedWith(albumOrder))
        }.sortedWith(compareBy(byName) { it.key })

fun count(
    n: Int,
    noun: String,
): String = if (n == 1) "1 $noun" else "$n ${noun}s"
