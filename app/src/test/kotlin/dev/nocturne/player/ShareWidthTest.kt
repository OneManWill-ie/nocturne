package dev.nocturne.player

import org.junit.Assert.assertEquals
import org.junit.Test

class ShareWidthTest {
    @Test
    fun namesThatFitKeepTheirLength() {
        assertEquals(30 to 40, shareWidth(30, 40, 100))
    }

    @Test
    fun aShortAlbumLeavesTheRestToTheArtists() {
        assertEquals(80 to 20, shareWidth(300, 20, 100))
        assertEquals(20 to 80, shareWidth(20, 300, 100))
    }

    @Test
    fun twoLongOnesSplitTheLine() {
        assertEquals(51 to 50, shareWidth(300, 200, 101))
    }
}
