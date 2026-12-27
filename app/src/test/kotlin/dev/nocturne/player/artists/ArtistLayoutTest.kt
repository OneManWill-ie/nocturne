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
}
