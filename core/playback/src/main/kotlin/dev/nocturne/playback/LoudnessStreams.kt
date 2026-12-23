package dev.nocturne.playback

import dev.nocturne.dsp.LoudnessTags
import dev.nocturne.dsp.ReplayGainSettings
import dev.nocturne.dsp.replayGain
import dev.nocturne.library.browse.albumKey
import dev.nocturne.library.db.TrackEntity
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

/**
 * The gain for any queued track, from the settings and the library as they are
 * now: a rescan or a settings change applies to what is already playing.
 * Written on any thread, read on the playback thread.
 */
internal class LoudnessBook {
    private class Entry(val tags: LoudnessTags, val album: String?)

    @Volatile
    var settings = ReplayGainSettings()

    @Volatile
    private var entries: Map<String, Entry> = emptyMap()

    fun update(tracks: List<TrackEntity>) {
        entries =
            tracks.associate { track ->
                val tags = LoudnessTags(track.rgTrackGain, track.rgTrackPeak, track.rgAlbumGain, track.rgAlbumPeak)
                track.id.toString() to Entry(tags, albumKey(track))
            }
    }

    fun gain(stream: LoudnessStream): Float {
        val known = entries
        val own = known[stream.id]
        val album = own?.album
        val shares = album != null && (known[stream.previousId]?.album == album || known[stream.nextId]?.album == album)
        return replayGain(own?.tags ?: LoudnessTags(), settings, shares)
    }
}
