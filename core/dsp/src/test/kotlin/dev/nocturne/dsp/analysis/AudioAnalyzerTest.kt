package dev.nocturne.dsp.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

class AudioAnalyzerTest {
    private val rate = 48_000

    private fun sine(
        hz: Double,
        db: Double,
        phase: Double = 0.0,
    ): (Int) -> Double = { n -> 10.0.pow(db / 20) * sin(2 * PI * hz * n / rate + phase) }

    private fun analyse(
        seconds: Double,
        left: (Int) -> Double,
        right: (Int) -> Double = left,
    ): Analysis {
        val count = (seconds * rate).toInt()
        val analyzer = AudioAnalyzer(rate, 2)
        val samples = FloatArray(count * 2) { (if (it % 2 == 0) left(it / 2) else right(it / 2)).toFloat() }
        analyzer.add(samples, count)
        return analyzer.finish()
    }

    /** EBU Tech 3341's first case: a stereo sine at -23 dBFS is -23 LUFS. */
    @Test
    fun aSineAtMinus23IsMinus23Lufs() {
        val loudness = analyse(20.0, sine(1000.0, -23.0)).loudness!!
        assertEquals(-23.0, loudness.integrated, 0.1)
        assertEquals(-23.0, loudness.maxMomentary.db, 0.1)
        assertEquals(-23.0, loudness.maxShortTerm!!.db, 0.1)
        assertEquals(0.0, loudness.range, 0.1)
    }

    /** Tech 3342's first case: ten seconds at -20 then ten at -30 range over 10 LU. */
    @Test
    fun twoLevelsGiveTheRangeBetweenThem() {
        val loud = sine(1000.0, -20.0)
        val soft = sine(1000.0, -30.0)
        val both: (Int) -> Double = { if (it < 10 * rate) loud(it) else soft(it) }
        assertEquals(10.0, analyse(20.0, both).loudness!!.range, 1.0)
    }

    @Test
    fun levelsAndPeakOfASine() {
        val result = analyse(6.0, sine(997.0, -6.0))
        assertEquals(-6.0, result.peak.db, 0.05)
        assertEquals(-9.01, result.rmsDb, 0.05)
        assertEquals(0.0, result.dcOffsetPercent, 0.01)
        assertEquals(0, result.dynamicRange)
        assertEquals(0, result.clippedRuns)
    }

    /** A quarter of the sample rate, caught off its crests: the samples miss by 3 dB. */
    @Test
    fun truePeakFindsWhatTheSamplesMiss() {
        val result = analyse(1.0, sine(rate / 4.0, -6.0, PI / 4))
        assertEquals(-9.01, result.peak.db, 0.05)
        assertEquals(-6.0, result.truePeak.db, 0.2)
    }

    @Test
    fun fullScaleRunsAreClipping() {
        val square: (Int) -> Double = { n -> (sine(100.0, 6.0)(n)).coerceIn(-1.0, 1.0) }
        assertEquals(400, analyse(1.0, square).clippedRuns)
    }

    @Test
    fun silenceAtBothEndsAndInTheMiddle() {
        val tone = sine(500.0, -12.0)
        val broken: (Int) -> Double = { n ->
            val t = n.toDouble() / rate
            if (t < 0.5 || t in 2.0..<3.0 || t >= 4.0) 0.0 else tone(n)
        }
        val silence = analyse(6.0, broken).silence
        assertEquals(0.5, silence.leadingSeconds, 0.02)
        assertEquals(2.0, silence.trailingSeconds, 0.02)
        assertEquals(1, silence.gaps.size)
        assertEquals(2.0, silence.gaps.single().atSeconds, 0.02)
        assertEquals(1.0, silence.gaps.single().seconds, 0.02)
    }

    @Test
    fun stereoImage() {
        val tone = sine(440.0, -12.0)
        assertEquals(1.0, analyse(1.0, tone).stereo!!.correlation, 0.001)
        assertEquals(-1.0, analyse(1.0, tone, { -tone(it) }).stereo!!.correlation, 0.001)
        assertEquals(6.0, analyse(1.0, tone, sine(440.0, -18.0)).stereo!!.balanceDb, 0.05)
    }

    @Test
    fun bandsAndCutoff() {
        val result = analyse(2.0, sine(100.0, -12.0), sine(10_000.0, -12.0))
        assertEquals(-3.0, result.bands.bass, 0.1)
        assertEquals(-3.0, result.bands.treble, 0.1)
        assertEquals(10_000.0, result.cutoffHz!!, 100.0)
    }

    @Test
    fun theSpectrogramIsBrightWhereTheToneIs() {
        val picture = analyse(3.0, sine(1000.0, -12.0)).spectrogram
        val column = picture.columns / 2
        val row = (0 until picture.rows).maxBy { picture.both[column * picture.rows + it] }
        assertEquals(-12.0, picture.both[column * picture.rows + row].toDouble(), 2.0)
        val share = Math.log(1000.0 / picture.lowestHz) / Math.log(picture.highestHz / picture.lowestHz)
        assertEquals(share * picture.rows, row.toDouble(), 2.0)
    }

    @Test
    fun aLongSongKeepsToAThousandColumns() {
        val picture = analyse(200.0, sine(200.0, -20.0)).spectrogram
        assertTrue(picture.columns in 512..1024)
        assertEquals(200.0, picture.columns * picture.secondsPerColumn, 1.0)
    }

    @Test
    fun silenceHasNoLoudnessOrRange() {
        val result = analyse(2.0, { 0.0 })
        assertNull(result.loudness)
        assertNull(result.dynamicRange)
        assertNull(result.cutoffHz)
        assertEquals(2.0, result.silence.leadingSeconds, 0.02)
    }
}
