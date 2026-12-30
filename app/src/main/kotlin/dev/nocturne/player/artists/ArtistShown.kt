@file:Suppress("MatchingDeclarationName") // what an artist's page lists

package dev.nocturne.player.artists

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import dev.nocturne.library.browse.Catalog
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumsHolding
import dev.nocturne.library.browse.artistTotals
import dev.nocturne.library.browse.onePerFamily
import dev.nocturne.library.browse.orderAlbums
import dev.nocturne.library.browse.preferredVersionsOnly
import dev.nocturne.library.browse.songsInAlbumOrder
import dev.nocturne.library.db.TrackEntity

/**
 * An artist's albums in the order asked for, their songs to match, and how many
 * of each. [albums] takes in their bands' as well; [own] and [cover] don't.
 */
class ArtistShown(
    val albums: List<TrackGroup>,
    val songs: List<TrackEntity>,
    val totals: String,
    /** How many of the albums hold songs of their own. */
    val own: Int,
    /** A song to take the artist's picture from: one of theirs where there is an album of theirs. */
    val cover: String?,
)

@Composable
fun rememberArtistShown(
    artist: TrackGroup,
    catalog: Catalog,
    byName: Boolean,
    descending: Boolean,
    bandAlbums: List<TrackGroup>,
): ArtistShown =
    remember(artist.tracks, catalog, byName, descending, bandAlbums) {
        // Where versions are grouped on artist pages, only the preferred one of each.
        val grouping = catalog.grouping?.takeIf { it.onArtistPages }
        val held = albumsHolding(artist.tracks, catalog.albums)
        val all = (held + bandAlbums).distinctBy { it.key }
        val albums = if (grouping == null) all else onePerFamily(all, catalog.versions)
        val ordered = orderAlbums(albums, byName, descending)
        val hiding = grouping?.hideSongs == true
        val tracks = if (hiding) preferredVersionsOnly(artist.tracks, catalog.versions) else artist.tracks
        val totals = artistTotals(artist.tracks, catalog.versions, catalog.grouping)
        val theirs = held.mapTo(HashSet()) { it.key }
        val own = ordered.filter { it.key in theirs }
        val pictured = own.lastOrNull()?.tracks ?: ordered.lastOrNull()?.tracks ?: artist.tracks
        ArtistShown(ordered, songsInAlbumOrder(tracks, ordered), totals, own.size, pictured.firstOrNull()?.path)
    }
