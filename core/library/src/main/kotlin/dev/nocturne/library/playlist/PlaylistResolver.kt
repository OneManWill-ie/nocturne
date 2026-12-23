package dev.nocturne.library.playlist

import dev.nocturne.library.db.TrackEntity

/** One path line of a playlist and the library track it means, if any. */
data class PlaylistLine(val path: String, val track: TrackEntity?)

/**
 * Finds the library track a playlist line means (spec-playlists §3). Paths are
 * tried as written first; the looser matches let a list written against one
 * copy of the library (lossless, or another extension) play from another.
 */
class PlaylistResolver(tracks: List<TrackEntity>) {
    private val ordered = tracks.sortedBy { it.path }
    private val exact = ordered.associateBy { normalise(it.path) }
    private val anyCase = firstBy { normalise(it).lowercase() }
    private val anyExtension = firstBy { stem(normalise(it)) }
    private val anyRoot = firstBy { tail(normalise(it)) }

    /** [playlistDir] is the folder holding the playlist file. */
    fun resolve(
        entry: String,
        playlistDir: String,
    ): TrackEntity? {
        val line = entry.trim().replace('\\', '/')
        val absolute = line.startsWith("/") || DRIVE.containsMatchIn(line)
        val path = normalise(if (absolute) line else "${playlistDir.replace('\\', '/')}/$line")
        return exact[path]
            ?: anyCase[path.lowercase()]
            ?: anyExtension[stem(path)]
            ?: anyRoot[tail(path)]
    }

    private fun firstBy(key: (String) -> String): Map<String, TrackEntity> {
        val index = HashMap<String, TrackEntity>(ordered.size)
        for (track in ordered) index.putIfAbsent(key(track.path), track)
        return index
    }

    private fun normalise(path: String): String {
        val parts = ArrayList<String>()
        for (part in path.replace('\\', '/').split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> parts.removeLastOrNull()
                else -> parts.add(part)
            }
        }
        return parts.joinToString("/", prefix = "/")
    }

    private fun stem(path: String): String {
        val dot = path.lastIndexOf('.')
        return (if (dot > path.lastIndexOf('/')) path.substring(0, dot) else path).lowercase()
    }

    /** artist/album/name, whichever library root it sits under. */
    private fun tail(path: String): String = stem(path).split('/').takeLast(TAIL_SEGMENTS).joinToString("/")

    private companion object {
        const val TAIL_SEGMENTS = 3
        val DRIVE = Regex("^[A-Za-z]:/")
    }
}
