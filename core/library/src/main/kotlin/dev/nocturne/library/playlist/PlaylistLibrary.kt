package dev.nocturne.library.playlist

import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.count
import dev.nocturne.library.db.TrackEntity
import java.io.File
import java.io.IOException
import java.nio.file.Path

/** Every playlist [sources] leads to, read now and matched against [tracks]. */
fun loadPlaylists(
    root: Path,
    tracks: List<TrackEntity>,
    sources: PlaylistSources = PlaylistSources(),
): List<TrackGroup> {
    val resolver = PlaylistResolver(tracks)
    return PlaylistFiles.find(root, sources).mapNotNull { file ->
        val document =
            try {
                PlaylistFiles.read(file)
            } catch (ignored: IOException) {
                return@mapNotNull null
            }
        val folder = file.parent.toString()
        val lines = document.entries.map { PlaylistLine(it.path, resolver.resolve(it.path, folder)) }
        playlistGroup(file.toString(), lines)
    }
}

/** The playlist in [file] as the library shows it. */
fun playlistGroup(
    file: String,
    lines: List<PlaylistLine>,
): TrackGroup {
    val found = lines.mapNotNull { it.track }
    val missing = lines.size - found.size
    val detail = count(found.size, "song") + if (missing > 0) " · $missing missing" else ""
    return TrackGroup(file, File(file).nameWithoutExtension, detail, found, lines)
}
