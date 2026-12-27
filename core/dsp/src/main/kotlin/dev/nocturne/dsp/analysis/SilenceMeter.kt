@file:Suppress("MagicNumber") // what counts as silent

package dev.nocturne.dsp.analysis

/** Silence at the start, at the end and in between, judged a hundredth of a second at a time. */
internal class SilenceMeter(private val sampleRate: Int) {
    private val windowSize = sampleRate / 100
    private var inWindow = 0
    private var loudest = 0f
    private var done = 0L

    /** Frames of silence since the last sound, or since the start. */
    private var quiet = 0L
    private var leading = -1L
    private val gaps = ArrayList<Gap>()

    fun add(size: Float) {
        if (size > loudest) loudest = size
    }

    fun endFrame() {
        if (++inWindow == windowSize) endWindow()
    }

    private fun endWindow() {
        if (loudest < THRESHOLD) {
            quiet += inWindow
        } else {
            if (leading < 0) {
                leading = quiet
            } else if (quiet >= sampleRate * LEAST_GAP) {
                gaps.add(Gap(seconds(done - quiet), seconds(quiet)))
            }
            quiet = 0
        }
        done += inWindow
        inWindow = 0
        loudest = 0f
    }

    fun silence(): Silence {
        if (inWindow > 0) endWindow()
        // All silent counts as leading, not as both ends.
        return if (leading < 0) {
            Silence(seconds(done), 0.0, emptyList())
        } else {
            Silence(seconds(leading), seconds(quiet), gaps.toList())
        }
    }

    private fun seconds(frames: Long): Double = frames.toDouble() / sampleRate

    private companion object {
        /** -60 dBFS. */
        const val THRESHOLD = 0.001f
        const val LEAST_GAP = 0.5
    }
}
