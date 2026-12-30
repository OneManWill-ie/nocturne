package dev.nocturne.library.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Library schema v1 (spec PLAN M1): track metadata + ReplayGain columns +
 * rating (DB cache of the tag value — tags win on rescan, D4) + favorite
 * (app-side only, preserved across scans).
 */
@Suppress("LongParameterList") // flat row data
@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["path"], unique = true),
        Index(value = ["album"]),
        Index(value = ["artist"]),
    ],
)
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val path: String,
    val folder: String,
    val title: String,
    val artist: String? = null,
    val albumArtist: String? = null,
    val album: String? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val year: Int? = null,
    val genre: String? = null,
    // filled by the M2 playback pass
    val durationMs: Long? = null,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val rgTrackGain: Double? = null,
    val rgTrackPeak: Double? = null,
    val rgAlbumGain: Double? = null,
    val rgAlbumPeak: Double? = null,
    // 0-5 stars, cached from tags (tag-first, D4)
    val rating: Int = 0,
    // app-side, never in tags
    val favorite: Boolean = false,
    val dateScannedMs: Long,
    val discName: String? = null,
    /** When the song arrived, once its file has changed since; see [arrivedMs]. */
    val addedMs: Long? = null,
    /** The BANDMEMBERS tag as the file has it; member data is worked out from these each time. */
    val bandMembers: String? = null,
)

/** What "Recently added" goes by: editing a song's tags doesn't make it new. */
val TrackEntity.arrivedMs: Long get() = addedMs ?: lastModifiedMs
