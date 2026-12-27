package dev.nocturne.player.info

import dev.nocturne.library.browse.tagValues
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.DetailKind
import dev.nocturne.player.library.LibraryActions
import dev.nocturne.player.library.LibraryState

/** Where the info page can lead from a song. */
class InfoLinks(
    private val track: TrackEntity,
    private val actions: LibraryActions,
    state: LibraryState,
    /** Puts the page away so that the one gone to can be seen. */
    private val leave: () -> Unit,
) {
    private val folderKey = state.catalog.folders.firstOrNull { group -> group.tracks.any { it.id == track.id } }?.key

    private fun to(
        kind: DetailKind,
        key: String,
        text: String,
    ) = Link(text) {
        actions.navigator.open(kind, key)
        leave()
    }

    val folder: (() -> Unit)? = folderKey?.let { key -> to(DetailKind.Folder, key, "").open }

    val artists: List<Link> = tagValues(track.artist).map { to(DetailKind.Artist, it.lowercase(), it) }

    val albumArtists: List<Link> = tagValues(track.albumArtist).map { to(DetailKind.AlbumArtist, it.lowercase(), it) }

    val genres: List<Link> = tagValues(track.genre).map { to(DetailKind.Genre, it.lowercase(), it) }

    val album: List<Link> =
        listOfNotNull(
            track.album?.let { name ->
                Link(name) {
                    actions.openAlbum(track)
                    leave()
                }
            },
        )

    val year: List<Link> = listOfNotNull(track.year?.takeIf { it > 0 }?.let { to(DetailKind.Year, "$it", "$it") })
}
