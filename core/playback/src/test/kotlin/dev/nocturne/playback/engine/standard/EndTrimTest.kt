package dev.nocturne.playback.engine.standard

import dev.nocturne.library.tags.OggLength
import org.junit.Assert.assertEquals
import org.junit.Test

/** Timestamps and sizes as logged from Android's decoders. */
class EndTrimTest {
    private val opus = OggLength(frames = 384_657, preSkip = 312)
    private val vorbis = OggLength(frames = 353_404, preSkip = 0)

    @Test
    fun opusKeepsWholeBlocksUpToTheLast() {
        assertEquals(648, framesToKeep(opus, 0, 648, 48_000))
        assertEquals(960, framesToKeep(opus, 8_000_000, 960, 48_000))
        assertEquals(9, framesToKeep(opus, 8_020_000, 960, 48_000))
    }

    @Test
    fun vorbisCutsTheLastBlock() {
        assertEquals(1024, framesToKeep(vorbis, 7_977_505, 1024, 44_100))
        assertEquals(572, framesToKeep(vorbis, 8_000_725, 1024, 44_100))
    }

    @Test
    fun nothingPastTheEndButABadLengthIsIgnored() {
        assertEquals(0, framesToKeep(vorbis, 8_050_000, 1024, 44_100))
        assertEquals(1024, framesToKeep(vorbis, 20_000_000, 1024, 44_100))
    }
}
