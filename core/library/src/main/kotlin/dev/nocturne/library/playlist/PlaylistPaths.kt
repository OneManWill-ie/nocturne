package dev.nocturne.library.playlist

import java.nio.file.Files
import java.nio.file.Path

/** The ways a playlist's path lines can all be written. */
enum class PathStyle { Relative, Absolute }

/**
 * The outcome of a conversion: [renamed] maps each line that reads differently
 * to its new text, and [changed] and [unplaced] count lines.
 */
data class Repathed(val renamed: Map<String, String>, val changed: Int, val unplaced: Int)

/**
 * Rewrites path lines in one style, each still naming the very file it did
 * (spec-playlists §4). A line with no file where it points is left as written:
 * swapping in a look-alike would not be a conversion.
 *
 * [storage] is the phone's own storage, which other players write as
 * `primary/`, `/sdcard/` and the like.
 */
class PlaylistPaths(
    private val playlistDir: Path,
    private val musicRoot: Path,
    private val storage: Path,
) {
    fun repathed(
        lines: List<String>,
        style: PathStyle,
    ): Repathed {
        val renamed = HashMap<String, String>()
        var changed = 0
        var unplaced = 0
        for (line in lines) {
            val written = written(line, style)
            if (written == null) {
                unplaced++
            } else if (written != line) {
                renamed[line] = written
                changed++
            }
        }
        return Repathed(renamed, changed, unplaced)
    }

    /** [line] in [style], or null if it can't be: no such file, or nothing relative reaches it. */
    private fun written(
        line: String,
        style: PathStyle,
    ): String? {
        val file = locate(line) ?: return null
        return when {
            style == PathStyle.Absolute -> file.toString().replace('\\', '/')
            // Outside the music folder a relative path would not survive a sync.
            !file.startsWith(musicRoot) -> null
            else -> M3u.entryPathFor(file, playlistDir, musicRoot)
        }
    }

    private fun locate(line: String): Path? {
        if ("://" in line) return null
        return candidates(line.trim().replace('\\', '/')).firstOrNull { Files.isRegularFile(it) }
    }

    /**
     * The files [line] could mean, likeliest first. A full path naming the
     * phone another way goes by the phone's real folder: `/sdcard/…` opens as
     * it stands, but isn't seen to be inside the music folder.
     */
    internal fun candidates(line: String): List<Path> {
        val asWritten = playlistDir.resolve(line)
        val mapped = onThisPhone(line)
        val order = if (line.startsWith("/")) listOf(mapped, asWritten) else listOf(asWritten, mapped)
        return order.filterNotNull().map { it.normalize() }
    }

    private fun onThisPhone(line: String): Path? {
        val rooted = line.removePrefix("/")
        val primary = OWN_STORAGE.firstOrNull { rooted.startsWith(it, ignoreCase = true) }
        val card = CARD.matchEntire(rooted)?.destructured
        return when {
            primary != null -> storage.resolve(rooted.substring(primary.length))
            card != null -> card.let { (volume, path) -> storage.resolve("/storage/$volume/$path") }
            else -> null
        }
    }

    private companion object {
        val OWN_STORAGE = listOf("primary/", "sdcard/", "storage/emulated/0/", "storage/self/primary/", "mnt/sdcard/")

        /** A memory card by its volume name, with or without `/storage/` before it. */
        val CARD = Regex("^(?:storage/)?([0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})/(.+)$")
    }
}
