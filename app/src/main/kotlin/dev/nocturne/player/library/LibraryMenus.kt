package dev.nocturne.player.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumKey
import dev.nocturne.library.browse.tagValues
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.DetailKind
import dev.nocturne.player.artists.ArtistBackingPicker
import dev.nocturne.player.artists.ArtistColourPicker
import dev.nocturne.player.artists.ArtistLayoutStore
import dev.nocturne.player.logos.LogoSet
import dev.nocturne.player.logos.LogoShelf
import dev.nocturne.player.logos.LogoWithCounts
import dev.nocturne.player.logos.hasMoreLogos
import dev.nocturne.player.logos.rememberLogo
import dev.nocturne.player.lyrics.SaveLyricsDialog
import dev.nocturne.player.nowplaying.NowPlayingMenu
import dev.nocturne.player.nowplaying.displayArtist
import dev.nocturne.player.pictures.PictureHost
import dev.nocturne.player.pictures.PictureKind
import dev.nocturne.player.pictures.PictureRequest
import dev.nocturne.player.pictures.Subject
import dev.nocturne.player.pictures.artistRequest
import dev.nocturne.player.pictures.subjectOf
import dev.nocturne.player.playlists.AddToPlaylistDialog
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.LocalAppearance
import dev.nocturne.player.ui.MenuSheet
import dev.nocturne.player.ui.SheetHeader
import dev.nocturne.player.ui.StarBar

/**
 * A long-pressed song; [remove] takes it out of the playlist it was pressed in,
 * [rest] is it and what follows it in that list, and [select] starts picking songs from there.
 */
class TrackTarget(
    val track: TrackEntity,
    val remove: (() -> Unit)? = null,
    val rest: List<TrackEntity> = emptyList(),
    val select: (() -> Unit)? = null,
)

class GroupTarget(val kind: DetailKind, val group: TrackGroup)

/** Which menu or chooser is up. One holder for the library and Now Playing. */
class Menus {
    var track by mutableStateOf<TrackTarget?>(null)

    /** A logo or icon the user is about to choose. */
    var picture by mutableStateOf<PictureRequest?>(null)

    /** An artist whose page the user is about to pick a colour for. */
    var colourFor by mutableStateOf<TrackGroup?>(null)

    /** An artist whose logo the user is about to pick a background for. */
    var backingFor by mutableStateOf<String?>(null)

    /** A song whose tags and file are being looked at. */
    var info by mutableStateOf<TrackEntity?>(null)

    /** A song whose lyrics are to be saved, after whatever needs asking. */
    var savingLyrics by mutableStateOf<TrackEntity?>(null)

    /** The song Now Playing's own menu is up for. */
    var playing by mutableStateOf<TrackEntity?>(null)
    var group by mutableStateOf<GroupTarget?>(null)

    /** Songs waiting for a playlist to go into. */
    var adding by mutableStateOf<List<TrackEntity>?>(null)

    /** Artists to choose between, for a song by several. */
    var artists by mutableStateOf<List<String>?>(null)

    fun track(
        track: TrackEntity,
        remove: (() -> Unit)? = null,
        rest: List<TrackEntity> = emptyList(),
        select: (() -> Unit)? = null,
    ) {
        this.track = TrackTarget(track, remove, rest, select)
    }

    fun group(
        kind: DetailKind,
        group: TrackGroup,
    ) {
        this.group = GroupTarget(kind, group)
    }

    /** Straight there for one artist, a choice for several. */
    fun goToArtist(
        track: TrackEntity,
        actions: LibraryActions,
        onNavigate: () -> Unit,
    ) {
        val names = tagValues(track.artist)
        if (names.size > 1) {
            artists = names
        } else {
            names.firstOrNull()?.let {
                actions.openArtist(it)
                onNavigate()
            }
        }
    }
}

/** One tap in a menu sheet; [word] is the short name shown under it as a button, if words are on. */
class MenuChoice(
    val icon: ImageVector,
    val label: String,
    val word: String = label,
    val lit: Boolean = false,
    /** A second line under the name, in a row. */
    val detail: String = "",
    val run: () -> Unit,
)

