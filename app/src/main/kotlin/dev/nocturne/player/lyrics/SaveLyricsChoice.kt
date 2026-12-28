@file:Suppress("MatchingDeclarationName") // saving lyrics from Now Playing

package dev.nocturne.player.lyrics

import android.content.Context
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.library.ActionDialog
import dev.nocturne.player.library.MenuAction
import dev.nocturne.player.library.MenuChoice
import dev.nocturne.player.library.Menus
import dev.nocturne.player.library.RatingSaver
import dev.nocturne.player.ui.Glyphs
import kotlinx.coroutines.launch

/** Whether [path] has looked-up lyrics that are still only Nocturne's. */
@Composable
private fun rememberCanSave(path: String): Boolean {
    val context = LocalContext.current.applicationContext
    var can by remember(path) { mutableStateOf(false) }
    LaunchedEffect(path, LyricShelf.version) { can = LyricSaver.canSave(context, path) }
    return can
}

/** The menu row for saving [track]'s looked-up lyrics, while there are any to save. */
@Composable
fun saveLyricsChoice(
    track: TrackEntity,
    menus: Menus,
): MenuChoice? {
    val context = LocalContext.current.applicationContext
    val can = rememberCanSave(track.path)
    val saveAs = rememberLyricSettings().saveAs
    if (!can) return null
    return MenuChoice(Glyphs.Note, "Save lyrics", detail = whereTo(saveAs)) {
        menus.playing = null
        saveAsChosen(context, track, saveAs) { menus.savingLyrics = track }
    }
}

/**
 * The same as a button, for over the player while [track]'s lyrics are on
 * screen. [onAsk] is for "ask each time".
 */
@Composable
fun SaveLyricsButton(
    track: TrackEntity,
    onAsk: (TrackEntity) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val settings = rememberLyricSettings()
    if (!settings.shown || !settings.saveButton || !rememberCanSave(track.path)) return
    IconButton(onClick = { saveAsChosen(context, track, settings.saveAs) { onAsk(track) } }) {
        Icon(Glyphs.Save, contentDescription = "Save lyrics")
    }
}

private fun saveAsChosen(
    context: Context,
    track: TrackEntity,
    saveAs: LyricSaveAs,
    ask: () -> Unit,
) {
    if (saveAs == LyricSaveAs.Ask) ask() else save(context, track, toTags = saveAs == LyricSaveAs.Tags)
}

/** For "ask each time": the file beside the song, or its tags. */
@Composable
fun SaveLyricsDialog(menus: Menus) {
    val track = menus.savingLyrics ?: return
    val context = LocalContext.current.applicationContext
    ActionDialog(
        title = "Save lyrics",
        actions =
            listOf(
                MenuAction("As a file beside the song") { save(context, track, toTags = false) },
                MenuAction("In the song's tags") { save(context, track, toTags = true) },
            ),
        onDismiss = { menus.savingLyrics = null },
    )
}

private fun save(
    context: Context,
    track: TrackEntity,
    toTags: Boolean,
) {
    // Outlives the menu it was chosen from.
    RatingSaver.scope.launch { LyricSaver.save(context, track, toTags) }
}

private fun whereTo(saveAs: LyricSaveAs): String =
    when (saveAs) {
        LyricSaveAs.File -> "As a file beside the song"
        LyricSaveAs.Tags -> "In the song's tags"
        LyricSaveAs.Ask -> "A file or the song's tags"
    }
