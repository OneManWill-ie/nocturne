package dev.nocturne.player.lyrics

import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.library.tags.LyricsExtractor
import dev.nocturne.library.tags.LyricsTagWriter
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/** Where a song's looked-up lyrics were put, as one line of text to remember. */
internal sealed interface Written {
    val note: String

    /** A file made for them, among the music or inside Nocturne. */
    data class InFile(val path: String) : Written {
        override val note get() = path
    }

    /** The song's [name] tag, holding words of this [hash]. */
    data class InTag(val name: String, val hash: Int) : Written {
        override val note get() = "$IN_TAG$name\n$hash"
    }

    /** Whether there is still something that can be taken away. */
    val isThere: Boolean get() = this !is InFile || File(path).isFile

    /** Takes them out of [track] again; false if they are no longer as written. */
    fun takeAway(track: Path): Boolean =
        try {
            when (this) {
                is InFile -> {
                    Files.deleteIfExists(Paths.get(path))
                    true
                }
                is InTag -> {
                    val held = FileTagSource(track).use { LyricsExtractor.extract(it, setOf(name)) }
                    val ours = held.firstOrNull { it.trim().hashCode() == hash }
                    ours != null && LyricsTagWriter.remove(track, name, ours)
                }
            }
        } catch (ignored: IOException) {
            false
        }

    companion object {
        private const val IN_TAG = "tag:"

        fun inTag(
            name: String,
            words: String,
        ) = InTag(name, words.trim().hashCode())

        fun read(note: String): Written {
            if (!note.startsWith(IN_TAG)) return InFile(note)
            val name = note.removePrefix(IN_TAG).substringBeforeLast('\n')
            return InTag(name, note.substringAfterLast('\n').toIntOrNull() ?: 0)
        }
    }
}
