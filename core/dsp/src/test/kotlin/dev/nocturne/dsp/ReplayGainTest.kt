package dev.nocturne.dsp

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ReplayGainTest {
    private val tags = LoudnessTags(trackGain = -6.0, trackPeak = 0.5, albumGain = -12.0, albumPeak = 0.9)
    private val settings = ReplayGainSettings()

    private fun db(
        tags: LoudnessTags,
        settings: ReplayGainSettings = this.settings,
        sharesAlbum: Boolean = false,
    ) = gainToDb(replayGain(tags, settings, sharesAlbum))

    @Test
    fun autoFollowsTheAlbumRun() {
        assertEquals(-6.0, db(tags), 1e-4)
        assertEquals(-12.0, db(tags, sharesAlbum = true), 1e-4)
    }

    @Test
    fun sourceAndPreampAreHonoured() {
        assertEquals(-12.0, db(tags, settings.copy(source = ReplayGainSource.Album)), 1e-4)
        assertEquals(-6.0, db(tags, settings.copy(source = ReplayGainSource.Track), sharesAlbum = true), 1e-4)
        assertEquals(-3.0, db(tags, settings.copy(preampDb = 3f)), 1e-4)
        assertEquals(0.0, db(tags, settings.copy(mode = ReplayGainMode.Off)), 1e-4)
    }

    @Test
    fun albumSourceFallsBackToTrackGain() {
        val trackOnly = LoudnessTags(trackGain = -4.0)
        assertEquals(-4.0, db(trackOnly, settings.copy(source = ReplayGainSource.Album)), 1e-4)
    }

    @Test
    fun boostIsCappedAtThePeak() {
        val quiet = LoudnessTags(trackGain = 12.0, trackPeak = 0.5)
        assertEquals(2f, replayGain(quiet, settings, false), 1e-6f)
        assertEquals(12.0, db(quiet, settings.copy(mode = ReplayGainMode.Apply)), 1e-4)
    }

    @Test
    fun withoutAPeakTagNothingIsBoostedWhenPreventingClipping() {
        assertEquals(1f, replayGain(LoudnessTags(trackGain = 4.0), settings, false), 0f)
    }

    @Test
    fun untaggedFilesUseTheirOwnPreamp() {
        val preamps = settings.copy(preampDb = -9f, untaggedPreampDb = -5f)
        assertEquals(-5.0, db(LoudnessTags(), preamps), 1e-4)
    }

    private fun samples(vararg values: Int): ByteBuffer {
        val buffer = ByteBuffer.allocate(values.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        values.forEach { buffer.putShort(it.toShort()) }
        buffer.flip()
        return buffer
    }

    private fun scaled(
        input: ByteBuffer,
        channels: Int,
        ramp: GainRamp,
    ): IntArray {
        val out = ByteBuffer.allocate(input.remaining())
        scalePcm(input, out, PcmKind.Int16, channels, ramp)
        return IntArray(out.remaining() / 2) { out.getShort().toInt() }
    }

    @Test
    fun scalesAndClampsWithoutConsumingTheInput() {
        val input = samples(1000, -1000, 30000, -30000)
        val ramp = GainRamp().apply { jumpTo(2f) }
        assertArrayEquals(intArrayOf(2000, -2000, 32767, -32768), scaled(input, 2, ramp))
        assertEquals(8, input.remaining())
    }

    @Test
    fun aGlideMovesOncePerFrameAcrossBuffers() {
        val ramp = GainRamp().apply { glideTo(0f, 4) }
        assertArrayEquals(intArrayOf(750, 750, 500, 500), scaled(samples(1000, 1000, 1000, 1000), 2, ramp))
        assertArrayEquals(intArrayOf(250, 250, 0, 0), scaled(samples(1000, 1000, 1000, 1000), 2, ramp))
    }

    @Test
    fun twentyFourBitSamplesKeepTheirSign() {
        val input = ByteBuffer.wrap(byteArrayOf(0x00, 0x00, 0x80.toByte()))
        val out = ByteBuffer.allocate(3)
        scalePcm(input, out, PcmKind.Int24, 1, GainRamp().apply { jumpTo(0.5f) })
        assertArrayEquals(byteArrayOf(0x00, 0x00, 0xC0.toByte()), out.array())
    }
}
