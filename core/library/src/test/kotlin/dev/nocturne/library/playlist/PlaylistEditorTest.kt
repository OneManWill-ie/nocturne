package dev.nocturne.library.playlist

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime

class PlaylistEditorTest {
    @get:Rule
    val temp = TemporaryFolder()

    // The user's export style: a rating line before each path, CRLF, relative paths.
    private val original =
        "#EXTM3U\r\n" +
            "#EXT-X-RATING:0\r\n../a/one.opus\r\n" +
            "#EXT-X-RATING:5\r\n../a/two ☆.opus\r\n" +
            "#EXT-X-RATING:0\r\n../a/three.opus\r\n"
    private val paths = listOf("../a/one.opus", "../a/two ☆.opus", "../a/three.opus")

    private fun file(
        text: String = original,
        bytes: ByteArray = text.toByteArray(),
    ): Path = temp.newFile("list.m3u8").toPath().also { Files.write(it, bytes) }

    private fun text(file: Path) = String(Files.readAllBytes(file), Charsets.UTF_8)

    @Test
    fun everyWriteGivesTheFileANewDate() {
        val file = file()
        val old = FileTime.fromMillis(1_000_000_000_000L)

        Files.setLastModifiedTime(file, old)
        val edit = PlaylistEditor.edit(file, paths) { it.removed(0) }!!
        assertTrue(Files.getLastModifiedTime(file) > old)

        Files.setLastModifiedTime(file, old)
        assertTrue(PlaylistEditor.undo(edit))
        assertTrue(Files.getLastModifiedTime(file) > old)
    }

    @Test
    fun movingAnEntryTakesItsCommentAlong() {
        val file = file()
        assertNotNull(PlaylistEditor.edit(file, paths) { it.moved(2, 0) })
        val expected =
            "#EXTM3U\r\n" +
                "#EXT-X-RATING:0\r\n../a/three.opus\r\n" +
                "#EXT-X-RATING:0\r\n../a/one.opus\r\n" +
                "#EXT-X-RATING:5\r\n../a/two ☆.opus\r\n"
        assertEquals(expected, text(file))
    }

    @Test
    fun removingAndAddingLeaveOtherLinesAsTheyWere() {
        val file = file()
        PlaylistEditor.edit(file, paths) { it.removed(1).appended(listOf("../b/new.opus")) }
        val expected =
            "#EXTM3U\r\n#EXT-X-RATING:0\r\n../a/one.opus\r\n#EXT-X-RATING:0\r\n../a/three.opus\r\n../b/new.opus\r\n"
        assertEquals(expected, text(file))
    }

    @Test
    fun aFileChangedElsewhereIsNotTouched() {
        val file = file()
        assertNull(PlaylistEditor.edit(file, paths.dropLast(1)) { it.removed(0) })
        assertEquals(original, text(file))
    }

    @Test
    fun undoRestoresTheBytesUnlessTheFileMovedOn() {
        val file = file()
        val edit = PlaylistEditor.edit(file, paths) { it.removed(0) }!!
        assertTrue(PlaylistEditor.undo(edit))
        assertEquals(original, text(file))

        val again = PlaylistEditor.edit(file, paths) { it.removed(0) }!!
        Files.write(file, "#EXTM3U\n".toByteArray())
        assertFalse(PlaylistEditor.undo(again))
        assertEquals("#EXTM3U\n", text(file))
    }

    @Test
    fun anOldCodePageFileStaysInItsCodePage() {
        val bytes = "Bj\u00f6rk.mp3\nb.mp3\n".toByteArray(charset("windows-1252"))
        val file = file(bytes = bytes)
        PlaylistEditor.edit(file, listOf("Björk.mp3", "b.mp3")) { it.removed(1) }
        assertArrayEquals("Bj\u00f6rk.mp3\n".toByteArray(charset("windows-1252")), Files.readAllBytes(file))
    }

    @Test
    fun anEmptyPlaylistGainsItsFirstEntry() {
        val file = file("")
        PlaylistEditor.edit(file, emptyList()) { it.appended(listOf("a.mp3")) }
        assertEquals("a.mp3\n", text(file))
    }

    @Test
    fun newPlaylistsAreMinimalAndNeverReplaceOne() {
        val folder = temp.root.toPath().resolve("_playlists")
        val file = PlaylistEditor.create(folder, " road/trip? ", listOf("../a.opus"))!!
        assertEquals("roadtrip.m3u8", file.fileName.toString())
        assertEquals("#EXTM3U\n../a.opus\n", text(file))
        assertNull(PlaylistEditor.create(folder, "roadtrip", emptyList()))
        assertNull(PlaylistEditor.create(folder, "..", emptyList()))
    }

    @Test
    fun renamingKeepsTheExtensionAndNeverReplacesAnother() {
        val folder = temp.root.toPath()
        val file = PlaylistEditor.create(folder, "one", listOf("a.mp3"))!!
        PlaylistEditor.create(folder, "two", emptyList())

        assertNull(PlaylistEditor.rename(file, "two"))
        assertNull(PlaylistEditor.rename(file, "?"))
        val renamed = PlaylistEditor.rename(file, "Three")!!
        assertEquals("Three.m3u8", renamed.fileName.toString())
        assertEquals("#EXTM3U\na.mp3\n", text(renamed))
        val recased = PlaylistEditor.rename(renamed, "three")!!
        assertEquals("three.m3u8", recased.toRealPath().fileName.toString())
    }

    @Test
    fun deletingRemovesTheFileOnce() {
        val file = PlaylistEditor.create(temp.root.toPath(), "gone", emptyList())!!

        assertTrue(PlaylistEditor.delete(file))
        assertFalse(Files.exists(file))
        assertFalse(PlaylistEditor.delete(file))
    }
}
