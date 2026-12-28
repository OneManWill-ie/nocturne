package dev.nocturne.player.lyrics

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The song whose looked-up lyrics have just been saved. They can still be taken
 * back, in case saving was a slip, until another song comes on; after that they
 * are the song's own, like any others.
 */
class JustSaved {
    private class Song(val id: String, val path: String)

    private var song by mutableStateOf<Song?>(null)

    fun saved(
        id: String,
        path: String,
    ) {
        song = Song(id, path)
    }

    /** The player is on the song [id]. */
    fun nowOn(id: String?) {
        if (song?.id != id) song = null
    }

    fun holds(path: String): Boolean = song?.path == path
}
