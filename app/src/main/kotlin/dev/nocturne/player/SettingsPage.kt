package dev.nocturne.player

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.NameOrder
import dev.nocturne.playback.lastfm.LastFmStore

/** Everything that is set once and left. */
@Composable
fun SettingsPage(
    state: LibraryState,
    actions: LibraryActions,
) {
    val idle = !state.isScanning
    Column(Modifier.fillMaxSize()) {
        BackRow(actions.navigator::back, "Settings")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SectionTitle("Library")
            Setting("Music folder", folderName(state.musicRoot), idle, actions.chooseFolder)
            val scanning = if (idle) "Read every file again" else "Scanning..."
            Setting("Full rescan", scanning, idle, actions.rescan)
            val context = LocalContext.current
            val autoFind = remember(context) { AutoFind(context) }
            var finds by remember { mutableStateOf(autoFind.on) }
            SettingSwitch("Find new and removed songs automatically", finds) {
                finds = it
                autoFind.on = it
            }
            val favorites = actions.playlists.favoritesKey?.substringAfterLast('/')?.substringBeforeLast('.')
            Setting("Favorites", favorites?.let { "The playlist $it" } ?: "Kept in Nocturne") {
                actions.navigator.open(DetailKind.Favorites, "")
            }
            Setting("Multiple artists", "What separates names in an artist tag") {
                actions.navigator.open(DetailKind.Artists, "")
            }
            LayoutSettings(actions)
            SectionTitle("Playback")
            Setting("Skipping and fades", "Previous, fades and the headset button") {
                actions.navigator.open(DetailKind.Playback, "")
            }
            Setting("Translated titles", "A second title beside the song's, from its tags") {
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
            Setting("ReplayGain", "Loudness levelling and preamp") {
                actions.navigator.open(DetailKind.ReplayGain, "")
            }
            Setting("Lyrics", "Which to show, and their timing") { actions.navigator.open(DetailKind.Lyrics, "") }
            Setting("Play history", "Recently and most played") { actions.navigator.open(DetailKind.History, "") }
            SectionTitle("Accounts")
            val lastFm = remember(context) { LastFmStore(context).load() }
            val scrobbling = lastFm.user?.let { "Connected as $it" } ?: "Not connected"
            Setting("Last.fm", scrobbling) { actions.navigator.open(DetailKind.LastFm, "") }
            SectionTitle("Backup")
            Setting("Export and import", "Your settings, to and from a file") {
                actions.navigator.open(DetailKind.Backup, "")
            }
        }
    }
}

/** Where things are and how they look. */
@Composable
private fun LayoutSettings(actions: LibraryActions) {
    SectionTitle("Layout")
    Setting("Appearance", "Accent colour, background, cover art, menus, queue") {
        actions.navigator.open(DetailKind.Appearance, "")
    }
    Setting("Library tabs", "Which show, and in what order") {
        actions.navigator.open(DetailKind.Tabs, "")
    }
    Setting("Artist page", "Albums, songs, and how many covers in a row") {
        actions.navigator.open(DetailKind.ArtistLayout, "")
    }
    Setting("Band logos", "A logo in place of an artist's name, where there is one") {
        actions.navigator.open(DetailKind.Logos, "")
    }
    Setting("Widgets", "How the home-screen cover widget looks") {
        actions.navigator.open(DetailKind.Widgets, "")
    }
    val context = LocalContext.current
    SettingSwitch("Open folders one level at a time", BrowseFolders.levels) { BrowseFolders.set(context, it) }
    for (word in NameOrder.words) {
        SettingSwitch("Ignore \"$word\" when sorting by name", word in SortWords.ignored) {
            SortWords.set(context, word, it)
            // The playlists are listed in the order they were read in.
            actions.playlists.reload()
        }
    }
    PreferenceSwitch("Open Now Playing from the notification and widget", TAP_OPENS_PLAYER, usual = true)
    PreferenceSwitch("Swipe right to go back from a page", SWIPE_BACK)
    PreferenceSwitch("Swipe a song sideways to remove it from a playlist", SWIPE_REMOVE)
}

@Composable
private fun PreferenceSwitch(
    title: String,
    key: String,
    usual: Boolean = false,
) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    var on by remember { mutableStateOf(preferences.getBoolean(key, usual)) }
    SettingSwitch(title, on) {
        on = it
        preferences.edit().putBoolean(key, it).apply()
    }
}

/** Whether coming in from the notification or the widget brings Now Playing up. */
const val TAP_OPENS_PLAYER = "tap_opens_player"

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
