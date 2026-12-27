package dev.nocturne.player.playlists

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistTicksTest {
    @Test
    fun aSecondTapAlwaysTakesTheFirstBack() {
        for (whole in listOf(true, false)) {
            val once = tappedTick(whole, null)
            assertEquals(!whole, once)
            assertNull(tappedTick(whole, once))
        }
    }

    @Test
    fun aMissingDotNameSaysWhyOnlyWithoutFullAccess() {
        val path = "primary/Music/artist/...album/...song.opus"
        assertEquals(path, missingText(path, allFiles = true))
        assertTrue(missingText(path, allFiles = false).contains("All files access"))
        assertEquals("../music/song.opus", missingText("../music/song.opus", allFiles = false))
    }
}
