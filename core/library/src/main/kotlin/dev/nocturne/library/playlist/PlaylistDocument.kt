package dev.nocturne.library.playlist

import java.nio.file.Path

/**
 * A parsed playlist file, structured for byte-stable roundtrips
 * (spec-playlists §3/§4): the prologue holds the header lines (usually
 * `#EXTM3U`), each entry keeps its preceding comment lines verbatim
 * (`#EXTINF`, `#EXT-X-RATING`, unknown directives — never interpreted),
 * and the epilogue holds trailing comments. Line endings and the trailing
 * newline are preserved so an unmodified document writes back byte-identical.
 */
data class PlaylistDocument(
    val prologue: List<String>,
    val entries: List<PlaylistEntry>,
    val epilogue: List<String>,
    val lineSeparator: String,
    val terminated: Boolean,
    val hadByteOrderMark: Boolean,
)

data class PlaylistEntry(
    /** Verbatim comment lines preceding the path line; they travel with the entry on reorder/remove. */
    val comments: List<String>,
    /** The path line, verbatim (relative or absolute, exactly as stored). */
    val path: String,
)

/** A blank entry placeholder so the doc can gain new entries before writing. */
object M3u {
    const val HEADER = "#EXTM3U"
    const val UTF8_BOM = "\uFEFF"

    fun parse(text: String): PlaylistDocument {
        val hadBom = text.startsWith(UTF8_BOM)
        val body = if (hadBom) text.removePrefix(UTF8_BOM) else text
        val separator = if (body.contains(CRLF)) CRLF else LF
        val terminated = body.isNotEmpty() && body.endsWith(separator)
        val lines =
            if (terminated) {
                body.split(separator).dropLast(1)
            } else {
                body.split(separator)
            }

        val prologue = mutableListOf<String>()
        val entries = mutableListOf<PlaylistEntry>()
        var pending = mutableListOf<String>()
        var firstEntrySeen = false

        for (line in lines) {
            if (line.isBlank() || line.startsWith("#")) {
                pending.add(line)
            } else {
                if (!firstEntrySeen) {
                    // the header block (up to and including the last #EXTM3U) stays with the file
                    val headerEnd = pending.indexOfLast { it.trim().equals(HEADER, ignoreCase = true) } + 1
                    prologue.addAll(pending.subList(0, headerEnd))
                    pending = pending.subList(headerEnd, pending.size).toMutableList()
                    firstEntrySeen = true
                }
                entries.add(PlaylistEntry(comments = pending.toList(), path = line))
                pending = mutableListOf()
            }
        }
        if (!firstEntrySeen) {
            // a file with no entries at all: everything non-header is trailing
            val headerEnd = pending.indexOfLast { it.trim().equals(HEADER, ignoreCase = true) } + 1
            prologue.addAll(pending.subList(0, headerEnd))
            pending = pending.subList(headerEnd, pending.size).toMutableList()
        }

        return PlaylistDocument(
            prologue = prologue,
            entries = entries,
            epilogue = pending,
            lineSeparator = separator,
            terminated = terminated,
            hadByteOrderMark = hadBom,
        )
    }

    fun write(document: PlaylistDocument): String {
        val lines =
            buildList {
                addAll(document.prologue)
                for (entry in document.entries) {
                    addAll(entry.comments)
                    add(entry.path)
                }
                addAll(document.epilogue)
            }
        val body = lines.joinToString(document.lineSeparator)
        val withBom = if (document.hadByteOrderMark) UTF8_BOM + body else body
        return if (document.terminated && lines.isNotEmpty()) {
            withBom + document.lineSeparator
        } else {
            withBom
        }
    }

    /**
     * Path line for a new entry (spec-playlists §4): relative to the playlist
     * file when the track lives under the music root, forward slashes,
     * otherwise absolute.
     */
    fun entryPathFor(
        trackPath: Path,
        playlistDir: Path,
        musicRoot: Path,
    ): String {
        if (!trackPath.startsWith(musicRoot)) {
            return trackPath.toString().replace(BACKSLASH, FORWARD_SLASH)
        }
        return playlistDir.relativize(trackPath).toString().replace(BACKSLASH, FORWARD_SLASH)
    }

    /** Resolves an entry's path line against the playlist's directory. */
    fun resolveEntryPath(
        entryPath: String,
        playlistDir: Path,
    ): Path = playlistDir.resolve(entryPath).normalize()

    private const val CRLF = "\r\n"
    private const val LF = "\n"
    private const val BACKSLASH = '\\'
    private const val FORWARD_SLASH = '/'
}
