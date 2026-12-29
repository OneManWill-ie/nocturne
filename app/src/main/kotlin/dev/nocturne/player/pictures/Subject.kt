package dev.nocturne.player.pictures

import dev.nocturne.library.browse.TrackGroup
import java.io.File

/** A logo is wide and stands for a name; an icon is the small square or round picture. */
enum class PictureKind(val word: String) { Icon("icon"), Logo("logo") }

/**
 * Whose picture it is: an artist's, told apart by where their songs lie (one of
 * [paths] to a folder is enough), or a [playlist] file's.
 */
data class Subject(
    val name: String,
    val paths: List<String>,
    val playlist: File? = null,
)

/** A picture to be chosen; [covers] is a song from each album, to take a cover from. */
class PictureRequest(
    val subject: Subject,
    val kind: PictureKind,
    val covers: List<String> = emptyList(),
    /** The names of their albums, which say which band they are. */
    val albums: List<String> = emptyList(),
)

fun artistSubject(artist: TrackGroup): Subject {
    val folders = artist.tracks.map { it.path }.distinctBy { File(it).parent }
    return Subject(artist.name, folders)
}

/** A choice of [kind] of picture for [artist], with what their songs say about them. */
fun artistRequest(
    artist: TrackGroup,
    kind: PictureKind,
): PictureRequest {
    // One song from each album.
    val songs = artist.tracks.distinctBy { it.album }
    return PictureRequest(artistSubject(artist), kind, songs.map { it.path }, songs.mapNotNull { it.album })
}

fun playlistSubject(playlist: TrackGroup): Subject {
    val file = File(playlist.key)
    return Subject(playlist.name, emptyList(), file)
}

/** Whom a row for [group] stands for: an artist if [artist], else a playlist file, else no one. */
fun subjectOf(
    group: TrackGroup,
    artist: Boolean,
): Subject? =
    when {
        artist -> artistSubject(group)
        group.lines != null -> playlistSubject(group)
        else -> null
    }
