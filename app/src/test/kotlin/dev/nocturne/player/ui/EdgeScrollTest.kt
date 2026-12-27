package dev.nocturne.player.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ZONE = 100f
private const val SPEED = 1000f
private const val FRAME = 0.01f

class EdgeScrollTest {
    private val view = 0f..1000f
    private val edges = EdgeScroll(ZONE, SPEED)

    @Test
    fun aRowAwayFromTheEndsLeavesTheListStill() {
        assertEquals(0f, edges.step(500f, view, 0f, FRAME), 0f)
        assertEquals(0f, edges.step(100f, view, -400f, FRAME), 0f)
        assertEquals(0f, edges.step(900f, view, 400f, FRAME), 0f)
    }

    @Test
    fun takenToAnEndItMovesTheListThatWay() {
        assertTrue(edges.step(20f, view, -480f, FRAME) < 0f)
        assertTrue(edges.step(980f, view, 480f, FRAME) > 0f)
    }

    @Test
    fun goesFasterTheNearerTheEndAndNoFasterPastIt() {
        val near = -edges.step(80f, view, -400f, FRAME)
        val nearer = -edges.step(30f, view, -450f, FRAME)
        val past = -EdgeScroll(ZONE, SPEED).step(-300f, view, -800f, FRAME)
        assertTrue(near < nearer)
        assertTrue(nearer < past)
        assertEquals(SPEED * FRAME, past, 0.001f)
    }

    @Test
    fun aRowPickedUpAtTheTopWaitsUntilTakenUp() {
        assertEquals(0f, edges.step(30f, view, 0f, FRAME), 0f)
        assertEquals(0f, edges.step(40f, view, 10f, FRAME), 0f)
        assertTrue(edges.step(0f, view, -30f, FRAME) < 0f)
    }

    @Test
    fun aRowPickedUpAtTheTopAndBroughtBackScrolls() {
        assertEquals(0f, edges.step(30f, view, 0f, FRAME), 0f)
        assertEquals(0f, edges.step(400f, view, 370f, FRAME), 0f)
        assertTrue(edges.step(40f, view, 10f, FRAME) < 0f)
    }

    @Test
    fun aRowPickedUpAtTheBottomWaitsUntilTakenDown() {
        assertEquals(0f, edges.step(970f, view, -10f, FRAME), 0f)
        assertTrue(edges.step(1000f, view, 30f, FRAME) > 0f)
    }

    @Test
    fun heldAgainstAnEndItPicksUpSpeed() {
        val first = -edges.step(0f, view, -500f, FRAME)
        repeat(300) { edges.step(0f, view, -500f, FRAME) }
        val later = -edges.step(0f, view, -500f, FRAME)
        assertEquals(first * 2.5f, later, 0.001f)
        // Coming away from the end starts it over.
        edges.step(60f, view, -440f, FRAME)
        assertEquals(first, -edges.step(0f, view, -500f, FRAME), 0.001f)
    }

    @Test
    fun aNewDragStartsOver() {
        edges.step(500f, view, 0f, FRAME)
        edges.reset()
        assertEquals(0f, edges.step(30f, view, 0f, FRAME), 0f)
    }

    @Test
    fun anUnknownSavedSpeedIsTheUsualOne() {
        assertEquals(DragSpeed.Normal, DragSpeed.of(null))
        assertEquals(DragSpeed.Normal, DragSpeed.of("Ludicrous"))
        assertEquals(DragSpeed.Fast, DragSpeed.of("Fast"))
    }
}
