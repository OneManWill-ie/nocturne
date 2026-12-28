package dev.nocturne.playback.log

import java.io.File

/**
 * Lines kept in two files, the older thrown away when the newer fills, so that
 * between one and two [limit]s of the latest are always there.
 */
internal class RollingFile(
    private val newer: File,
    private val older: File,
    private val limit: Long,
) {
    fun add(line: String) {
        if (newer.length() >= limit) {
            older.delete()
            newer.renameTo(older)
        }
        newer.appendText(line + "\n")
    }

    /** Everything held, oldest first. */
    fun text(): String = listOf(older, newer).filter(File::exists).joinToString("") { it.readText() }

    fun clear() {
        older.delete()
        newer.delete()
    }
}
