@file:Suppress(
    "ReturnCount",
) // byte-level format code: early returns and offsets are the idiom

package dev.nocturne.library.tags

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Saves a rating into the file itself (spec-ratings §3). The new file is
 * built beside the old one and only takes its place once the audio and every
 * other tag have been checked to match.
 */
object RatingWriter {
    private const val TEMP_SUFFIX = ".nocturne-tmp"

    /** False, with the file untouched, if it couldn't be written safely. */
    fun write(
        file: Path,
        stars: Int,
    ): Boolean {
        require(stars in 0..Ratings.MAX_STARS)
        val temp = file.resolveSibling(file.fileName.toString() + TEMP_SUFFIX)
        return try {
            replace(file, temp, stars)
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
        stars: Int,
    ): Boolean {
        val before = FileTagSource(file).use(TagParser::parse)
        if (before.ratingStars == stars) return true
        val rewriter = rewriterFor(file) ?: return false

        val written =
            FileTagSource(file).use { source ->
                Files.newOutputStream(temp).buffered().use { rewriter.rewrite(source, it, stars) }
            }
        if (!written || !matches(file, temp, rewriter, before.copy(ratingStars = stars))) return false

        val modified = Files.getLastModifiedTime(file)
        Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        // Keeps "Recently added" meaning added, not rated. Some volumes refuse.
        runCatching { Files.setLastModifiedTime(file, modified) }
        return true
    }

    private fun matches(
        original: Path,
        rewritten: Path,
        rewriter: TagRewriter,
        expected: ParsedTags,
    ): Boolean =
        FileTagSource(original).use { old ->
            FileTagSource(rewritten).use { new ->
                val audio = rewriter.audioDigest(old)
                TagParser.parse(new) == expected && audio != null && audio.contentEquals(rewriter.audioDigest(new))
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

    private const val MAGIC_SIZE = 4
}
