package dev.nocturne.player.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SideSwipeTest {
    @Test
    fun aLevelDragFarEnoughRightGoesBack() {
        assertTrue(goesBack(dx = 300f, dy = 40f, far = 200f))
    }

    @Test
    fun shortSteepAndLeftwardDragsDoNot() {
        assertFalse(goesBack(dx = 150f, dy = 0f, far = 200f))
        assertFalse(goesBack(dx = 250f, dy = -300f, far = 200f))
        assertFalse(goesBack(dx = -300f, dy = 0f, far = 200f))
    }

    @Test
    fun onlyADragSettingOffRightwardsIsRefused() {
        assertTrue(headsRight(dx = 30f, dy = 5f, slop = 20f))
        assertFalse(headsRight(dx = -30f, dy = 0f, slop = 20f))
        assertFalse(headsRight(dx = 30f, dy = 40f, slop = 20f))
        assertFalse(headsRight(dx = 10f, dy = 0f, slop = 20f))
    }
}
