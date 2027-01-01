package dev.nocturne.player.update

import android.content.Intent
import dev.nocturne.library.update.Release

/** Where looking for and installing an update has got to. */
sealed interface UpdateState {
    data object Idle : UpdateState

    data object Checking : UpdateState

    data object Current : UpdateState

    data object Unreachable : UpdateState

    data class Available(val release: Release, val problem: String? = null) : UpdateState

    data class Downloading(val release: Release, val done: Float) : UpdateState

    /** Handed to Android, which asks with [confirm] before it goes on. */
    data class Installing(val release: Release, val confirm: Intent? = null) : UpdateState
}
