package dev.nocturne.player.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GripPlaceTest {
    /** A list or grid of [heights] rows, [across] to a row, seen through [VIEW] after scrolling [by]. */
    private fun shown(
        total: Int,
        heights: (Int) -> Int,
        by: Int,
        across: Int = 1,
    ): List<ShownRow> {
        var start = -by
        return (0 until total).chunked(across).flatMapIndexed { row, items ->
            val from = start
            start += heights(row)
            items.map { ShownRow(it, from, heights(row)) }
        }.filter { it.start < VIEW && it.start + it.size > 0 }
    }

    /** The grip's place at every pixel of the way down. */
    private fun places(
        total: Int,
        heights: (Int) -> Int,
        across: Int = 1,
    ): List<Float> {
        val length = (0 until (total + across - 1) / across).sumOf(heights)
        return (0..length - VIEW).map { offView(shown(total, heights, it, across), 0..VIEW, total).place }
    }

    private fun assertSmooth(
        places: List<Float>,
        mostAPixel: Float,
    ) {
        assertEquals(0f, places.first(), 0f)
        assertEquals(1f, places.last(), 0f)
        places.zipWithNext { a, b -> assertTrue("$a to $b", b >= a && b - a <= mostAPixel) }
    }

    @Test
    fun theGripMovesAsThePixelsDoNotAsRowsCome() {
        // Twelve rows in a view of nine and a half: a row at a time would be 40 % a step.
        assertSmooth(places(12, { 100 }), 0.01f)
    }

    @Test
    fun itStaysSmoothWithAShortFirstRow() {
        assertSmooth(places(30, { if (it == 0) 40 else 100 }), 0.005f)
    }

    @Test
    fun aGridWithAPartLastRowIsSmoothToo() {
        assertSmooth(places(40, { 200 }, across = 3), 0.01f)
    }

    @Test
    fun rowsLaidOutButOutOfSightDoNotCount() {
        val rows = listOf(ShownRow(2, -100, 100), ShownRow(3, 0, 100), ShownRow(4, 100, 100))

        assertEquals(OffView(3f, 5f), offView(rows, 0..200, 10))
    }

    @Test
    fun draggingToAPlaceLandsTheGripThere() {
        val total = 12
        val rows = shown(total, { 100 }, 0)
        for (at in listOf(0f, 0.3f, 0.5f, 0.9f)) {
            val jump = jumpFor(rows, 0..VIEW, total, at)

            val there = shown(total, { 100 }, jump.index * 100 + jump.offset)
            assertEquals(at, offView(there, 0..VIEW, total).place, 0.01f)
        }
        assertEquals(Jump(total - 1, 0), jumpFor(rows, 0..VIEW, total, 1f))
    }

    private companion object {
        const val VIEW = 950
    }
}
