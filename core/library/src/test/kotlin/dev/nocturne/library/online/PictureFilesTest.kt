package dev.nocturne.library.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PictureFilesTest {
    @get:Rule
    val music = TemporaryFolder()

    private val root get() = music.root.path

    private fun file(
        path: String,
        text: String = "x",
    ): File =
        File(music.root, path).apply {
            parentFile?.mkdirs()
            writeText(text)
        }

    @Test
    fun anIconInTheArtistsFolderWinsOverTheSharedOne() {
        val song = file("Muse/Origin/01.flac")
        val shared = file("_icons/Muse.png")

        assertEquals(shared, libraryIcon(listOf(song.path), "Muse", root))
        val named = file("Muse/artist.jpg")
        assertEquals(named, libraryIcon(listOf(song.path), "Muse", root))
        val icon = file("Muse/icon.png")
        assertEquals(icon, libraryIcon(listOf(song.path), "Muse", root))
    }

    @Test
    fun albumArtAndLogosAreNotIcons() {
        val song = file("Muse/Origin/01.flac")
        file("Muse/folder.jpg")
        file("Muse/logo.png")
        file("Muse/Origin/icon.png")

        assertNull(libraryIcon(listOf(song.path), "Muse", root))
    }

    @Test
    fun aSquareLogoIsOnlyOffered() {
        val song = file("Muse/Origin/01.flac")
        val spare = file("Muse/logo-icon.png")

        assertEquals(spare, spareIcon(listOf(song.path), "Muse", root))
        assertNull(libraryIcon(listOf(song.path), "Muse", root))
    }

    @Test
    fun aNewIconGoesInTheArtistsFolderElseTheSharedOne() {
        val song = file("Muse/Origin/01.flac")
        val loose = file("Various/01.flac")

        assertEquals(File(music.root, "Muse/icon.png"), iconTarget(listOf(song.path), "Muse", root, "png"))
        assertEquals(File(music.root, "_icons/AC_DC.jpg"), iconTarget(listOf(loose.path), "AC/DC", root, "jpg"))
    }

    @Test
    fun aPlaylistsPictureGoesByItsName() {
        val list = file("_playlists/Drive.time.m3u8")
        val picture = file("_playlists/Drive.time.jpg")

        assertEquals(picture, playlistPicture(list))
        assertNull(playlistPicture(file("_playlists/Drive.m3u8")))
    }

    @Test
    fun renamingAPlaylistTakesItsPicture() {
        val old = File(music.root, "Old.m3u")
        val new = file("New.m3u")
        val picture = file("Old.png")

        movePlaylistPicture(old, new)

        assertFalse(picture.exists())
        assertEquals(File(music.root, "New.png"), playlistPicture(new))
    }

    @Test
    fun aPictureTwoPlaylistsShareIsCopiedAndKept() {
        val gone = File(music.root, "Mix.m3u")
        file("Mix.m3u8")
        val new = file("Other.m3u")
        val picture = file("Mix.png")

        movePlaylistPicture(gone, new)
        dropPlaylistPicture(gone)

        assertTrue(picture.exists())
        assertEquals(File(music.root, "Other.png"), playlistPicture(new))
    }

    @Test
    fun deletingAPlaylistDropsItsPicture() {
        val picture = file("Mix.png")

        dropPlaylistPicture(File(music.root, "Mix.m3u"))

        assertFalse(picture.exists())
    }

    @Test
    fun aPictureTakesOverFromTheOneBefore() {
        val old = file("Muse/artist.jpg", "old")
        val target = File(music.root, "Muse/artist.png")

        assertTrue(putPicture(target, "new".toByteArray(), old))

        assertEquals("new", target.readText())
        assertFalse(old.exists())
        assertEquals(listOf("artist.png"), target.parentFile!!.list()!!.toList())
    }
}
