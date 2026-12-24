@file:Suppress(
    "ReturnCount",
) // byte-level format code: early returns and offsets are the idiom

package dev.nocturne.library.tags

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Edits a file's tags by building the new file beside the old one; it only
 * takes the old one's place once the audio and the other tags check out.
 */
internal object SafeRewrite {
    private const val TEMP_SUFFIX = ".nocturne-tmp"
    private const val MAGIC_SIZE = 4

    /**
     * False, with the file untouched, if it couldn't be done safely.
     * [asExpected] says whether the rewritten file's tags are what [edit] should have made them.
     */
    fun apply(
        file: Path,
        edit: TagEdit,
        asExpected: (old: TagSource, new: TagSource) -> Boolean,
    ): Boolean {
        val temp = file.resolveSibling(file.fileName.toString() + TEMP_SUFFIX)
        return try {
            replace(file, temp, edit, asExpected)
        } catch (ignored: IOException) {
            false
        } catch (ignored: IllegalArgumentException) {
            // A length field pointing outside the file.
            false
        } finally {
            runCatching { Files.deleteIfExists(temp) }
        }
    }

    private fun replace(
        file: Path,
        temp: Path,
        edit: TagEdit,
        asExpected: (TagSource, TagSource) -> Boolean,
    ): Boolean {
        val rewriter = rewriterFor(file) ?: return false
        val written =
            FileTagSource(file).use { source ->
                Files.newOutputStream(temp).buffered().use { rewriter.rewrite(source, it, edit) }
            }
        if (!written || !matches(file, temp, rewriter, asExpected)) return false

        val modified = Files.getLastModifiedTime(file)
        Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        // Keeps "Recently added" meaning added, not edited. Some volumes refuse.
        runCatching { Files.setLastModifiedTime(file, modified) }
        return true
    }

    private fun matches(
        original: Path,
        rewritten: Path,
        rewriter: TagRewriter,
        asExpected: (TagSource, TagSource) -> Boolean,
    ): Boolean =
        FileTagSource(original).use { old ->
            FileTagSource(rewritten).use { new ->
                val audio = rewriter.audioDigest(old)
                asExpected(old, new) && audio != null && audio.contentEquals(rewriter.audioDigest(new))
            }
        }

    private fun rewriterFor(file: Path): TagRewriter? {
        val magic =
            FileTagSource(file).use { source ->
                if (source.length < MAGIC_SIZE) return null
                String(source.read(0, MAGIC_SIZE), Charsets.ISO_8859_1)
            }
        return when {
            magic == "OggS" -> OggRewriter
            magic == "fLaC" -> FlacRewriter
            magic.startsWith("ID3") || file.toString().endsWith(".mp3", ignoreCase = true) -> Id3Rewriter
            else -> null
        }
    }
}
