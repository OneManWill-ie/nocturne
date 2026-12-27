package dev.nocturne.player.nowplaying

import org.junit.Assert.assertEquals
import org.junit.Test

class NowButtonsTest {
    private fun shown(
        order: String?,
        hidden: String?,
    ) = arrangeButtons(order, hidden).filter { it.shown }.map { it.button }

    @Test
    fun nothingSavedShowsEveryButton() {
        assertEquals(NowButton.entries.toList(), shown(null, null))
    }

    @Test
    fun theSavedOrderAndHiddenOnesAreKept() {
        val order = "Sleep,Queue,Lyrics,Favorite,Repeat,Shuffle"

        assertEquals(
            listOf(NowButton.Sleep, NowButton.Lyrics, NowButton.Favorite, NowButton.Shuffle),
            shown(order, "Queue,Repeat"),
        )
    }

    @Test
    fun everyOneOfThemMayBeHidden() {
        assertEquals(emptyList<NowButton>(), shown(null, NowButton.entries.joinToString(",") { it.name }))
    }
}
