package dev.nocturne.playback.wake

/** Whether a Bluetooth device that was to be shown the queue is still connected. */
internal object CarLink {
    var connected = false
        private set

    /** Told of every change; the service's, while it runs. */
    var watcher: (() -> Unit)? = null

    fun set(now: Boolean) {
        connected = now
        watcher?.invoke()
    }
}
