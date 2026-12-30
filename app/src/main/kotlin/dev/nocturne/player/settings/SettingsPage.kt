package dev.nocturne.player.settings

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.NameOrder
import dev.nocturne.playback.PlaybackStore
import dev.nocturne.playback.lastfm.LastFmStore
import dev.nocturne.player.DetailKind
import dev.nocturne.player.artists.ArtistLayout
import dev.nocturne.player.library.AlbumArtistLine
import dev.nocturne.player.library.BrowseFolders
import dev.nocturne.player.library.DiscTitles
import dev.nocturne.player.library.KeepFileDates
import dev.nocturne.player.library.LibraryActions
import dev.nocturne.player.library.LibraryState
import dev.nocturne.player.library.SearchFilters
import dev.nocturne.player.library.SongParts
import dev.nocturne.player.library.SortWords
import dev.nocturne.player.nowplaying.Titles
import dev.nocturne.player.playlists.SWIPE_REMOVE
import dev.nocturne.player.ui.Appearance
import dev.nocturne.player.ui.BackRow
import dev.nocturne.player.ui.FullRate
import dev.nocturne.player.ui.SWIPE_BACK
import dev.nocturne.player.ui.SectionTitle
import dev.nocturne.player.ui.TextTabs

private enum class SettingsTab(val title: String) {
    Library("Library"),
    Layout("Layout"),
    Playback("Playback"),
    More("More"),
}

/** Everything that is set once and left, a tab to each kind. */
@Composable
fun SettingsPage(
    state: LibraryState,
    actions: LibraryActions,
) {
    val tabs = SettingsTab.entries
    // Saved, so coming back from a page of its own lands on the same tab.
    val pager = rememberPagerState { tabs.size }
    Column(Modifier.fillMaxSize()) {
        BackRow(actions.navigator::back, "Settings")
        TextTabs(tabs.map { it.title }, pager)
        HorizontalPager(pager, Modifier.weight(1f), verticalAlignment = Alignment.Top) { index ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                when (tabs[index]) {
                    SettingsTab.Library -> LibrarySettings(state, actions)
                    SettingsTab.Layout -> LayoutSettings(actions)
                    SettingsTab.Playback -> PlaybackSettings(actions)
                    SettingsTab.More -> MoreSettings(actions)
                }
            }
        }
    }
}

@Composable
private fun LibrarySettings(
    state: LibraryState,
    actions: LibraryActions,
) {
    val idle = !state.isScanning
    Setting("Music folder", folderName(state.musicRoot), idle, actions.chooseFolder)
    val scanning = if (idle) "Read every file again" else "Scanning..."
    Setting("Full rescan", scanning, idle, actions.rescan)
    ScanSettings()
    val context = LocalContext.current
    SettingSwitch("Keep a file's old date after saving tags (sync may miss it)", KeepFileDates.on) {
        KeepFileDates.set(context, it)
    }
    val favorites = actions.playlists.favoritesKey?.substringAfterLast('/')?.substringBeforeLast('.')
    Setting("Favorites", favorites?.let { "The playlist $it" } ?: "Kept in Nocturne") {
        actions.navigator.open(DetailKind.Favorites, "")
    }
    Setting("Multiple artists", "What separates names in an artist tag") {
        actions.navigator.open(DetailKind.Artists, "")
    }
    Setting("Album versions", "Show Deluxe, Instrumental and the like as one album") {
        actions.navigator.open(DetailKind.AlbumVersions, "")
    }
}

@Composable
private fun PlaybackSettings(actions: LibraryActions) {
    Setting("Skipping and fades", "Previous, fades and the headset button") {
        actions.navigator.open(DetailKind.Playback, "")
    }
    Setting("Translated titles", "Original and translated titles from the songs' tags") {
        actions.navigator.open(DetailKind.Titles, "")
    }
    Setting("Title marks", "E, C and I after song titles") { actions.navigator.open(DetailKind.Marks, "") }
    Setting("Stars and button row", "Star ratings, and the row under the player") {
        actions.navigator.open(DetailKind.ButtonRow, "")
    }
    Setting("Play and skip buttons", "How they look, and what holding them does") {
        actions.navigator.open(DetailKind.NowPlayingButtons, "")
    }
    Setting("Sleep timer", "How it fades out") { actions.navigator.open(DetailKind.SleepFade, "") }
    FullDepthSwitch()
    OpenNextSwitch()
    Setting("Car and Bluetooth", "What happens when you get in") {
        actions.navigator.open(DetailKind.CarStart, "")
    }
    Setting("ReplayGain", "Loudness levelling and preamp") {
        actions.navigator.open(DetailKind.ReplayGain, "")
    }
    Setting("Lyrics", "Which to show, and their timing") { actions.navigator.open(DetailKind.Lyrics, "") }
    Setting("Play history", "Recently and most played") { actions.navigator.open(DetailKind.History, "") }
}

