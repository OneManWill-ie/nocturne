package dev.nocturne.player.library

import dev.nocturne.library.browse.SortKey
import dev.nocturne.library.browse.SortOrder
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumYear
import dev.nocturne.library.browse.groupLength
import dev.nocturne.library.browse.tagValues
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.db.arrivedMs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What the fast-scroll bubble shows, to suit the order. */
fun trackLabel(
    track: TrackEntity,
    key: SortKey,
    letters: Int = 1,
): String =
    when (key) {
        SortKey.Artist -> sectionLetter(tagValues(track.artist).firstOrNull().orEmpty(), letters)
        SortKey.Album -> sectionLetter(track.album.orEmpty(), letters)
        SortKey.Year -> track.year?.toString() ?: "?"
        SortKey.Added -> monthOf(track.arrivedMs)
        SortKey.Rating -> if (track.rating > 0) "${track.rating}★" else "-"
        SortKey.Length -> track.durationMs?.let { "${it / MS_PER_MINUTE}m" } ?: "?"
        SortKey.Name, SortKey.Songs -> sectionLetter(track.title, letters)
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
    /** The name is a year or decade, which says more than a first character would. */
    numbered: Boolean = false,
    letters: Int = 1,
): String =
    when (key) {
        SortKey.Artist -> sectionLetter(group.detail, letters)
        SortKey.Year -> albumYear(group)?.toString() ?: "?"
        SortKey.Added -> addedLabel(group)
        SortKey.Songs -> group.tracks.size.toString()
        SortKey.Length -> groupLength(group)?.let { "${it / MS_PER_MINUTE}m" } ?: "?"
        else -> if (numbered) group.name else sectionLetter(group.name, letters)
    }

/**
 * Folders run by their whole path, so one inside another is marked by the outer
 * one's letter, which its detail ("Artist · 12 songs") starts with.
 */
fun folderLabel(
    group: TrackGroup,
    letters: Int = 1,
): String = plainLetter(if (" · " in group.detail) group.detail else group.name, letters)

/**
 * The first letter of a name as written, or '#' for anything else. Asked for two,
 * the second follows it, '#' again where that isn't a letter: "CA", "C#".
 */
fun plainLetter(
    name: String,
    letters: Int = 1,
): String {
    val from = name.trimStart()
    val first = from.firstOrNull()?.takeIf { it.isLetter() } ?: return "#"
    val second = from.getOrNull(1)?.takeIf { it.isLetter() }?.uppercase() ?: "#"
    return first.uppercase() + if (letters < 2) "" else second
}

/** When the newest of a group's songs arrived. */
fun addedLabel(group: TrackGroup): String = monthOf(group.tracks.maxOfOrNull { it.arrivedMs } ?: 0L)

fun addedLabel(track: TrackEntity): String = monthOf(track.arrivedMs)

/** "Mar 26": a year alone is no help in a library added within one. */
private fun monthOf(millis: Long): String = SimpleDateFormat("MMM yy", Locale.getDefault()).format(Date(millis))

private const val MS_PER_MINUTE = 60_000L
