package dev.nocturne.player.ui

import org.junit.Assert.assertEquals
import org.junit.Test

private const val WIDE = 400f
private const val TALL = 600f

class PulledBubbleTest {
    private fun spot(
        place: PulledBubble,
        x: Float,
        y: Float,
    ) = pulledSpot(place, x, y, WIDE, TALL)

    @Test
    fun besideTheBarItKeepsLevelWithTheFinger() {
        assertEquals(Spot(24f, 268f), spot(PulledBubble.BesideBar, 280f, 300f))
        assertEquals(Spot(24f, 536f), spot(PulledBubble.BesideBar, 280f, 600f))
    }

    @Test
    fun aFingerGoneThereSendsItAbove() {
        assertEquals(Spot(24f, 196f), spot(PulledBubble.BesideBar, 90f, 300f))
    }

    @Test
    fun aboveTheFingerItFollowsButStaysOnTheList() {
        assertEquals(Spot(136f, 196f), spot(PulledBubble.AboveFinger, 200f, 300f))
        assertEquals(Spot(0f, 196f), spot(PulledBubble.AboveFinger, 10f, 300f))
        assertEquals(Spot(272f, 196f), spot(PulledBubble.AboveFinger, 390f, 300f))
    }

    @Test
    fun withNoRoomAboveItGoesBelow() {
        assertEquals(Spot(136f, 90f), spot(PulledBubble.AboveFinger, 200f, 50f))
    }

    @Test
    fun anUnknownChoiceIsBesideTheBar() {
        assertEquals(PulledBubble.BesideBar, PulledBubble.of("Elsewhere"))
    }
}
