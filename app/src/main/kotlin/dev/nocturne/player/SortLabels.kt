package dev.nocturne.player

import dev.nocturne.library.browse.SortKey
import dev.nocturne.library.browse.SortOrder
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumYear
import dev.nocturne.library.browse.groupLength
import dev.nocturne.library.browse.tagValues
import dev.nocturne.library.db.TrackEntity

/** What the fast-scroll bubble shows, to suit the order. */
fun trackLabel(
    track: TrackEntity,
    key: SortKey,
): String =
    when (key) {
        SortKey.Artist -> sectionLetter(tagValues(track.artist).firstOrNull().orEmpty())
        SortKey.Album -> sectionLetter(track.album.orEmpty())
        SortKey.Year -> track.year?.toString() ?: "?"
        SortKey.Added -> yearOf(track.lastModifiedMs)
        SortKey.Rating -> if (track.rating > 0) "${track.rating}★" else "-"
        SortKey.Length -> track.durationMs?.let { "${it / MS_PER_MINUTE}m" } ?: "?"
        SortKey.Name, SortKey.Songs -> sectionLetter(track.title)
    }

/** A group's length, for the lists to show while it is what they are sorted by. */
fun sortedLength(
    group: TrackGroup,
    order: SortOrder,
): String? =
    groupLength(group)
        ?.takeIf { order.key == SortKey.Length || order.then == SortKey.Length }
        ?.let { "${it / MS_PER_MINUTE} min" }

fun groupLabel(
    group: TrackGroup,
    key: SortKey,
): String =
    when (key) {
        SortKey.Artist -> sectionLetter(group.detail)
        SortKey.Year -> albumYear(group)?.toString() ?: "?"
        SortKey.Added -> yearOf(group.tracks.maxOfOrNull { it.lastModifiedMs } ?: 0L)
        SortKey.Songs -> group.tracks.size.toString()
        SortKey.Length -> groupLength(group)?.let { "${it / MS_PER_MINUTE}m" } ?: "?"
        else -> sectionLetter(group.name)
    }

private fun yearOf(millis: Long): String =
    java.util.Calendar.getInstance().apply { timeInMillis = millis }.get(java.util.Calendar.YEAR).toString()

private const val MS_PER_MINUTE = 60_000L
