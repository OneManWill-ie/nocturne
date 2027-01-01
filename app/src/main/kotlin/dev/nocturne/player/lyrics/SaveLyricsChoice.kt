@file:Suppress("MatchingDeclarationName") // saving lyrics from Now Playing

package dev.nocturne.player.lyrics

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
import dev.nocturne.player.library.MenuChoice
import dev.nocturne.player.library.Menus
import dev.nocturne.player.ui.Glyphs

/** Whether there is anything about [track]'s lyrics to save. */
@Composable
private fun rememberCanSave(track: TrackEntity): Boolean {
    val context = LocalContext.current.applicationContext
    val restore = rememberLyricSettings().restoreWords
    var can by remember(track.path) { mutableStateOf(false) }
    LaunchedEffect(track.path, LyricShelf.version, LyricDrafts.of(track.path), restore) {
        can = LyricSaver.pending(context, track) != null
    }
    return can
}

/** The menu row for saving [track]'s lyrics, while there is anything to save. */
@Composable
fun saveLyricsChoice(
    track: TrackEntity,
    menus: Menus,
): MenuChoice? {
    val can = rememberCanSave(track)
    val saveAs = rememberLyricSettings().saveAs
    val retimed = LyricDrafts.of(track.path)?.kind == DraftKind.Retimed
    if (!can) return null
    val detail = if (retimed) "Back where they came from" else whereTo(saveAs)
    return MenuChoice(Glyphs.Note, "Save lyrics", detail = detail) {
        menus.playing = null
        menus.savingLyrics = track
    }
}

/** The same as a button, for over the player while [track]'s lyrics are on screen. */
@Composable
fun SaveLyricsButton(
    track: TrackEntity,
    onSave: (TrackEntity) -> Unit,
) {
    val settings = rememberLyricSettings()
    if (!settings.shown || !settings.saveButton || !rememberCanSave(track)) return
    IconButton(onClick = { onSave(track) }) {
        Icon(Glyphs.Save, contentDescription = "Save lyrics")
    }
}

private fun whereTo(saveAs: LyricSaveAs): String =
    when (saveAs) {
        LyricSaveAs.File -> "As a file beside the song"
        LyricSaveAs.Tags -> "In the song's tags"
        LyricSaveAs.Ask -> "A file or the song's tags"
    }
