package dev.nocturne.playback.engine.standard

import dev.nocturne.library.tags.OggLength

/** One track's stretch of the player's running clock, and who is queued either side. */
internal class LoudnessStream(
    val offsetUs: Long,
    val id: String?,
    val previousId: String?,
    val nextId: String?,
    /** For Ogg files, where the real audio stops. */
    val length: OggLength? = null,
)

/** Which track is in the audio at a given moment. Playback thread only. */
internal class LoudnessStreams {
    private val streams = ArrayList<LoudnessStream>()

    fun add(stream: LoudnessStream) {
        // A seek or a new queue restarts the clock: anything at or after this point is stale.
        streams.removeAll { it.offsetUs >= stream.offsetUs }
        streams.add(stream)
        if (streams.size > KEPT) streams.removeAt(0)
    }

    fun at(timeUs: Long): LoudnessStream? = streams.lastOrNull { it.offsetUs <= timeUs } ?: streams.firstOrNull()

    private companion object {
        /** The playing track and the few the player has read ahead. */
        const val KEPT = 8
    }
}
