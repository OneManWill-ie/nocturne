package dev.nocturne.player.artists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import dev.nocturne.library.browse.Band
import dev.nocturne.library.browse.Catalog
import dev.nocturne.library.browse.MemberActivity
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumYear
import dev.nocturne.library.browse.albumsWith
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.library.BandSettings
import dev.nocturne.player.ui.Pick
import dev.nocturne.player.ui.picks
import kotlinx.coroutines.launch

/** What the BANDMEMBERS tags add to one artist's page; all empty when they add nothing. */
class BandParts(
    /** The group itself, when its members are to be listed. */
    val listed: Band?,
    val times: List<BandTime>,
    /** The bands' own albums from those times, listed with the person's. */
    val albums: List<TrackGroup>,
    val activity: List<MemberActivity>,
)

@Composable
fun rememberBandParts(
    artist: TrackGroup,
    catalog: Catalog,
    settings: BandSettings,
): BandParts =
    remember(artist.key, catalog, settings) {
        val library = catalog.bands
        val band = library?.bands?.byBand?.get(artist.key)
        val times =
            library?.bands?.byPerson?.get(artist.key).orEmpty()
                // A tag naming the artist whose songs it is on would only list their own again.
                .filter { settings.showsAsArtists && it.band.key != artist.key }
                .map { BandTime(it, library!!.songsWith(it)) }
        val activity = if (settings.showsActivity && band != null) library!!.activity(band) else emptyList()
        val albums = times.flatMap { library!!.albumsWith(it.membership) }.distinctBy { it.key }
        BandParts(band.takeIf { settings.showsList }, times, albums, activity)
    }

/** A way down to the members' other work, which is last on the page; null when there is none. */
@Composable
internal fun jumpToActivity(
    list: LazyListState,
    activity: List<MemberActivity>,
): (() -> Unit)? {
    val scope = rememberCoroutineScope()
    if (activity.isEmpty()) return null
    // Counted from the end, so what comes above it doesn't matter.
    return { scope.launch { list.animateScrollToItem(list.layoutInfo.totalItemsCount - activityRows(activity)) } }
}

/** What the BANDMEMBERS tags add to an album's page. */
class AlbumBands(
    /** The other work of everyone who was in the album's group, or groups, that year. */
    val activity: List<MemberActivity>,
    val rows: BandRows,
    /** What to say after a featured [String] on a song. */
    val after: (String, TrackEntity) -> String?,
)

@Composable
fun rememberAlbumBands(
    album: TrackGroup,
    rows: BandRows,
    settings: BandSettings,
): AlbumBands {
    val catalog = rows.state.catalog
    val activity = remember(album.key, catalog, settings) { albumActivity(album, catalog, settings) }
    val labels = catalog.bands.takeIf { settings.showsLabels }
    return AlbumBands(activity, rows) { name, track -> labels?.ofBands(name, track) }
}

private fun albumActivity(
    album: TrackGroup,
    catalog: Catalog,
    settings: BandSettings,
): List<MemberActivity> =
    run {
        val library = catalog.bands
        if (library == null || !settings.showsActivity) {
            emptyList()
        } else {
            library.owners(album)
                .mapNotNull { library.bands.byBand[it] }
                .flatMap { library.activity(it, albumYear(album)) }
                .distinctBy { it.member.name.lowercase() }
        }
    }

/** One pick to a song, however many of the page's lists it is in. */
fun pagePicks(songs: List<TrackEntity>): List<Pick> = picks(songs.distinctBy { it.id })

internal fun Modifier.linkedIf(
    linked: Boolean,
    open: () -> Unit,
): Modifier = if (linked) clickable(onClick = open) else this
