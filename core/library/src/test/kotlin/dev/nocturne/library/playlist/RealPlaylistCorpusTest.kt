package dev.nocturne.library.playlist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * Real-library corpus: the user's actual `G:\Music\_playlists\favorites.m3u8`
 * (PowerAMP-export format, and it grows as songs are favorited).
 * Assumption-gated: runs on the user's machine, skips on CI. The no-change
 * roundtrip must be byte-identical (spec-playlists §7 golden).
 */
class RealPlaylistCorpusTest {
    @Test
    fun realFavoritesPlaylistRoundtripsByteIdentical() {
        val file = Path.of("G:", "Music", "_playlists", "favorites.m3u8")
        assumeTrue("user playlist folder not present on this machine", Files.isRegularFile(file))

        val bytes = Files.readAllBytes(file)
        val text = String(bytes, Charsets.UTF_8)

        val doc = M3u.parse(text)
        val pathLines = text.lines().count { it.isNotBlank() && !it.startsWith("#") }
        assertEquals(pathLines, doc.entries.size)
        // A song Nocturne added has no rating line of its own.
        assertTrue("expected the PowerAMP export format", doc.entries.all { entry -> entry.comments.size <= 1 })
        assertEquals("\n", doc.lineSeparator)
        assertTrue(doc.terminated)
        assertTrue(doc.entries.all { entry -> entry.path.startsWith("../") })

        assertEquals("roundtrip must be byte-identical", text, M3u.write(doc))
    }

    @Test
    fun roundtripBytesMatchExactly() {
        val file = Path.of("G:", "Music", "_playlists", "favorites.m3u8")
        assumeTrue("user playlist folder not present on this machine", Files.isRegularFile(file))

        val bytes = Files.readAllBytes(file)
        val doc = M3u.parse(String(bytes, Charsets.UTF_8))
        val rewritten = M3u.write(doc).toByteArray(Charsets.UTF_8)

        assertEquals(bytes.size, rewritten.size)
        assertTrue("bytes must match exactly", bytes.contentEquals(rewritten))
    }
}
