package dev.nocturne.player.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterBuzzTest {
    @Test
    fun aNewLetterBuzzesAndTheSameOneDoesNot() {
        assertTrue(reachesNewLetter("A", "B"))
        assertTrue(reachesNewLetter("B", "A"))
        assertFalse(reachesNewLetter("B", "B"))
    }

    @Test
    fun takingHoldOfTheGripDoesNotBuzz() {
        assertFalse(reachesNewLetter(null, "A"))
    }

    @Test
    fun aListWithNothingToSayDoesNotBuzz() {
        assertFalse(reachesNewLetter(null, null))
        assertFalse(reachesNewLetter("A", null))
    }

    @Test
    fun anUnknownSavedChoiceIsTheLightOne() {
        assertEquals(LetterBuzz.Light, LetterBuzz.of(null))
        assertEquals(LetterBuzz.Light, LetterBuzz.of("Loud"))
        assertEquals(LetterBuzz.Off, LetterBuzz.of("Off"))
    }
}
