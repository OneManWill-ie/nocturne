package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * Real-library corpus: validates the Ogg/Opus parser against the user's
 * actual files (G:\Music\_lossy_opus, ~535 artist folders, opusenc-tagged
 * with embedded art). Assumption-gated: runs on the user's machine, skips
 * cleanly on CI or any machine without the library.
 */
class RealLibraryOpusGoldenTest {
    @Test
    fun realOpusFilesParseWithFullMetadata() {
        val root = Path.of("G:", "Music", "_lossy_opus")
        assumeTrue("user opus library not present on this machine", Files.isDirectory(root))

        val files =
            Files.walk(root).use { stream ->
                stream.filter { p -> p.toString().endsWith(".opus", ignoreCase = true) }
                    .filter { p -> Files.isRegularFile(p) }
                    .toList()
            }
        assumeTrue("opus corpus too small to be meaningful", files.size >= MIN_CORPUS)

        val sample = files.take(SAMPLE_SIZE)
        val failures = mutableListOf<String>()
        var withTitle = 0
        var withArtist = 0
        var withAlbum = 0
        for (path in sample) {
            try {
                FileTagSource(path).use { src ->
                    val tags = TagParser.parse(src)
                    if (tags.title != null) withTitle++
                    if (tags.artist != null) withArtist++
                    if (tags.album != null) withAlbum++
                }
            } catch (e: Exception) {
                failures.add("$path: ${e.message}")
            }
        }

        assertEquals("parse failures:\n${failures.joinToString("\n")}", 0, failures.size)
        assertTrue("only $withTitle/${sample.size} had titles", withTitle * 100 >= sample.size * 95)
        assertTrue("only $withArtist/${sample.size} had artists", withArtist * 100 >= sample.size * 95)
        assertTrue("only $withAlbum/${sample.size} had albums", withAlbum * 100 >= sample.size * 95)
    }

    companion object {
        private const val SAMPLE_SIZE = 200
        private const val MIN_CORPUS = 20
    }
}
