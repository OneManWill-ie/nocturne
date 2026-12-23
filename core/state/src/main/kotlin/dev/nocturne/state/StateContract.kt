package dev.nocturne.state

/**
 * The push-state contract: one Media3 session-state stream, fanned out to
 * every consumer (UI, widgets, notification) — the StateBus pattern
 * (D9) without a custom bus.
 */
object StateContract {
    const val VERSION: Int = 1
    val CONSUMERS: List<String> = listOf("ui", "widgets", "notification")
}
