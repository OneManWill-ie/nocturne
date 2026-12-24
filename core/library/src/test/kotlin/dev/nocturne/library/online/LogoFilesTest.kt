package dev.nocturne.library.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LogoFilesTest {
    @get:Rule
    val music = TemporaryFolder()

    private val root get() = music.root.path

    private fun file(path: String): File =
        File(music.root, path).apply {
            parentFile?.mkdirs()
            writeText("x")
        }

    @Test
    fun theArtistsFolderIsFoundAboveTheAlbums() {
        val song = file("AC_DC/Back in Black/01.flac")

        assertEquals(File(music.root, "AC_DC"), artistFolder(listOf(song.path), "AC/DC", root))
        assertNull(artistFolder(listOf(song.path), "Someone", root))
    }

    @Test
    fun theMusicFolderItselfIsNeverAnArtists() {
        val song = file("01.flac")

        assertNull(artistFolder(listOf(song.path), music.root.name, root))
    }

    @Test
    fun aLogoBesideTheAlbumsWinsOverTheSharedFolder() {
        val song = file("Angelmaker/Sanctum/01.flac")
        val shared = file("_logos/Angelmaker.png")

        assertEquals(shared, libraryLogo(listOf(song.path), "Angelmaker", root))
        val own = file("Angelmaker/clearlogo.png")
        assertEquals(own, libraryLogo(listOf(song.path), "Angelmaker", root))
    }

    @Test
    fun aSavedLogoGoesToTheArtistsFolderOrElseTheSharedOne() {
        val filed = file("Muse/Origin/01.flac")
        val loose = file("mix/02.flac")

        assertEquals(File(music.root, "Muse/logo.png"), logoTarget(listOf(filed.path), "Muse", root, "png"))
        assertEquals(File(music.root, "_logos/A_B.jpg"), logoTarget(listOf(loose.path), "A/B", root, "jpg"))
    }

    @Test
    fun onlyAnUntouchedCopyOfTheFetchedPictureCountsAsOurs() {
        val song = file("Muse/Origin/01.flac")
        val fetched = file("kept/muse")

        assertNull(savedCopy(listOf(song.path), "Muse", root, fetched))
        val saved = file("Muse/logo.png")
        assertEquals(saved, savedCopy(listOf(song.path), "Muse", root, fetched))
        saved.writeText("the user's own")
        assertNull(savedCopy(listOf(song.path), "Muse", root, fetched))
    }

    @Test
    fun whatAFileCannotBeCalledIsSwappedOut() {
        assertEquals("a_b_c_d_", safeFileName("a\\b/c:d?"))
        assertEquals("hidden", safeFileName("..hidden"))
    }
}
