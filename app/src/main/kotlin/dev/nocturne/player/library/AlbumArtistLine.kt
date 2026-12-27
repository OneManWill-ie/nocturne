package dev.nocturne.player.library

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.browse.artistsBesides
import dev.nocturne.library.browse.tagValues
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.nowplaying.displayArtist

/** Whether an album's song rows leave out the artist the album is already headed by. */
object AlbumArtistLine {
    var hidden by mutableStateOf(false)
        private set

    fun load(context: Context) {
        hidden = preferences(context).getBoolean(KEY, false)
    }

    fun set(
        context: Context,
        value: Boolean,
    ) {
        preferences(context).edit().putBoolean(KEY, value).apply()
        hidden = value
    }

    /** The artists to name under [track] on a page headed [albumArtist], or null for no line. */
    fun under(
        track: TrackEntity,
        albumArtist: String,
    ): String? {
        if (!hidden || track.artist == null) return displayArtist(track.artist).takeIf { it != albumArtist }
        val owners = tagValues(track.albumArtist).ifEmpty { listOf(albumArtist) }
        return artistsBesides(track.artist, owners)?.let(::displayArtist)
    }

    private fun preferences(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    private const val KEY = "hide_album_artist"
}
