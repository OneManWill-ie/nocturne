package dev.nocturne.player.artists

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.Member
import dev.nocturne.library.browse.MemberActivity
import dev.nocturne.library.browse.Membership
import dev.nocturne.library.browse.Outside
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumYear
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.DetailKind
import dev.nocturne.player.library.LibraryActions
import dev.nocturne.player.library.LibraryState
import dev.nocturne.player.library.MediaRow
import dev.nocturne.player.library.Menus
import dev.nocturne.player.library.RowCorner
import dev.nocturne.player.library.Thumbnail
import dev.nocturne.player.library.TrackLength
import dev.nocturne.player.library.TrackRow
import dev.nocturne.player.nowplaying.displayArtist
import dev.nocturne.player.pictures.artistSubject
import dev.nocturne.player.ui.SectionTitle
import dev.nocturne.player.ui.Selection

/** What the member sections draw from and act on. */
class BandRows(
    val state: LibraryState,
    val actions: LibraryActions,
    val menus: Menus,
) {
    fun artist(name: String): TrackGroup? {
        val key = name.lowercase()
        return state.catalog.artists.firstOrNull { it.key == key }
            ?: state.catalog.albumArtists.firstOrNull { it.key == key }
    }
}

/** A band someone was in, with its songs from their time there. */
class BandTime(
    val membership: Membership,
    val songs: List<TrackEntity>,
)

/** A person's name, which goes to their page where they have one. */
@Composable
fun MemberName(
    name: String,
    rows: BandRows,
    modifier: Modifier = Modifier,
) {
    val linked = rows.state.hasArtist(name)
    Text(
        name,
        style = MaterialTheme.typography.titleMedium,
        color = if (linked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        modifier = modifier.linkedIf(linked) { rows.actions.openArtist(name) },
    )
}

private fun sectionRows(one: MemberActivity): Int = 1 + one.items.size

/** How many rows [memberActivity] adds, for jumping to where it starts. */
fun activityRows(activity: List<MemberActivity>): Int = if (activity.isEmpty()) 0 else 1 + activity.sumOf(::sectionRows)

/** What each member has done outside the group, as rows of a page's list. */
fun LazyListScope.memberActivity(
    activity: List<MemberActivity>,
    rows: BandRows,
) {
    if (activity.isEmpty()) return
    item(key = "activity") { SectionTitle("Other activity from this group's members:") }
    for (one in activity) {
        val person = one.member.name
        item(key = "activity:$person") { MemberHeading(one.member, rows) }
        val songs = one.items.filterIsInstance<Outside.Song>().map { it.track }
        itemsIndexed(one.items, key = { index, _ -> "activity:$person:$index" }) { _, outside ->
            when (outside) {
                is Outside.InBand -> BandRow(outside.membership, rows)
                is Outside.Song -> OutsideSong(outside, songs, rows)
                is Outside.Album -> OutsideAlbum(outside, rows)
            }
        }
    }
}

/** A member's name, what they did here, and whether they have left. */
@Composable
private fun MemberHeading(
    member: Member,
    rows: BandRows,
) {
    Column(Modifier.padding(Side, Above, Side, Below)) {
        MemberName(member.name, rows)
        Text(
            if (member.isCurrent) member.role else "${member.role} · former",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BandRow(
    membership: Membership,
    rows: BandRows,
) {
    val band = rows.artist(membership.band.name)
    MediaRow(
        artPath = band?.tracks?.firstOrNull()?.path,
        subject = band?.let(::artistSubject),
        corner = Thumbnail / 2,
        title = "Member of ${membership.band.name}",
        subtitle = membership.member.role,
        titleColor = MaterialTheme.colorScheme.onSurface,
        onClick = { rows.actions.openArtist(membership.band.name) },
        onLongClick = { band?.let { rows.menus.group(DetailKind.Artist, it) } },
    )
}

@Composable
private fun OutsideSong(
    song: Outside.Song,
    songs: List<TrackEntity>,
    rows: BandRows,
) {
    val track = song.track
    val from = listOfNotNull(track.album, song.year?.let { "($it)" }).joinToString(" ").ifEmpty { null }
    val current = rows.state.currentId == track.id.toString()
    val index = songs.indexOfFirst { it.id == track.id }
    MediaRow(
        artPath = track.path,
        corner = RowCorner,
        title = track.title,
        subtitle = listOfNotNull(displayArtist(track.artist), from).joinToString(" · "),
        titleColor = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        onClick = { rows.actions.play(songs, index) },
        onLongClick = { rows.menus.track(track, rest = songs.drop(index)) },
        song = true,
        trailing = { TrackLength(track.durationMs) },
    )
}

@Composable
private fun OutsideAlbum(
    outside: Outside.Album,
    rows: BandRows,
) {
    val album = outside.album
    val by = if (outside.own) "Album" else album.detail
    MediaRow(
        artPath = album.tracks.firstOrNull()?.path,
        corner = RowCorner,
        title = album.name,
        subtitle = listOfNotNull(by, albumYear(album)?.toString()).joinToString(" · "),
        titleColor = MaterialTheme.colorScheme.onSurface,
        onClick = { rows.actions.navigator.open(DetailKind.Album, album.key) },
        onLongClick = { rows.menus.group(DetailKind.Album, album) },
    )
}

/**
 * A section to each band the person was in, apart from their own songs; with no
 * songs from their time there, just the membership.
 */
fun LazyListScope.withBands(
    times: List<BandTime>,
    all: List<TrackEntity>,
    selection: Selection,
    rows: BandRows,
) {
    for (time in times) {
        val band = time.membership.band
        item(key = "with:${band.key}") {
            if (time.songs.isEmpty()) BandRow(time.membership, rows) else SectionTitle("With ${band.name}")
        }
        itemsIndexed(time.songs, key = { _, t -> "with:${band.key}:${t.id}" }) { index, track ->
            TrackRow(
                track = track,
                isCurrent = rows.state.currentId == track.id.toString(),
                onClick = { rows.actions.play(time.songs, index) },
                onLongClick = {
                    rows.menus.track(track, rest = time.songs.drop(index)) {
                        selection.start(pagePicks(all), track.id.toString())
                    }
                },
            )
        }
    }
}

private val Side = 16.dp
private val Above = 12.dp
private val Below = 4.dp
