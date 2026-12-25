package dev.nocturne.library.tags

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FolderArtTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the usual names are preferred in order`() {
        assertEquals("Cover.JPG", FolderArt.pick(listOf("front.jpg", "Folder.jpg", "Cover.JPG", "song.flac")))
        assertEquals("folder.png", FolderArt.pick(listOf("front.jpg", "folder.png")))
        assertEquals(
            "AlbumArt_{B5}_Large.jpg",
            FolderArt.pick(listOf("AlbumArtSmall.jpg", "AlbumArt_{B5}_Small.jpg", "AlbumArt_{B5}_Large.jpg")),
        )
    }

    @Test
    fun `other pictures and other files are left alone`() {
        assertNull(FolderArt.pick(listOf("Scan.jpg", "Booklet - 1.jpg", "cover.txt", "cover", "song.flac")))
    }

    @Test
    fun `a song with no picture of its own gets its folder's`() {
        val song = folder.newFile("song.mp3").apply { writeBytes(ByteArray(64)) }
        folder.newFile("cover.jpg").writeBytes(byteArrayOf(1, 2, 3))
        try {
            assertArrayEquals(byteArrayOf(1, 2, 3), coverData(song.toPath()))
            FolderArt.enabled = false
            assertNull(coverData(song.toPath()))
        } finally {
            FolderArt.enabled = true
        }
    }
}
