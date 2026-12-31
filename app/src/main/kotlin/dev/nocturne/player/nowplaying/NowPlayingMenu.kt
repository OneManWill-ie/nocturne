package dev.nocturne.player.nowplaying

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import dev.nocturne.library.browse.albumKey
import dev.nocturne.library.browse.placesOf
import dev.nocturne.library.browse.tagValues
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.DetailKind
import dev.nocturne.player.library.LibraryActions
import dev.nocturne.player.library.LibraryState
import dev.nocturne.player.library.MenuChoice
import dev.nocturne.player.library.MenuSection
import dev.nocturne.player.library.Menus
import dev.nocturne.player.library.favoriteChoice
import dev.nocturne.player.lyrics.lyricChoices
import dev.nocturne.player.settings.Customise
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.menu.MenuSheet
import dev.nocturne.player.ui.menu.SheetHeader

/** Where the playing song can be followed to, including the playlists that hold it. */
@Composable
fun NowPlayingMenu(
    track: TrackEntity,
    menus: Menus,
    actions: LibraryActions,
    state: LibraryState,
    onNavigate: () -> Unit,
) {
    // The files may not have been read yet, or have changed since.
    LaunchedEffect(Unit) { actions.playlists.reload() }
    val isFavorite = state.catalog.favorites.any { it.id == track.id }
    val buttons =
        listOf(
            MenuChoice(Glyphs.PlaylistAdd, "Add to playlist", "Playlist") { menus.adding = listOf(track) },
            favoriteChoice(isFavorite) { actions.track.setFavorite(listOf(track), !isFavorite) },
        )
    val detail = listOfNotNull(displayArtist(track.artist), track.album).joinToString(" · ")
    val customise =
        MenuChoice(Glyphs.Settings, "Customise this screen") {
            menus.playing = null
            menus.customising = Customise.NowPlaying
        }
    val songRows =
        listOf(MenuChoice(Glyphs.Info, "Info and tags") { menus.info = track }) + lyricChoices(track, menus) + customise
    MenuSheet(
        artPath = track.path,
        onDismiss = { menus.playing = null },
        header = { SheetHeader(track.path, track.title, detail) },
        buttons = buttons,
        groups =
            listOf(
                MenuSection(songRows),
                MenuSection(goingTo(track, menus, actions, state, onNavigate)),
                inPlaylists(track, actions, state, onNavigate),
            ),
    )
}

/** The pages the song is part of. */
private fun goingTo(
    track: TrackEntity,
    menus: Menus,
    actions: LibraryActions,
    state: LibraryState,
    onNavigate: () -> Unit,
): List<MenuChoice> {
    fun go(
        kind: DetailKind,
        key: String,
    ) {
        actions.navigator.open(kind, key)
        onNavigate()
    }
    val artists = tagValues(track.artist)
    // Only worth its own row when it isn't simply the artist again.
    val albumArtist = tagValues(track.albumArtist).firstOrNull()?.takeIf { it !in artists }
    val genre = tagValues(track.genre).firstOrNull()
    val folder = state.catalog.folders.firstOrNull { group -> group.tracks.any { it.id == track.id } }
    return listOfNotNull(
        albumKey(track)?.let { key ->
            MenuChoice(Glyphs.Album, "Go to album", detail = track.album.orEmpty()) { go(DetailKind.Album, key) }
        },
        artists.firstOrNull()?.let {
            MenuChoice(Glyphs.Person, "Go to artist", detail = displayArtist(track.artist)) {
                menus.goToArtist(track, actions, onNavigate)
            }
        },
        albumArtist?.let { name ->
            MenuChoice(Glyphs.Person, "Go to album artist", detail = name) {
                go(DetailKind.AlbumArtist, name.lowercase())
            }
        },
        genre?.let { name ->
            MenuChoice(Glyphs.Note, "Go to genre", detail = name) { go(DetailKind.Genre, name.lowercase()) }
        },
        folder?.let { MenuChoice(Glyphs.Folder, "Go to folder", detail = it.name) { go(DetailKind.Folder, it.key) } },
    )
}

private fun inPlaylists(
    track: TrackEntity,
    actions: LibraryActions,
    state: LibraryState,
    onNavigate: () -> Unit,
): MenuSection {
    val rows =
        placesOf(track.id, state.playlists.orEmpty()).map { place ->
            val lines = place.playlist.lines.orEmpty().size
            val where = "Song ${place.line + 1} of $lines"
            MenuChoice(Glyphs.Queue, place.playlist.name, detail = where) {
                actions.navigator.openPlaylist(place.playlist.key, place.line)
                onNavigate()
            }
        }
    return MenuSection(rows, "In these playlists")
}
