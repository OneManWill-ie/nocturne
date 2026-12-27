package dev.nocturne.player.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import dev.nocturne.library.browse.markFavorites
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.playlists.PlaylistShelf

/** The library as the hearts see it. */
data class MarkedLibrary(
    val tracks: List<TrackEntity>,
    /** The order a playlist gives Favorites; null when they're Nocturne's own. */
    val favoriteOrder: List<TrackEntity>?,
)

/** With a playlist chosen for favorites, it decides which songs have the heart. */
@Composable
fun rememberMarkedLibrary(
    shelf: PlaylistShelf,
    tracks: List<TrackEntity>,
): MarkedLibrary {
    val fromPlaylist = shelf.favoritesKey != null
    val listed = shelf.favoritesList?.tracks
    // The list has to be read for the hearts to be right, whatever page is up.
    LaunchedEffect(tracks, shelf.favoritesKey) {
        shelf.tracks = tracks
        // Playlists already read are matched again: a song may have come or gone.
        if (shelf.favoritesKey != null || shelf.playlists != null) shelf.reload()
    }
    return remember(tracks, fromPlaylist, listed) {
        if (fromPlaylist) {
            MarkedLibrary(markFavorites(tracks, listed.orEmpty()), listed.orEmpty())
        } else {
            MarkedLibrary(tracks, null)
        }
    }
}