/** The heart, worded for what tapping it will do. */
fun favoriteChoice(
    isFavorite: Boolean,
    run: () -> Unit,
) = MenuChoice(
    if (isFavorite) Glyphs.Heart else Glyphs.HeartOutline,
    if (isFavorite) "Remove from favorites" else "Add to favorites",
    if (isFavorite) "Unfavorite" else "Favorite",
    lit = isFavorite,
    run = run,
)

class MenuSection(val title: String, val rows: List<MenuChoice>)

class MenuAction(val label: String, val run: () -> Unit)

/** A dialog of one-tap choices. */
@Composable
fun ActionDialog(
    title: String,
    actions: List<MenuAction>,
    onDismiss: () -> Unit,
    footer: @Composable () -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                for (action in actions) {
                    TextButton(
                        onClick = {
                            // Closed first, so an action can open another dialog.
                            onDismiss()
                            action.run()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(action.label) }
                }
                footer()
            }
        },
        confirmButton = {},
    )
}

/** Draws whichever of [menus] is up. */
@Composable
fun MenuHost(
    menus: Menus,
    actions: LibraryActions,
    state: LibraryState,
    onNavigate: () -> Unit,
) {
    menus.track?.let { target ->
        // Not the song's own mark: a playlist's copy of it doesn't carry the list's say.
        val isFavorite = state.catalog.favorites.any { it.id == target.track.id }
        TrackMenu(target, isFavorite, menus, actions, onNavigate)
    }
    menus.playing?.let { NowPlayingMenu(it, menus, actions, state, onNavigate) }
    SaveLyricsDialog(menus)
    menus.group?.let { GroupMenu(it, menus, actions, state.musicRoot, onNavigate) }
    PictureHost(menus.picture, actions.pictures) { menus.picture = null }
    ArtistColourPicker(menus, state.musicRoot)
    ArtistBackingPicker(menus)
    menus.adding?.let { AddToPlaylistDialog(it, state.playlists, actions.playlists) { menus.adding = null } }
    menus.artists?.let { names ->
        ActionDialog(
            title = "Go to artist",
            actions =
                names.map { name ->
                    MenuAction(name) {
                        actions.openArtist(name)
                        onNavigate()
                    }
                },
            onDismiss = { menus.artists = null },
        )
    }
}

@Composable
private fun TrackMenu(
    target: TrackTarget,
    isFavorite: Boolean,
    menus: Menus,
    actions: LibraryActions,
    onNavigate: () -> Unit,
) {
    val track = target.track
    val dismiss = { menus.track = null }
    val buttons =
        listOf(
            MenuChoice(Glyphs.Next, "Play next", "Next") { actions.playNext(listOf(track)) },
            MenuChoice(Glyphs.QueueAdd, "Add to queue", "Queue") { actions.addToQueue(listOf(track)) },
            MenuChoice(Glyphs.PlaylistAdd, "Add to playlist", "Playlist") { menus.adding = listOf(track) },
            favoriteChoice(isFavorite) { actions.track.setFavorite(listOf(track), !isFavorite) },
        )
    val rows =
        listOfNotNull(
            target.rest.takeIf { it.size > 1 }?.let { rest ->
                MenuChoice(Glyphs.QueueBelow, "Add this and ${rest.size - 1} below to queue") {
                    actions.addToQueue(rest)
                }
            },
            MenuChoice(Glyphs.Info, "Info and tags") { menus.info = track },
            albumKey(track)?.let {
                MenuChoice(Glyphs.Album, "Go to album") {
                    actions.openAlbum(track)
                    onNavigate()
                }
            },
            tagValues(track.artist).firstOrNull()?.let {
                MenuChoice(Glyphs.Person, "Go to artist") { menus.goToArtist(track, actions, onNavigate) }
            },
            target.select?.let { MenuChoice(Glyphs.Select, "Select", run = it) },
            target.remove?.let { MenuChoice(Glyphs.Remove, "Remove from playlist", run = it) },
        )
    val detail = listOfNotNull(displayArtist(track.artist), track.album).joinToString(" · ")
    val stars = LocalAppearance.current.stars
    val header: @Composable () -> Unit = {
        SheetHeader(track.path, track.title, detail) {
            if (stars) {
                StarBar(rating = track.rating, onRate = {
                    actions.track.rate(track, it)
                    dismiss()
                })
            }
        }
    }
    MenuSheet(dismiss, header, buttons, rows)
}

