package dev.nocturne.library.lyrics

import dev.nocturne.library.browse.foldForSearch
import dev.nocturne.library.browse.searchWords
import java.io.File
import java.io.IOException
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.ConcurrentHashMap

/** A song whose lyrics hold what was searched for, and the line that shows it best. */
data class LyricHit(val path: String, val line: String)

/**
 * The words of every song's lyrics, for searching. Reading them means opening
 * each file, so they are kept in [store] and only changed songs are read again.
 */
class LyricIndex(
    private val store: File,
    private val kept: KeptLyrics? = null,
) {
    private class Entry(val stamp: String, val lines: List<String>) {
        val folded = lines.joinToString("\n", transform = ::foldForSearch)
    }

    private val entries = ConcurrentHashMap<String, Entry>()
    private var loaded = false

    /**
     * Brings the index up to date with [paths], which may take a while the first
     * time; searching works meanwhile on what has been read. [onProgress] hears
     * how many have been looked at, until [keepGoing] says to stop.
     */
    @Synchronized
    fun refresh(
        paths: List<String>,
        keepGoing: () -> Boolean = { true },
        onProgress: (Int) -> Unit = {},
    ) {
        load()
        var changed = entries.keys.retainAll(paths.toHashSet())
        var unsaved = 0
        for ((done, path) in paths.withIndex()) {
            if (!keepGoing()) break
            val track = Paths.get(path)
            val stamp = stampOf(track)
            if (entries[path]?.stamp != stamp) {
                entries[path] = Entry(stamp, linesOf(track))
                changed = true
                unsaved++
            }
            if (unsaved == SAVE_EVERY) {
                save()
                unsaved = 0
            }
            onProgress(done + 1)
        }
        if (changed) save()
    }

    /** Reads [path] again next time, for a change its date and size may not show. */
    @Synchronized
    fun forget(path: String) {
        load()
        if (entries.remove(path) != null) save()
    }

    /** Songs holding every word of [query], those holding it as typed first. */
    fun find(query: String): List<LyricHit> {
        val words = searchWords(query)
        if (words.isEmpty() || words.sumOf { it.length } < SHORTEST) return emptyList()
        val phrase = words.joinToString(" ")
        return entries.entries
            .filter { (_, entry) -> words.all { it in entry.folded } }
            .sortedWith(compareBy({ phrase !in it.value.folded }, { it.key }))
            .map { (path, entry) -> LyricHit(path, bestLine(entry.lines, phrase, words)) }
    }

    /** Songs with a line [pattern] matches, and the first such line. */
    fun matching(pattern: Regex): List<LyricHit> {
        val hits =
            entries.entries.mapNotNull { (path, entry) ->
                entry.lines.firstOrNull(pattern::containsMatchIn)?.let { LyricHit(path, it) }
            }
        return hits.sortedBy { it.path }
    }

    private fun bestLine(
        lines: List<String>,
        phrase: String,
        words: List<String>,
    ): String =
        lines.maxByOrNull { line ->
            val folded = foldForSearch(line)
            if (phrase in folded) words.size + 1 else words.count { it in folded }
        }.orEmpty()

    /** Changes whenever the song or a lyrics file beside it does. */
    private fun stampOf(track: Path): String {
        val files = listOf(track) + lyricFiles(track) + kept?.files(track).orEmpty()
        return files.joinToString(":") { path -> path.toFile().let { "${it.lastModified()}-${it.length()}" } }
    }

    private fun linesOf(track: Path): List<String> = allLyricLines(track, kept).map { it.replace(separators, " ") }

    private fun load() {
        if (loaded) return
        loaded = true
        try {
            if (!store.exists()) return
            store.forEachLine { row ->
                val fields = row.split('\t')
                if (fields.size == FIELDS) {
                    entries[fields[0]] = Entry(fields[1], fields[2].split(LINE_BREAK).filter { it.isNotEmpty() })
                }
            }
        } catch (_: IOException) {
            // Unreadable: every song is simply read again.
            entries.clear()
        }
    }

    private fun save() {
        try {
            val fresh = File(store.path + ".new")
            fresh.bufferedWriter().use { out ->
                for ((path, entry) in entries) {
                    out.write("$path\t${entry.stamp}\t${entry.lines.joinToString(LINE_BREAK.toString())}\n")
                }
            }
            if (!fresh.renameTo(store)) {
                store.delete()
                fresh.renameTo(store)
            }
        } catch (_: IOException) {
            // It is only a cache; the next refresh reads what is missing.
        }
    }

    private companion object {
        const val SHORTEST = 3
        const val SAVE_EVERY = 250
        const val FIELDS = 3
        const val LINE_BREAK = '\u001F'
        val separators = Regex("[\\t\\n\\r\\u001F]")
    }
}
