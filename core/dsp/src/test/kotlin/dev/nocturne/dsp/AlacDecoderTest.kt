package dev.nocturne.dsp

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.DataInputStream
import java.nio.ByteBuffer

/**
 * Each file in resources/alac was encoded by ffmpeg from a made-up signal and
 * holds the ALAC config, the packets, and ffmpeg's own decode of them.
 */
class AlacDecoderTest {
    private class Vector(val cookie: ByteArray, val packets: List<ByteArray>, val pcm: ByteArray)

    private fun load(name: String): Vector =
        DataInputStream(javaClass.getResourceAsStream("/alac/$name.bin")!!).use { input ->
            fun block() = ByteArray(input.readInt()).also(input::readFully)
            val cookie = block()
            val packets = List(input.readInt()) { block() }
            Vector(cookie, packets, block())
        }

    private fun check(name: String) {
        val vector = load(name)
        val decoder = AlacDecoder(vector.cookie)
        val out = ByteBuffer.allocate(decoder.maxOutputBytes)
        val all = java.io.ByteArrayOutputStream()
        for (packet in vector.packets) {
            val size = decoder.decode(packet, packet.size, out)
            all.write(out.array(), 0, size)
        }
        assertEquals(name, vector.pcm.size, all.size())
        assertArrayEquals(name, vector.pcm, all.toByteArray())
    }

    @Test
    fun `sixteen bit stereo matches ffmpeg bit for bit`() = check("tone16")

    @Test
    fun `mono matches`() = check("mono16")

    @Test
    fun `noise, sent nearly uncompressed, matches`() = check("noise16")

    @Test
    fun `silence, coded as runs of zeros, matches`() = check("silence16")

    @Test
    fun `twenty-four bit with shifted low bytes matches`() = check("mix24")

    @Test
    fun `six channels come out in the usual order`() = check("six16")

    @Test(expected = IllegalArgumentException::class)
    fun `a packet cut short is refused, not guessed at`() {
        val vector = load("tone16")
        val decoder = AlacDecoder(vector.cookie)
        decoder.decode(vector.packets[0], vector.packets[0].size / 3, ByteBuffer.allocate(decoder.maxOutputBytes))
    }
}
