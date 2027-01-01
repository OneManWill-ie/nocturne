package dev.nocturne.library.tags

import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

/**
 * The date each song was left with by Nocturne's own saving (a rating, lyrics,
 * a translated title), so that the next scan doesn't take it for a change that
 * came from outside.
 */
object OwnWrites {
    private val dates = ConcurrentHashMap<String, Long>()

    /** Told of each save, to hold on to it past this run. */
    @Volatile var keep: (path: String, modifiedMs: Long) -> Unit = { _, _ -> }

    fun restore(held: Map<String, Long>) = dates.putAll(held)

    /** [file] has just been saved into. */
    fun note(file: Path) {
        val modified = runCatching { Files.getLastModifiedTime(file).toMillis() }.getOrNull() ?: return
        dates[file.toString()] = modified
        keep(file.toString(), modified)
    }

    /** Whether the date on a file is the one Nocturne's own saving left. */
    fun made(
        path: String,
        modifiedMs: Long,
    ): Boolean = dates[path] == modifiedMs
}
