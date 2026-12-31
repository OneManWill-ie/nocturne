package dev.nocturne.player

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.media3.session.MediaController
import dev.nocturne.library.browse.Catalog
import dev.nocturne.library.browse.buildCatalog
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.art.Backdrop
import dev.nocturne.player.art.LocalCover
import dev.nocturne.player.files.ScanCard
import dev.nocturne.player.info.MenusAndInfo
import dev.nocturne.player.library.AlbumVersions
import dev.nocturne.player.library.AppLibrary
import dev.nocturne.player.library.BandChoices
import dev.nocturne.player.library.LibraryActions
import dev.nocturne.player.library.LibraryScan
import dev.nocturne.player.library.LibraryScreen
import dev.nocturne.player.library.LibraryState
import dev.nocturne.player.library.MarkedLibrary
import dev.nocturne.player.library.Menus
import dev.nocturne.player.library.SortWords
import dev.nocturne.player.library.rememberMarkedLibrary
import dev.nocturne.player.library.rememberPlayHistory
import dev.nocturne.player.library.withPlays
import dev.nocturne.player.logos.LocalMusicRoot
import dev.nocturne.player.lyrics.LyricAutoFind
import dev.nocturne.player.nowplaying.MiniPlayer
import dev.nocturne.player.nowplaying.NowPlaying
import dev.nocturne.player.nowplaying.NowPlayingScreen
import dev.nocturne.player.nowplaying.rememberNowPlaying
import dev.nocturne.player.queue.QueueScreen
import dev.nocturne.player.ui.CoverAccent
import dev.nocturne.player.ui.LocalAppearance
import dev.nocturne.player.ui.LocalSelection
import dev.nocturne.player.ui.Selection
import dev.nocturne.player.ui.SelectionBar
import dev.nocturne.player.ui.Sheet
import dev.nocturne.player.ui.SheetState
import dev.nocturne.player.ui.menu.menuBlur
import dev.nocturne.player.ui.playerDrag
import dev.nocturne.player.ui.rememberSheetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Library with the mini-player under it; Now Playing and the queue slide over. */
@Composable
fun NocturneApp(
    controller: MediaController?,
    tracks: List<TrackEntity>,
    library: AppLibrary,
    opening: OpenRequest,
) {
    val nowPlaying = rememberNowPlaying(controller)
    val playerSheet = rememberSheetState()
    val queueSheet = rememberSheetState()
    val player = controller?.takeIf { nowPlaying.hasQueue }
    val navigator = rememberNavigator()
    ShowPageOnRequest(opening, navigator, playerSheet, queueSheet)
    val context = LocalContext.current.applicationContext
    val (menus, selection) = remember { Menus() to Selection() }
    val shelf = library.playlists
    val marked = rememberMarkedLibrary(shelf, tracks)
    val byId = remember(marked.tracks) { marked.tracks.associateBy { it.id.toString() } }
    val catalog = rememberCatalog(marked, library.musicRoot)
    // Held on to, so the library is only redrawn when what it shows has changed.
    val actions =
        remember(controller, navigator) {
            val announce = { text: String -> Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
            LibraryActions(
                controller,
                library.scan.rescan,
                library.chooseFolder,
                library.track,
                navigator,
                shelf,
                library.pictures,
                announce,
            ) { playerSheet.show(true) }
        }
    val libraryState = rememberLibraryState(catalog, nowPlaying.mediaId, library)
    LyricAutoFind(controller, byId[nowPlaying.mediaId], nowPlaying.isPlaying)
    val covered = player != null && (playerSheet.isOpen || queueSheet.isOpen)
    CompositionLocalProvider(
        LocalCover provides byId[nowPlaying.mediaId]?.path,
        LocalSelection provides selection,
        LocalCovered provides covered,
        LocalMusicRoot provides library.musicRoot,
    ) {
        CoverAccent(byId[nowPlaying.mediaId]?.path) {
            Box(
                modifier =
                    Modifier.menuBlur().onSizeChanged {
                        playerSheet.heightPx = it.height.toFloat()
                        queueSheet.heightPx = it.height.toFloat()
                    },
            ) {
                Backdrop(behindPages = true)
                LibraryAndBar(libraryState, actions, menus, selection, player != null, library.scan) {
                    if (player != null) MiniPlayer(player, nowPlaying, byId, playerSheet)
                }
                if (player != null) {
                    PlayerSheets(player, nowPlaying, byId, catalog, actions, menus, playerSheet, queueSheet)
                }
            }
            if (libraryState != null) {
                MenusAndInfo(menus, actions, libraryState, player, byId) { uncover(playerSheet, queueSheet) }
            }
        }
    }
    BackSteps(selection, playerSheet, queueSheet, player != null)
}

/** What the pages draw from, rebuilt only when some of it changes. */
@Composable
private fun rememberLibraryState(
    catalog: Catalog?,
    currentId: String?,
    library: AppLibrary,
): LibraryState? {
    val scanning = library.scan.isScanning
    val playlists = library.playlists.playlists
    return remember(catalog, currentId, scanning, playlists) {
        catalog?.let { LibraryState(it, currentId, scanning, library.musicRoot, playlists) }
    }
}

/** The library sorted into its pages; null until first built, so "no music" never flashes up. */
@Composable
private fun rememberCatalog(
    marked: MarkedLibrary,
    musicRoot: String,
): Catalog? {
    var catalog by remember { mutableStateOf<Catalog?>(null) }
    val history = rememberPlayHistory()
    val stars = LocalAppearance.current.stars
    val versions = AlbumVersions.settings
    // Only what changes the catalogue, so ticking who is listed doesn't build it again.
    val bandInfo = BandChoices.settings.info()
    LaunchedEffect(marked, musicRoot, history, stars, SortWords.ignored, versions, bandInfo) {
        catalog =
            withContext(Dispatchers.Default) {
                val built =
                    buildCatalog(marked.tracks, musicRoot, marked.favoriteOrder, versions.grouping(), bandInfo)
                built.copy(smart = built.smart.filter { stars || !it.key.startsWith(RATED) }).withPlays(history)
            }
    }
    return catalog
}

private const val RATED = "rated:"

/** Whether Now Playing or the queue hides the library, which then leaves Back alone. */
val LocalCovered = compositionLocalOf { false }

/** What Back undoes here. The handler declared last wins, so the queue closes first. */
@Composable
private fun BackSteps(
    selection: Selection,
    playerSheet: SheetState,
    queueSheet: SheetState,
    hasPlayer: Boolean,
) {
    BackHandler(enabled = selection.isActive) { selection.clear() }
    BackHandler(enabled = hasPlayer && playerSheet.isOpen) { playerSheet.show(false) }
    BackHandler(enabled = hasPlayer && queueSheet.isOpen) { queueSheet.show(false) }
}

/** The library with the mini-player, or the selection's actions, under it. */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("LongParameterList") // the library and what goes under it
@Composable
private fun LibraryAndBar(
    state: LibraryState?,
    actions: LibraryActions,
    menus: Menus,
    selection: Selection,
    hasMiniPlayer: Boolean,
    scan: LibraryScan,
    miniPlayer: @Composable () -> Unit,
) {
    Column {
        // The bar underneath goes while typing, to leave the keyboard the room.
        val hasBar = hasMiniPlayer || selection.isActive
        val barred = !WindowInsets.isImeVisible && (hasBar || scan.status != null)
        if (state != null) {
            // With a bar below, the navigation bar's space is the bar's to leave.
            val above =
                if (barred) {
                    Modifier.consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                } else {
                    Modifier
                }
            LibraryScreen(state, actions, menus, Modifier.weight(1f).then(above))
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (barred) {
            scan.status?.let { ScanCard(it, scan.dismiss, atBottom = !hasBar) }
            if (selection.isActive) {
                SelectionBar(selection, actions, menus)
            } else if (hasMiniPlayer) {
                miniPlayer()
            }
        }
    }
}

/** Now Playing and the queue over it. */

@Suppress("LongParameterList") // what both sheets show and do
@Composable
private fun PlayerSheets(
    player: MediaController,
    nowPlaying: NowPlaying,
    byId: Map<String, TrackEntity>,
    catalog: Catalog?,
    actions: LibraryActions,
    menus: Menus,
    playerSheet: SheetState,
    queueSheet: SheetState,
) {
    Sheet(playerSheet, Modifier.playerDrag(playerSheet, queueSheet)) {
        NowPlayingScreen(
            player,
            nowPlaying,
            byId,
            actions.track,
            onClose = { playerSheet.show(false) },
            onShowQueue = { queueSheet.show(true) },
            onArtist = { track -> menus.goToArtist(track, actions) { uncover(playerSheet, queueSheet) } },
            onInfo = { menus.info = it },
            onAlbum = {
                actions.openAlbum(it)
                uncover(playerSheet, queueSheet)
            },
            onMenu = { menus.track(it) },
            onMore = { menus.playing = it },
            onAskSave = { menus.savingLyrics = it },
            albums = catalog?.albums.orEmpty(),
        )
    }
    // The empty pointerInput stops touches reaching Now Playing underneath.
    Sheet(queueSheet, Modifier.pointerInput(Unit) {}) {
        QueueScreen(player, nowPlaying, byId, queueSheet, actions.playlists)
    }
}

/** For going to a page from Now Playing: both sheets get out of the way. */
private fun uncover(
    playerSheet: SheetState,
    queueSheet: SheetState,
) {
    playerSheet.show(false)
    queueSheet.show(false)
}

/** The notification or a widget was tapped, and a page is set for it: go there. */
@Composable
private fun ShowPageOnRequest(
    request: OpenRequest,
    navigator: Navigator,
    player: SheetState,
    queue: SheetState,
) {
    LaunchedEffect(request) {
        if (request.number == 0) return@LaunchedEffect
        when (request.page) {
            Landing.LeftOff -> Unit
            Landing.NowPlaying -> {
                queue.show(false)
                player.show(true)
            }
            Landing.Queue -> {
                player.show(true)
                queue.show(true)
            }
            Landing.Library -> {
                navigator.home()
                uncover(player, queue)
            }
        }
    }
}
