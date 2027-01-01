package dev.nocturne.player.library

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.playlist.PlaylistChange
import dev.nocturne.library.playlist.lacking
import dev.nocturne.library.playlist.placesOf
import dev.nocturne.player.playlists.PlaylistShelf
import dev.nocturne.player.settings.PageChoices
import dev.nocturne.player.settings.SettingNote
import dev.nocturne.player.settings.SettingSide
import dev.nocturne.player.settings.SettingsColumn

/** Which list the Favorites tab and the heart go by. */
@Composable
fun FavoritesPage(
    state: LibraryState,
    actions: LibraryActions,
) {
    val shelf = actions.playlists
    LaunchedEffect(Unit) { shelf.reload() }
    val files = state.playlists.orEmpty()
    SettingsColumn("Favourites", actions.navigator::back) {
        SettingNote(
            "With a playlist chosen, the Favourites tab shows it and the heart adds to and removes " +
                "from the file itself. Favourites kept in Nocturne are left as they are.",
            Modifier.padding(horizontal = SettingSide),
        )
        PageChoices<TrackGroup?>(
            options = listOf(null) + files,
            selected = files.firstOrNull { it.key == shelf.favoritesKey },
            label = { it?.name ?: "Kept in Nocturne" },
            detail = { it?.detail },
        ) { shelf.favoritesKey = it?.key }
    }
}

/**
 * Adds [tracks] to the favorites playlist, or takes them out of it. False if
 * the chosen file isn't there to change.
 */
fun PlaylistShelf.setInFavorites(
    tracks: List<TrackEntity>,
    favorite: Boolean,
): Boolean {
    val list = favoritesList ?: return false
    if (favorite) {
        val new = list.lacking(tracks)
        if (new.isNotEmpty()) add(list, new)
    } else {
        val places = list.placesOf(tracks.map { it.id }.toSet())
        if (places.isNotEmpty()) change(list, PlaylistChange.RemoveSeveral(places))
    }
    return true
}
