package dev.nocturne.playback.widget

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Hands [use] the newest value offered, one at a time. What arrives while it is
 * busy replaces what was waiting, so a run of quick skips draws the last song
 * instead of working through every one.
 */
internal class Latest<T>(
    scope: CoroutineScope,
    use: suspend (T) -> Unit,
) {
    private val waiting = Channel<T>(Channel.CONFLATED)

    init {
        scope.launch { for (value in waiting) use(value) }
    }

    fun offer(value: T) {
        waiting.trySend(value)
    }

    /** No more is coming; what is already waiting is still used. */
    fun close() {
        waiting.close()
    }
}