@Composable
private fun FullDepthSwitch() {
    val context = LocalContext.current
    val store = remember(context) { PlaybackStore(context) }
    var full by remember { mutableStateOf(store.load().fullDepth) }
    SettingSwitch("Keep 24-bit files in full (from the next start)", full) {
        full = it
        store.save(store.load().copy(fullDepth = it))
    }
}

@Composable
private fun OpenNextSwitch() {
    val context = LocalContext.current
    val store = remember(context) { PlaybackStore(context) }
    var opens by remember { mutableStateOf(store.load().opensNext) }
    SettingSwitch("Open the next song early (from the next start)", opens) {
        opens = it
        store.save(store.load().copy(opensNext = it))
    }
    SettingNote(
        "Skipping forward may be a touch quicker, but a song can then stick as it begins.",
        Modifier.padding(SettingSide, 0.dp),
    )
}

@Composable
private fun MoreSettings(actions: LibraryActions) {
    val context = LocalContext.current
    SectionTitle("Accounts")
    val lastFm = remember(context) { LastFmStore(context).load() }
    val scrobbling = lastFm.user?.let { "Connected as $it" } ?: "Not connected"
    Setting("Last.fm", scrobbling) { actions.navigator.open(DetailKind.LastFm, "") }
    SectionTitle("Backup")
    Setting("Export and import", "Your settings, to and from a file") {
        actions.navigator.open(DetailKind.Backup, "")
    }
    LogSettings()
}

@Composable
private fun LayoutSettings(actions: LibraryActions) {
    Setting("Appearance", "Accent colour, background, cover art, menus, queue") {
        actions.navigator.open(DetailKind.Appearance, "")
    }
    Setting("Library tabs", "Which show, and in what order") {
        actions.navigator.open(DetailKind.Tabs, "")
    }
    Setting("Artist page", "Albums, songs, and how many covers in a row") {
        actions.navigator.open(DetailKind.ArtistLayout, "")
    }
    Setting("Band members", "Who is in a group, from BANDMEMBERS tags") {
        actions.navigator.open(DetailKind.BandMembers, "")
    }
    Setting("Artist and playlist pictures", "Band logos, icons, and where they are saved") {
        actions.navigator.open(DetailKind.Logos, "")
    }
    Setting("Widgets", "How the home-screen cover widget looks") {
        actions.navigator.open(DetailKind.Widgets, "")
    }
    val context = LocalContext.current
    SettingSwitch("Open folders one level at a time", BrowseFolders.levels) { BrowseFolders.set(context, it) }
    SettingSwitch("Keep search's switched-off kinds for next time", SearchFilters.remembered) {
        SearchFilters.set(context, it)
    }
    SettingSwitch("Don't repeat the album artist under songs on an album page", AlbumArtistLine.hidden) {
        AlbumArtistLine.set(context, it)
    }
    SettingSwitch("Head an album's discs with their names, where tagged", DiscTitles.shown) {
        DiscTitles.set(context, it)
    }
    Setting("Songs in parts", "Group a long song's parts on album pages") {
        actions.navigator.open(DetailKind.SongParts, "")
    }
    for (word in NameOrder.words) {
        SettingSwitch("Ignore \"$word\" when sorting by name", word in SortWords.ignored) {
            SortWords.set(context, word, it)
            // The playlists are listed in the order they were read in.
            actions.playlists.reload()
        }
    }
    Setting("Notification and widgets", "Where tapping them takes you") {
        actions.navigator.open(DetailKind.Opening, "")
    }
    PreferenceSwitch("Swipe right to go back from a page", SWIPE_BACK)
    PreferenceSwitch("Swipe a song sideways to remove it from a playlist", SWIPE_REMOVE)
    PreferenceSwitch("Full refresh rate for moving lyrics and song changes", FullRate.KEY, default = true)
    SettingNote(
        "Some phones slow the screen down when it isn't being touched, which makes these look less smooth.",
        Modifier.padding(SettingSide, 0.dp),
    )
    ScrollingChoices()
}

@Composable
private fun PreferenceSwitch(
    title: String,
    key: String,
    default: Boolean = false,
) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    var on by remember { mutableStateOf(preferences.getBoolean(key, default)) }
    SettingSwitch(title, on) {
        on = it
        preferences.edit().putBoolean(key, it).apply()
    }
}

/** The path without the part every phone shares. */
private fun folderName(path: String): String = path.removePrefix("/storage/emulated/0").trim('/').ifEmpty { "All" }

@Composable
internal fun Setting(
    title: String,
    detail: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(Side, Gap),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val Side = 16.dp
private val Gap = 10.dp
