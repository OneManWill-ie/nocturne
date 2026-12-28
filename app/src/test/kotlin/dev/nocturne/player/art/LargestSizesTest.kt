package dev.nocturne.player.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LargestSizesTest {
    private val sizes = LargestSizes()

    @Test
    fun theLargestSeenStandsIn() {
        sizes.note("a.flac", 116)
        sizes.note("a.flac", 960)
        sizes.note("a.flac", 144)
        assertEquals(960, sizes["a.flac"])
    }

    @Test
    fun aFileNeverSeenHasNone() {
        sizes.note("a.flac", 116)
        assertNull(sizes["b.flac"])
        sizes.clear()
        assertNull(sizes["a.flac"])
    }
}
