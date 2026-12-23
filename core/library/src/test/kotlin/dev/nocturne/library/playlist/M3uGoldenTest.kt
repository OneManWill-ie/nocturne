package dev.nocturne.library.playlist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Path

/**
 * M3U golden vectors per spec-playlists §7 — parse/write in the user's real
 * format (`#EXTM3U` + per-entry `#EXT-X-RATING` + relative paths, LF,
 * terminated), plus CRLF/EXTINF/BOM variants. The no-change roundtrip must
 * be byte-identical.
 */
class M3uGoldenTest {
    private val userFormat =
        listOf(
            "#EXTM3U",
            "#EXT-X-RATING:0",
            "../_lossless/artist/album/track_one.flac",
            "#EXT-X-RATING:0",
            "../_lossless/artist/album/track_two.flac",
            "#EXT-X-RATING:0",
            "../_lossy/other/track_three.mp3",
        ).joinToString("\n") + "\n"

    @Test
    fun userFormatRoundtripsByteIdentical() {
        val doc = M3u.parse(userFormat)
        assertEquals(3, doc.entries.size)
        assertEquals(listOf("#EXTM3U"), doc.prologue)
        assertEquals(
            "../_lossless/artist/album/track_one.flac",
            doc.entries[0].path,
        )
        assertEquals(listOf("#EXT-X-RATING:0"), doc.entries[0].comments)
        assertEquals("\n", doc.lineSeparator)
        assertTrue(doc.terminated)
        assertEquals(userFormat, M3u.write(doc))
    }

    @Test
    fun crlfUnterminatedRoundtripsByteIdentical() {
        val text = "#EXTM3U\r\n#EXTINF:123,Artist - Title\r\nmusic/track.mp3"
        val doc = M3u.parse(text)
        assertEquals("\r\n", doc.lineSeparator)
        assertFalse(doc.terminated)
        assertEquals(listOf("#EXTINF:123,Artist - Title"), doc.entries[0].comments)
        assertEquals(text, M3u.write(doc))
    }

    @Test
    fun extinfAndCommentsTravelWithTheirEntryOnReorder() {
        val doc = M3u.parse(userFormat)
        val reordered = doc.copy(entries = doc.entries.reversed())
        val written = M3u.write(reordered)
        // entry order flipped; each entry's rating comment still precedes its own path
        val lines = written.split("\n").filter { it.isNotBlank() }
        // lines: [header, comment1, path1, comment2, path2, comment3, path3]
        assertEquals("#EXT-X-RATING:0", lines[1])
        assertEquals("../_lossy/other/track_three.mp3", lines[2])
        assertEquals("#EXT-X-RATING:0", lines[3])
        assertEquals("../_lossless/artist/album/track_two.flac", lines[4])
        assertEquals("#EXT-X-RATING:0", lines[5])
        assertEquals("../_lossless/artist/album/track_one.flac", lines[6])
    }

    @Test
    fun removingAnEntryRemovesOnlyItsComments() {
        val doc = M3u.parse(userFormat)
        val withoutMiddle = doc.copy(entries = doc.entries.filterIndexed { i, _ -> i != 1 })
        val expected =
            listOf(
                "#EXTM3U",
                "#EXT-X-RATING:0",
                "../_lossless/artist/album/track_one.flac",
                "#EXT-X-RATING:0",
                "../_lossy/other/track_three.mp3",
            ).joinToString("\n") + "\n"
        assertEquals(expected, M3u.write(withoutMiddle))
    }

    @Test
    fun deletingTheFirstEntryKeepsTheHeader() {
        val doc = M3u.parse(userFormat)
        val withoutFirst = doc.copy(entries = doc.entries.drop(1))
        val written = M3u.write(withoutFirst)
        assertTrue(written.startsWith("#EXTM3U\n"))
        assertFalse(written.contains("track_one"))
    }

    @Test
    fun newEntryPathIsRelativeToThePlaylistDirectory() {
        val playlistDir = Path.of("G:", "Music", "_playlists")
        val musicRoot = Path.of("G:", "Music")
        val track = Path.of("G:", "Music", "_lossless", "a", "b", "c.flac")
        assertEquals("../_lossless/a/b/c.flac", M3u.entryPathFor(track, playlistDir, musicRoot))
    }

    @Test
    fun newEntryOutsideMusicRootStaysAbsolute() {
        val playlistDir = Path.of("G:", "Music", "_playlists")
        val musicRoot = Path.of("G:", "Music")
        val track = Path.of("H:", "elsewhere", "track.flac")
        assertEquals("H:/elsewhere/track.flac", M3u.entryPathFor(track, playlistDir, musicRoot))
    }

    @Test
    fun entryPathResolutionInvertsEmission() {
        val playlistDir = Path.of("G:", "Music", "_playlists")
        val emitted =
            M3u.entryPathFor(
                Path.of("G:", "Music", "_lossless", "a", "b", "c.flac"),
                playlistDir,
                Path.of("G:", "Music"),
            )
        val resolved = M3u.resolveEntryPath(emitted, playlistDir)
        assertEquals(Path.of("G:", "Music", "_lossless", "a", "b", "c.flac").normalize(), resolved)
    }

    @Test
    fun bomIsPreserved() {
        val text = M3u.UTF8_BOM + "#EXTM3U\n../a.flac\n"
        val doc = M3u.parse(text)
        assertTrue(doc.hadByteOrderMark)
        assertEquals(text, M3u.write(doc))
    }

    @Test
    fun blankLinesArePreservedVerbatim() {
        val text = "#EXTM3U\n\n../a.flac\n\n#comment tail\n"
        val doc = M3u.parse(text)
        assertEquals(text, M3u.write(doc))
        assertEquals(1, doc.entries.size)
        assertEquals(listOf("", "#comment tail"), doc.epilogue)
    }

    @Test
    fun trailingCommentsBecomeEpilogue() {
        val text = "#EXTM3U\n../a.flac\n#trailer\n"
        val doc = M3u.parse(text)
        assertEquals(listOf("#trailer"), doc.epilogue)
        assertEquals(text, M3u.write(doc))
    }

    @Test
    fun headerOnlyFileRoundtrips() {
        val text = "#EXTM3U\n"
        val doc = M3u.parse(text)
        assertEquals(0, doc.entries.size)
        assertEquals(text, M3u.write(doc))
    }
}
