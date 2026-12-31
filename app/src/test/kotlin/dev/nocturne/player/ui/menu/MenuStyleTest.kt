package dev.nocturne.player.ui.menu

import dev.nocturne.player.ui.Appearance
import dev.nocturne.player.ui.Glyphs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuStyleTest {
    private val things = listOf(listOf(PopItem("Next logo", Glyphs.Shuffle) {}), emptyList())

    @Test
    fun menusAreSolidTilesUntilChanged() {
        assertEquals(MenuLook.Cards, Appearance().menuLook)
        assertEquals(MenuShape.Tiles, Appearance().menuShape)
    }

    @Test
    fun onlyTheBigCoverLayoutFansAMenuOut() {
        assertTrue(fansOut(MenuShape.Art, things))
        assertFalse(fansOut(MenuShape.Tiles, things))
        assertFalse(fansOut(MenuShape.Round, things))
    }

    @Test
    fun choicesAndBoxesStayAList() {
        val choice = PopItem("Year", ticked = false) {}
        val box = PopItem("Show former members", Glyphs.Person, ticked = true, boxed = true) {}
        assertFalse(fansOut(MenuShape.Art, listOf(listOf(choice))))
        assertFalse(fansOut(MenuShape.Art, things + listOf(listOf(box))))
    }
}
