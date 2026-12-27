package dev.nocturne.player.queue

import androidx.compose.ui.geometry.Size
import dev.nocturne.player.ui.indexAfterMove
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayingLookTest {
    @Test
    fun aBarStaysBetweenAQuarterAndTheFullHeight() {
        for (bar in 0..2) {
            for (step in 0..100) assertTrue(barHeight(step / 100f, bar) in 0.25f..1f)
        }
    }

    @Test
    fun theCycleJoinsUp() {
        for (bar in 0..2) assertEquals(barHeight(0f, bar), barHeight(1f, bar), 0.001f)
    }

    @Test
    fun stoppedBarsAreStillUneven() {
        assertEquals(3, (0..2).map { barHeight(0f, it) }.distinct().size)
    }

    @Test
    fun theFillGrowsAcrossOrDownTheRow() {
        val row = Size(100f, 40f)
        assertEquals(Size(25f, 40f), playedPart(row, 0.25f, down = false))
        assertEquals(Size(100f, 10f), playedPart(row, 0.25f, down = true))
    }

    @Test
    fun theMarkerStaysWithTheDraggedSong() {
        assertEquals(5, indexAfterMove(index = 2, from = 2, to = 5))
    }

    @Test
    fun aRowDraggedOntoTheCurrentSongPushesItAside() {
        // From below, onto it: the current song moves down one. From above: up one.
        assertEquals(4, indexAfterMove(index = 3, from = 6, to = 3))
        assertEquals(2, indexAfterMove(index = 3, from = 1, to = 3))
    }

    @Test
    fun aDragElsewhereLeavesTheCurrentSongWhereItIs() {
        assertEquals(3, indexAfterMove(index = 3, from = 6, to = 4))
        assertEquals(3, indexAfterMove(index = 3, from = 0, to = 2))
    }
}
