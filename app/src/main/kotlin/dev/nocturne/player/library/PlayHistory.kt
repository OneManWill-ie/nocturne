package dev.nocturne.player.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.browse.Catalog
import dev.nocturne.library.browse.playLists
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.PlayEntity
import dev.nocturne.playback.history.PlayHistoryChoices
import dev.nocturne.playback.history.PlayHistoryStore

/** What has been played, and how it is to be listed. */
data class PlayHistory(
    val plays: List<PlayEntity>,
    val choices: PlayHistoryChoices,
)

@Composable
fun rememberPlayHistory(): PlayHistory {
    val context = LocalContext.current.applicationContext
    val dao = remember(context) { LibraryDatabase.getInstance(context).plays() }
    val plays by remember(dao) { dao.observeAll() }.collectAsState(emptyList())
    val store = remember(context) { PlayHistoryStore(context) }
    var choices by remember { mutableStateOf(store.load()) }
    DisposableEffect(store) {
        val unwatch = store.watch { choices = it }
        onDispose { unwatch() }
    }
    return remember(plays, choices) { PlayHistory(plays, choices) }
}

/** The history's lists go ahead of the others Nocturne makes. */
fun Catalog.withPlays(history: PlayHistory): Catalog {
    val lists = playLists(tracks, history.plays, history.choices.lists)
    return copy(smart = lists + smart)
}
