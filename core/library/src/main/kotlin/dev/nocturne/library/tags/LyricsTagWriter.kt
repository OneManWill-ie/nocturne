package dev.nocturne.library.tags

import java.io.IOException
import java.nio.file.Path

/** Puts lyrics into a song's own tags, and takes them out again, by way of [SafeRewrite]. */
object LyricsTagWriter {
    /**
     * True if [text] was written under [name]. False, with the file untouched,
     * if the file has lyrics already or something else under that name, or
     * couldn't be written safely (as for any format but FLAC, Ogg and MP3).
     */
    fun write(
        file: Path,
        name: String,
        text: String,
    ): Boolean {
        val words = text.trim()
        val free = words.isNotEmpty() && lyrics(file, name)?.isEmpty() == true && !holds(file, name)
        return free &&
            SafeRewrite.apply(file, TagEdit.Lyrics(name, words)) { old, new ->
                unchangedBut(name, old, new) && LyricsExtractor.extract(new, setOf(name)) == listOf(words)
            }
    }

    /** True if the tag [name] held exactly [text] and was removed. */
    fun remove(
        file: Path,
        name: String,
        text: String,
    ): Boolean {
        val words = text.trim()
        return lyrics(file, name)?.contains(words) == true &&
            SafeRewrite.apply(file, TagEdit.Lyrics(name, null)) { old, new ->
                unchangedBut(name, old, new) && words !in LyricsExtractor.extract(new, setOf(name))
            }
    }

    private fun unchangedBut(
        name: String,
        old: TagSource,
        new: TagSource,
    ): Boolean {
        val field = tagName(name)
        return TagParser.parse(new) == TagParser.parse(old) &&
            AllTags.extract(new) - field == AllTags.extract(old) - field
    }

    /** Null if the file can't be read. */
    private fun lyrics(
        file: Path,
        name: String,
    ): List<String>? = read(file) { LyricsExtractor.extract(it, setOf(name)) }

    /** Whether [name] is a tag the file already uses for something, such as its title. */
    private fun holds(
        file: Path,
        name: String,
    ): Boolean = read(file, AllTags::extract)?.containsKey(tagName(name)) != false

    private fun <T> read(
        file: Path,
        what: (TagSource) -> T,
    ): T? =
        try {
            FileTagSource(file).use(what)
        } catch (ignored: IOException) {
            null
        } catch (ignored: IllegalArgumentException) {
            null
        }
}
