package dev.nocturne.player.nowplaying

import org.junit.Assert.assertEquals
import org.junit.Test

class InfoPanelsTest {
    @Test
    fun aSwipeEitherWayGoesRoundThePanels() {
        val start = pageOf(InfoPanel.Format)

        assertEquals(InfoPanel.Format, panelAt(start))
        assertEquals(InfoPanel.UpNext, panelAt(start + 1))
        assertEquals(InfoPanel.UpNext, panelAt(start - 1))
        assertEquals(InfoPanel.UpNext, panelAt(pageOf(InfoPanel.UpNext)))
    }
}
