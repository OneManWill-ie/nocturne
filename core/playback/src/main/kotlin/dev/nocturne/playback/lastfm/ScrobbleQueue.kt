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
        val fields = listOf(listen.artist, listen.title, listen.album.orEmpty())
        val clean = fields.joinToString("\t") { it.replace(breaks, " ") }
        return "$clean\t${listen.durationMs}\t${listen.startedAt}\n"
    }

    private fun parse(line: String): Listen? {
        val fields = line.split('\t')
        val duration = fields.getOrNull(FIELDS - 2)?.toLongOrNull()
        val started = fields.getOrNull(FIELDS - 1)?.toLongOrNull()
        return if (fields.size != FIELDS || duration == null || started == null) {
            null
        } else {
            Listen(fields[0], fields[1], fields[2].ifEmpty { null }, duration, started)
        }
    }

    private companion object {
        const val FIELDS = 5

        // Months of listening; past that the oldest go.
        const val KEPT = 5000
        val breaks = Regex("[\\t\\r\\n]")
    }
}
