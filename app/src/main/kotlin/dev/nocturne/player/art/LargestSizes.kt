package dev.nocturne.player.art

import java.util.concurrent.ConcurrentHashMap

/** The largest size each file's cover has been decoded at. */
internal class LargestSizes {
    private val largest = ConcurrentHashMap<String, Int>()

    fun note(
        path: String,
        sizePx: Int,
    ) {
        largest.merge(path, sizePx, ::maxOf)
    }

    operator fun get(path: String): Int? = largest[path]

    fun clear() = largest.clear()
}
