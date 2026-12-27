package dev.nocturne.player

import dev.nocturne.player.nowplaying.shareWidth
import dev.nocturne.player.nowplaying.titleWidths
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

    @Test
    fun aTitleThatFitsKeepsItsLengthAndTheOtherGetsTheRest() {
        assertEquals(30 to 40, titleWidths(30, 40, 100, gap = 10, least = 20))
        assertEquals(70 to 20, titleWidths(70, 300, 100, gap = 10, least = 20))
    }

    @Test
    fun tooLittleLeftToReadSendsTheOtherUnderneath() {
        assertEquals(85 to null, titleWidths(85, 300, 100, gap = 10, least = 20))
        // A short one that fits whole in a narrow space stays.
        assertEquals(85 to 5, titleWidths(85, 5, 100, gap = 10, least = 20))
    }

    @Test
    fun aTitleTooLongByItselfSharesTheLine() {
        assertEquals(45 to 45, titleWidths(300, 300, 100, gap = 10, least = 20))
    }
}
