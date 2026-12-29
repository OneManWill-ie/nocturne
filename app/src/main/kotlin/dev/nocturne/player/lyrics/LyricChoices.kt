package dev.nocturne.player.lyrics

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.lyrics.HeldLyrics
import dev.nocturne.library.lyrics.LyricSync
import dev.nocturne.library.lyrics.parseLyrics
import dev.nocturne.library.lyrics.shownLyrics
import dev.nocturne.library.lyrics.uncensor
import dev.nocturne.player.library.MenuChoice
import dev.nocturne.player.library.Menus
import dev.nocturne.player.ui.Glyphs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Paths

/** Now Playing's menu rows about [track]'s lyrics. */
@Composable
fun lyricChoices(
    track: TrackEntity,
    menus: Menus,
): List<MenuChoice> {
    val context = LocalContext.current.applicationContext
    val settings = rememberLyricSettings()
    var own by remember(track.path) { mutableStateOf<HeldLyrics?>(null) }
    LaunchedEffect(track.path, settings.preference, LyricShelf.version) {
        own = withContext(Dispatchers.IO) { shownLyrics(Paths.get(track.path), settings.preference) }
    }
    val search =
        MenuChoice(Glyphs.Search, "Search lyrics online") {
            menus.playing = null
            search(context, track)
        }
    // With something already on trial, its own controls are under the lyrics.
    val held = own?.takeIf { LyricDrafts.of(track.path) == null }
    val timed = held?.takeIf { parseLyrics(it.text)?.sync != LyricSync.None }
    val censored =
        held?.takeIf { settings.restoreWords && uncensor(it.text, settings.swearList()).restored.isNotEmpty() }
    return listOfNotNull(
        search,
        timed?.let {
            MenuChoice(Glyphs.Note, "Adjust lyric timing") {
                menus.playing = null
                retime(context, track, it)
            }
        },
        censored?.let {
            MenuChoice(Glyphs.Note, "Put censored words back") {
                menus.playing = null
                retime(context, track, it)
                menus.savingLyrics = track
            }
        },
        saveLyricsChoice(track, menus),
    )
}

private fun search(
    context: Context,
    track: TrackEntity,
) {
    val length = track.durationMs
    if (length == null) {
        Toast.makeText(context, "This song's length isn't known, so lyrics can't be matched", Toast.LENGTH_LONG).show()
    } else {
        LyricSearch.search(context, track, length)
    }
}

/** Puts the song's own lyrics on trial, to be changed and saved where they were. */
private fun retime(
    context: Context,
    track: TrackEntity,
    held: HeldLyrics,
) {
    val store = LyricStore(context)
    store.save(store.load().copy(shown = true))
    LyricDrafts.put(track.path, LyricDraft(DraftKind.Retimed, listOf(held.text), place = held.place))
}
