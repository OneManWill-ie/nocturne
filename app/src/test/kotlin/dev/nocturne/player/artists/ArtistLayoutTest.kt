package dev.nocturne.player.artists

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistLayoutTest {
    @Test
    fun songsCanBeHiddenOnlyWhileThereAreAlbums() {
        val hidden = ArtistLayout(songs = false)

        assertFalse(hidden.songsShown(albumCount = 2))
        assertTrue(hidden.songsShown(albumCount = 0))
        assertTrue(ArtistLayout().songsShown(albumCount = 2))
    }

    @Test
    fun hidingTheSongsIsOnlyOfferedWhereItWouldDoSomething() {
        assertTrue(ArtistLayout().canHideSongs(ownAlbums = 1))
        assertFalse(ArtistLayout().canHideSongs(ownAlbums = 0))
        assertFalse(ArtistLayout(albums = false).canHideSongs(ownAlbums = 3))
    }

    @Test
    fun theCoverCanBeKeptForArtistsWithNoLogo() {
        val withoutLogo = ArtistLayout(onlyWithoutLogo = true)

        assertTrue(ArtistLayout().pictureShown(hasLogo = true))
        assertTrue(withoutLogo.pictureShown(hasLogo = false))
        assertFalse(withoutLogo.pictureShown(hasLogo = true))
        assertFalse(ArtistLayout(picture = false, onlyWithoutLogo = true).pictureShown(hasLogo = false))
    }
}
