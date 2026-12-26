package dev.nocturne.playback.engine.standard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoudnessStreamsTest {
    @Test
    fun eachMomentBelongsToTheLatestTrackStartedByThen() {
        val streams = LoudnessStreams()
        assertNull(streams.at(0))
        streams.add(LoudnessStream(100, "a", null, null))
        streams.add(LoudnessStream(200, "b", null, null))
        assertEquals("a", streams.at(199)?.id)
        assertEquals("b", streams.at(200)?.id)
        // A new queue restarts the clock below what was there before.
        streams.add(LoudnessStream(150, "c", null, null))
        assertEquals("c", streams.at(500)?.id)
    }
}
