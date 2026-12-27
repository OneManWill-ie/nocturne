package dev.nocturne.player.info

/** What each measurement means, for the taps on their names. */
internal object Explanations {
    const val NYQUIST = "The highest pitch this sample rate can hold at all: half of it."
    const val CUTOFF =
        "The highest pitch with anything in it (above -100 dBFS for more than a moment). Lossy files usually stop " +
            "sharply at 16 to 20 kHz; a lossless file that does too was probably made from a lossy one."
    const val CORRELATION =
        "How alike the two sides are: 1 is mono, 0 is unrelated, below 0 means they partly cancel on one speaker."
    const val SIDE_MID = "How much is different between the sides compared with what they share. Lower is narrower."
    const val BANDS =
        "This band's share of all the sound's energy. 0 dB would be all of it, -3 dB half, -10 dB a tenth."
    const val SUBSONIC = "The share below 20 Hz, which can't be heard. Much of it suggests rumble."
    const val PEAK = "The largest sample. 0 dBFS is the most a file can hold."
    const val TRUE_PEAK =
        "The highest point the waveform reaches between samples, which a converter has to reproduce. " +
            "Above 0 dBTP it may distort."
    const val DC_OFFSET = "How far the waveform sits off centre on average. It should be nearly nothing."
    const val RMS = "The average level, without any weighting for how the ear hears."
    const val DR =
        "The second-highest peak over the level of the loudest fifth of the song, in dB, as the Loudness War " +
            "database measures it. Small numbers mean heavy compression."
    const val PER_CHANNEL = "Crest is the gap between a channel's peak and its average."
    const val LOUDNESS = "Loudness as the ear hears it over the whole song (EBU R128)."
    const val RANGE = "How far apart its quiet and loud passages are, in loudness units."
    const val PLR = "True peak over loudness: how much the peaks stand out of the body of the song."
    const val MOMENTARY = "The loudest 0.4 seconds, and where it starts."
    const val SHORT_TERM = "The loudest 3 seconds, and where they start."
    const val SUGGESTED =
        "The ReplayGain 2.0 gain for this song alone: what brings it to -18 LUFS. Nothing is written to the file."
    const val HEADROOM = "How much it could be turned up before its true peak passes -1 dBTP."
    const val CLIPPING = "Places where the signal sits at full scale for three samples or more, its tops cut flat."
}
