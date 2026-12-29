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
    fun aLogoInAnyOfTheArtistsFoldersIsFound() {
        val lossless = file("flac/Muse/Origin/01.flac")
        val lossy = file("opus/Muse/Origin/01.opus")
        val logo = file("opus/Muse/logo.png")

        assertEquals(logo, libraryLogo(listOf(lossless.path, lossy.path), "Muse", root))
    }

    @Test
    fun albumFoldersAreLookedInToo() {
        val inside = file("Muse/Origin/01.flac")
        val logo = file("Muse/Origin/logo.png")
        assertEquals(logo, libraryLogo(listOf(inside.path), "Muse", root))

        val beside = file("Tool - Lateralus/01.flac")
        val other = file("Tool - Lateralus/clearlogo.png")
        assertEquals(other, libraryLogo(listOf(beside.path), "Tool", root))
    }

    @Test
    fun aGuestDoesNotTakeTheHostsLogo() {
        val song = file("Host/Album/01.flac")
        file("Host/logo.png")
        file("Host/Album/logo.png")

        assertNull(libraryLogo(listOf(song.path), "Guest", root))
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

    @Test
    fun furtherLogosAreFoundInNumberOrderOncePerNumber() {
        val lossless = file("flac/Muse/Origin/01.flac")
        val lossy = file("opus/Muse/Origin/01.opus")
        val songs = listOf(lossless.path, lossy.path)
        file("flac/Muse/logo.png")
        val tenth = file("flac/Muse/logo10.png")
        val second = file("flac/Muse/Logo2.jpg")
        file("opus/Muse/logo2.jpg")
        file("flac/Muse/logo-wide.png")

        assertEquals(listOf(second, tenth), moreLogos(songs, "Muse", root))
    }

    @Test
    fun theSharedFolderNumbersAfterADot() {
        val song = file("Various/01.flac")
        val second = file("_logos/Blink 18.2.png")
        file("_logos/Blink 182.png")

        assertEquals(listOf(second), moreLogos(listOf(song.path), "Blink 18", root))
    }

    @Test
    fun anotherLogoTakesTheLowestFreeNumberBesideTheFirst() {
        val song = file("Muse/Origin/01.flac")
        val songs = listOf(song.path)

        fun next(pattern: String = MORE_LOGOS) = anotherLogoTarget(songs, "Muse", root, pattern, "png")

        assertEquals(File(music.root, "Muse/logo.png"), next())
        file("Muse/logo.png")
        assertEquals(File(music.root, "Muse/logo2.png"), next())
        file("Muse/logo2.png")
        file("Muse/logo4.png")
        assertEquals(File(music.root, "Muse/logo3.png"), next())
        assertEquals(File(music.root, "Muse/band-2.png"), next("band-{n}"))
        // A pattern with no number in it would write over itself.
        assertEquals(File(music.root, "Muse/logo3.png"), next("spare"))
    }

    @Test
    fun anotherLogoInTheSharedFolderGoesByTheArtist() {
        val song = file("Various/01.flac")
        file("_logos/Muse.png")

        val target = anotherLogoTarget(listOf(song.path), "Muse", root, MORE_LOGOS, "jpg")

        assertEquals(File(music.root, "_logos/Muse.2.jpg"), target)
    }
}
