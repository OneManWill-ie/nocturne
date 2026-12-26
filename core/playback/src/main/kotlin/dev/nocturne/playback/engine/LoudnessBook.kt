package dev.nocturne.playback.engine

import dev.nocturne.dsp.LoudnessTags
import dev.nocturne.dsp.ReplayGainSettings
import dev.nocturne.dsp.replayGain
import dev.nocturne.library.browse.albumKey
import dev.nocturne.library.db.TrackEntity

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

    /** The factor for the song [id], queued between [previousId] and [nextId]. */
    fun gain(
        id: String?,
        previousId: String?,
        nextId: String?,
    ): Float {
        val known = entries
        val own = known[id]
        val album = own?.album
        val shares = album != null && (known[previousId]?.album == album || known[nextId]?.album == album)
        return replayGain(own?.tags ?: LoudnessTags(), settings, shares)
    }
}