/** For an album, artist, genre, folder or playlist. */
@Composable
private fun GroupMenu(
    target: GroupTarget,
    menus: Menus,
    actions: LibraryActions,
    musicRoot: String,
    onNavigate: () -> Unit,
) {
    val group = target.group
    val context = LocalContext.current
    val isArtist = target.kind == DetailKind.Artist || target.kind == DetailKind.AlbumArtist
    // An album's artist is the album artist, else the first song's.
    val artist =
        group.tracks.firstOrNull()
            ?.takeIf { target.kind == DetailKind.Album }
            ?.let { tagValues(it.albumArtist).firstOrNull() ?: tagValues(it.artist).firstOrNull() }
    val buttons =
        listOf(
            MenuChoice(Glyphs.Play, "Play") { actions.play(group.tracks) },
            MenuChoice(Glyphs.Shuffle, "Shuffle") { actions.shuffle(group.tracks) },
            MenuChoice(Glyphs.Next, "Play next", "Next") { actions.playNext(group.tracks) },
            MenuChoice(Glyphs.QueueAdd, "Add to queue", "Queue") { actions.addToQueue(group.tracks) },
            MenuChoice(Glyphs.PlaylistAdd, "Add to playlist", "Playlist") { menus.adding = group.tracks },
            // A band member named only in a tag has no songs to do any of this with.
        ).takeIf { group.tracks.isNotEmpty() }.orEmpty()
    val logo = if (isArtist) rememberLogo(group, musicRoot) else null
    val subject = subjectOf(group, isArtist)
    // Nothing goes behind a logo that has the cover picture behind it.
    val plainPage = remember(context) { !ArtistLayoutStore(context).load().pictureShown(hasLogo = true) }
    val rows =
        listOfNotNull(
            artist?.let {
                MenuChoice(Glyphs.Person, "Go to artist") {
                    actions.openArtist(it)
                    onNavigate()
                }
            },
            MenuChoice(Glyphs.Picture, "Choose a logo") {
                menus.picture = artistRequest(group, PictureKind.Logo)
            }.takeIf { isArtist },
            MenuChoice(Glyphs.Shuffle, "Next logo") {
                LogoSet.next(context, group.name, group.tracks.map { it.path }, musicRoot)
            }.takeIf { isArtist && hasMoreLogos(group, musicRoot) },
            subject?.let {
                MenuChoice(Glyphs.Badge, "Choose an icon") {
                    menus.picture = iconRequest(group, it, isArtist)
                }
            },
            MenuChoice(Glyphs.Colour, "Choose a page colour") { menus.colourFor = group }.takeIf { isArtist },
            MenuChoice(Glyphs.LogoBackground, "Choose the logo background") { menus.backingFor = group.name }
                .takeIf { logo != null && plainPage },
            MenuChoice(Glyphs.Search, "Look for a logo again") { LogoShelf.lookAgain(context, group.name) }
                .takeIf { isArtist && logo == null && LogoShelf.lookedInVain(context, group.name) },
        )
    val header: @Composable () -> Unit = {
        if (logo != null) {
            // The logo names them; a cover beside it would only take its room.
            Box(Modifier.padding(start = LogoSide, end = LogoSide, bottom = LogoGap)) {
                LogoWithCounts(logo, group.name, group.detail, centred = true)
            }
        } else {
            SheetHeader(group.tracks.firstOrNull()?.path, group.name, group.detail, subject)
        }
    }
    MenuSheet({ menus.group = null }, header, buttons, rows)
}

private val LogoSide = 24.dp
private val LogoGap = 12.dp

private fun iconRequest(
    group: TrackGroup,
    subject: Subject,
    isArtist: Boolean,
): PictureRequest {
    if (isArtist) return artistRequest(group, PictureKind.Icon)
    val covers = group.tracks.distinctBy { it.album }.map { it.path }
    return PictureRequest(subject, PictureKind.Icon, covers)
}
