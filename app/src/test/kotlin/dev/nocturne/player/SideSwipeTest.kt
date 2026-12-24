package dev.nocturne.player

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
}
