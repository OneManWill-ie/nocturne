package dev.nocturne.playback

import android.os.Bundle
import androidx.media3.common.MediaMetadata
import android.media.MediaMetadata as CarMetadata

/** Where the song at [index] sits in a queue of [count], counted from one. */
internal fun queuePlace(
    index: Int,
    count: Int,
): Pair<Int, Int>? = if (index in 0 until count) index + 1 to count else null

/**
 * [metadata] saying "track 3 of 40", which is what a car shows. Media3 leaves
 * these out, and the queue itself is kept from the car (it is too long to send).
 */
internal fun placedInQueue(
    metadata: MediaMetadata,
    index: Int,
    count: Int,
): MediaMetadata {
    val (number, total) = queuePlace(index, count) ?: return metadata
    val extras = metadata.extras?.let(::Bundle) ?: Bundle()
    extras.putLong(CarMetadata.METADATA_KEY_TRACK_NUMBER, number.toLong())
    extras.putLong(CarMetadata.METADATA_KEY_NUM_TRACKS, total.toLong())
    // The numbers again as fields: a change of extras alone goes unnoticed.
    return metadata.buildUpon().setTrackNumber(number).setTotalTrackCount(total).setExtras(extras).build()
}
