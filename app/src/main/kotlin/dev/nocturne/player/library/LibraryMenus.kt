package dev.nocturne.player.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import dev.nocturne.player.settings.Customise
import dev.nocturne.player.settings.CustomiseSheet
import dev.nocturne.player.settings.LocalSettingsHost
import dev.nocturne.player.settings.SettingsHost
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.LocalAppearance
import dev.nocturne.player.ui.StarBar
import dev.nocturne.player.ui.menu.ArtistChooser
import dev.nocturne.player.ui.menu.MenuSheet
import dev.nocturne.player.ui.menu.SheetHeader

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

    /** The screen whose settings are up over it. */
    var customising by mutableStateOf<Customise?>(null)

    /** A song by several artists, one of which is to be chosen. */
    var artistsOf by mutableStateOf<TrackEntity?>(null)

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
            artistsOf = track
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
    if (isFavorite) "Remove from favourites" else "Add to favourites",
    if (isFavorite) "Unfavourite" else "Favourite",
    lit = isFavorite,
    run = run,
)

/** Rows of a menu that belong together, under a heading of their own if [title] says one. */
class MenuSection(val rows: List<MenuChoice>, val title: String = "")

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
    menus.artistsOf?.let { ArtistMenu(it, menus, actions, state, onNavigate) }
    CustomiseHost(menus, actions, state, onNavigate)
}

/** The Customise sheet, from which a setting with a page of its own leaves for it. */
@Composable
private fun CustomiseHost(
    menus: Menus,
    actions: LibraryActions,
    state: LibraryState,
    onNavigate: () -> Unit,
) {
    val screen = menus.customising ?: return
    val host =
        SettingsHost(state, actions) { kind, key ->
            menus.customising = null
            actions.navigator.open(kind, key)
            onNavigate()
        }
    CompositionLocalProvider(LocalSettingsHost provides host) {
        CustomiseSheet(screen) { menus.customising = null }
    }
}

@Composable
private fun ArtistMenu(
    track: TrackEntity,
    menus: Menus,
    actions: LibraryActions,
    state: LibraryState,
    onNavigate: () -> Unit,
) {
    val pick: (String) -> Unit = {
        actions.openArtist(it)
        onNavigate()
    }
    ArtistChooser(track, state.catalog.artists, pick) { menus.artistsOf = null }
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
    val songRows =
        listOfNotNull(
            target.rest.takeIf { it.size > 1 }?.let { rest ->
                MenuChoice(Glyphs.QueueBelow, "Add this and ${rest.size - 1} below to queue") {
                    actions.addToQueue(rest)
                }
            },
            MenuChoice(Glyphs.Info, "Info and tags") { menus.info = track },
        )
    val goRows =
        listOfNotNull(
            albumKey(track)?.let {
                MenuChoice(Glyphs.Album, "Go to album") {
                    actions.openAlbum(track)
                    onNavigate()
                }
            },
            tagValues(track.artist).firstOrNull()?.let {
                MenuChoice(Glyphs.Person, "Go to artist") { menus.goToArtist(track, actions, onNavigate) }
            },
        )
    val listRows =
        listOfNotNull(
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
    val groups = listOf(songRows, goRows, listRows).map { MenuSection(it) }
    MenuSheet(track.path, dismiss, header, buttons, groups)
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
    val goRows =
        listOfNotNull(
            artist?.let {
                MenuChoice(Glyphs.Person, "Go to artist") {
                    actions.openArtist(it)
                    onNavigate()
                }
            },
        )
    val lookRows =
        listOfNotNull(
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
    val cover = group.tracks.firstOrNull()?.path
    MenuSheet(cover, { menus.group = null }, header, buttons, listOf(MenuSection(goRows), MenuSection(lookRows)))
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
