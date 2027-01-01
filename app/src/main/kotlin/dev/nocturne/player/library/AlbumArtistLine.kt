package dev.nocturne.player.library

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.browse.Credit
import dev.nocturne.library.browse.artistsBesides
import dev.nocturne.library.browse.creditNames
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

    /**
     * The artists to name under [track] on a page headed [albumArtist], or null
     * for no line. [after] is said after the name of anyone but the album artist.
     */
    fun under(
        track: TrackEntity,
        albumArtist: String,
        after: (String) -> String? = { null },
    ): String? = albumArtistUnder(hidden, track, albumArtist, after)

    private fun preferences(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    private const val KEY = "hide_album_artist"
}

/** [AlbumArtistLine.under] with the setting passed in. */
internal fun albumArtistUnder(
    hidden: Boolean,
    track: TrackEntity,
    albumArtist: String,
    after: (String) -> String? = { null },
): String? {
    val owners = tagValues(track.albumArtist).ifEmpty { listOf(albumArtist) }
    val whole = !hidden || track.artist == null
    if (whole && displayArtist(track.artist) == albumArtist) return null
    val names = if (whole) track.artist else artistsBesides(track.artist, owners)
    val owned = owners.map(String::lowercase)
    val credits =
        tagValues(names).map { name ->
            val own = name.lowercase() in owned
            Credit(name, own, if (own) null else after(name))
        }
    val said = creditNames(credits)
    return if (whole || said.isNotEmpty()) displayArtist(said.ifEmpty { null }) else null
}
