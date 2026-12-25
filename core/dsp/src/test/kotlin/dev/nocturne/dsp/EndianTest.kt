package dev.nocturne.dsp

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class EndianTest {
    @Test
    fun `each sample is turned round and nothing past the length is touched`() {
        val bytes = byteArrayOf(1, 2, 3, 4, 5, 6, 7)
        swapSamples(bytes, 6, 3)
        assertArrayEquals(byteArrayOf(3, 2, 1, 6, 5, 4, 7), bytes)
        swapSamples(bytes, 6, 2)
        assertArrayEquals(byteArrayOf(2, 3, 6, 1, 4, 5, 7), bytes)
    }
}
