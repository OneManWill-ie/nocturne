package dev.nocturne.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayFailuresTest {
    @Test
    fun `a song that will not play is passed over`() {
        assertTrue(skipsPast(failures = 1, hasNext = true))
    }

    @Test
    fun `it stops at the end of the queue, or after several in a row`() {
        assertFalse(skipsPast(failures = 1, hasNext = false))
        assertFalse(skipsPast(failures = 5, hasNext = true))
    }
}
