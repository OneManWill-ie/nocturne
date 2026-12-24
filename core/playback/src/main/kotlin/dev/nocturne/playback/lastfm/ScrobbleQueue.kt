package dev.nocturne.playback.lastfm

import java.io.File
import java.io.IOException

/** Listens waiting to be sent, kept in [store] so they outlast being offline. */
class ScrobbleQueue(private val store: File) {
    @Synchronized
    fun all(): List<Listen> =
        try {
            if (store.exists()) store.readLines().mapNotNull(::parse) else emptyList()
        } catch (_: IOException) {
            emptyList()
        }

    @Synchronized
    fun add(listen: Listen) = write((all() + listen).takeLast(KEPT))

    /** Drops the oldest [count], once Last.fm has them. */
    @Synchronized
    fun drop(count: Int) = write(all().drop(count))

    private fun write(listens: List<Listen>) {
        try {
            store.writeText(listens.joinToString("") { line(it) })
        } catch (_: IOException) {
            // Nothing to be done; the listen is lost rather than the music stopped.
        }
    }

    private fun line(listen: Listen): String {
        val fields =
            listOf(
                listen.artist,
                listen.title,
                listen.album.orEmpty(),
                listen.durationMs.toString(),
                listen.startedAt.toString(),
                listen.albumArtist.orEmpty(),
                listen.mbid.orEmpty(),
            )
        return fields.joinToString("\t") { it.replace(breaks, " ") } + "\n"
    }

    private fun parse(line: String): Listen? {
        val fields = line.split('\t')
        if (fields.size != FIELDS && fields.size != FIELDS_BEFORE) return null
        val duration = fields[DURATION].toLongOrNull()
        val started = fields[STARTED].toLongOrNull()
        return if (duration == null || started == null) {
            null
        } else {
            Listen(
                artist = fields[0],
                title = fields[1],
                album = fields[2].ifEmpty { null },
                durationMs = duration,
                startedAt = started,
                albumArtist = fields.getOrNull(ALBUM_ARTIST)?.ifEmpty { null },
                mbid = fields.getOrNull(MBID)?.ifEmpty { null },
            )
        }
    }

    private companion object {
        const val FIELDS = 7

        /** As written before the album artist and MusicBrainz id were kept. */
        const val FIELDS_BEFORE = 5
        const val DURATION = 3
        const val STARTED = 4
        const val ALBUM_ARTIST = 5
        const val MBID = 6

        // Months of listening; past that the oldest go.
        const val KEPT = 5000
        val breaks = Regex("[\\t\\r\\n]")
    }
}
