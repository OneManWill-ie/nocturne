package dev.nocturne.playback.car

import android.content.Context
import dev.nocturne.library.db.TrackEntity

/** One line on the car's screen: a folder to open, or something to play. */
data class CarEntry(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val folder: Boolean = false,
    /** The song whose cover goes with it. */
    val artOf: Long? = null,
    /** A folder whose own folders are best shown as covers. */
    val grid: Boolean = false,
)

/** What choosing something plays: [tracks], beginning at [start]. */
class CarQueue(val tracks: List<TrackEntity>, val start: Int)

/** The library as a car browses it. The app supplies it, knowing how the library is arranged. */
interface CarLibrary {
    suspend fun children(parentId: String): List<CarEntry>

    /** Null if [id] no longer names anything. */
    suspend fun queue(id: String): CarQueue?

    suspend fun search(query: String): List<CarEntry>

    /** What a spoken "play ..." means; empty words mean anything. */
    suspend fun spoken(query: String): CarQueue?
}

/** Where the app leaves its maker of [CarLibrary] before the service starts. */
object CarLibraries {
    const val ROOT = "root"
    var create: ((Context) -> CarLibrary)? = null
}
