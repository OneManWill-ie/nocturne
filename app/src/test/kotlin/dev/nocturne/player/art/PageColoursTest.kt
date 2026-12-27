package dev.nocturne.player.art

import org.junit.Assert.assertEquals
import org.junit.Test

class PageColoursTest {
    @Test
    fun aBlendLaysThePageOverThePlayingSong() {
        assertEquals(Covers("song", "page"), coversFor(PageColours.Blend, "song", "page"))
        assertEquals(Covers("song", null), coversFor(PageColours.Blend, "song", null))
    }

    @Test
    fun oneOrTheOtherCanBeChosen() {
        assertEquals(Covers("page", null), coversFor(PageColours.Page, "song", "page"))
        assertEquals(Covers("song", null), coversFor(PageColours.Page, "song", null))
        assertEquals(Covers("song", null), coversFor(PageColours.Playing, "song", "page"))
    }
}
