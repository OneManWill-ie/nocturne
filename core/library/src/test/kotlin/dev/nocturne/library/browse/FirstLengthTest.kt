package dev.nocturne.library.browse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FirstLengthTest {
    @Test
    fun aLengthOfZeroPassesToTheNextMeasure() {
        assertEquals(20_000L, firstLength("a.oga", { 0L }, { 20_000L }))
        assertEquals(20_000L, firstLength("a.oga", { null }, { 20_000L }))
    }

    @Test
    fun theFirstRealAnswerWins() {
        assertEquals(5L, firstLength("a.mp3", { 5L }, { error("not asked") }))
    }

    @Test
    fun nothingKnownIsNothing() {
        assertNull(firstLength("a.ape", { 0L }, { null }))
    }
}
