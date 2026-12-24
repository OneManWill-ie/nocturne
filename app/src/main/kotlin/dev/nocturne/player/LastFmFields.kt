package dev.nocturne.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.playback.lastfm.LastFmAccount
import dev.nocturne.playback.lastfm.SongTagReader
import dev.nocturne.playback.lastfm.TagFormats
import dev.nocturne.playback.lastfm.listenOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What is written into each thing Last.fm is told, as free text with %tags% in it. */
@Composable
fun LastFmFields(
    account: LastFmAccount,
    save: (LastFmAccount) -> Unit,
) {
    val formats = account.formats
    val change = { next: TagFormats -> save(account.copy(formats = next)) }
    val note = Modifier.padding(SettingSide, 6.dp)
    SectionTitle("What is sent")
    SettingNote(
        "%name% is any tag in the file: %composer%, %year%, %rating% (your stars) and so on. " +
            "[Square brackets] are dropped when the tags inside are empty.",
        note,
    )
    FormatField("Artist", formats.artist, TagFormats.ARTIST) { change(formats.copy(artist = it)) }
    FormatField("Album artist", formats.albumArtist) { change(formats.copy(albumArtist = it)) }
    FormatField("Album", formats.album) { change(formats.copy(album = it)) }
    FormatField("Title", formats.title, TagFormats.TITLE) { change(formats.copy(title = it)) }
    FormatField("MusicBrainz track id", formats.mbid) { change(formats.copy(mbid = it)) }
    FormatField("Skip when this is non-empty", formats.skip, presets = skipPresets) {
        change(formats.copy(skip = it))
    }
    SettingNote("To skip only some values, use %tag=value%, such as %genre=podcast% or %rating=1%.", note)
    Preview(account)
    SettingSwitch("Of several artists, send only the first", account.firstArtistOnly) {
        save(account.copy(firstArtistOnly = it))
    }
    TextButton(onClick = { change(TagFormats()) }) { Text("Reset to the usual") }
}

/** One format, typed freely or picked from the common ones. */
@Composable
private fun FormatField(
    label: String,
    value: String,
    usual: String = "",
    presets: List<Pair<String, String>> = tagPresets,
    onChange: (String) -> Unit,
) {
    var choosing by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text(usual) },
        singleLine = true,
        // A keyboard that "corrects" tag names breaks them.
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        trailingIcon = {
            Box {
                TextButton(onClick = { choosing = true }) { Text("Presets") }
                DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                    presets.forEach { (name, format) ->
                        DropdownMenuItem(
                            text = { Text(name) },
                            onClick = {
                                choosing = false
                                onChange(format)
                            },
                        )
                    }
                }
            }
        },
        modifier = Modifier.fillMaxWidth().padding(SettingSide, 4.dp),
    )
}

/** What the formats make of the song that is on, so they can be tried out. */
@Composable
private fun Preview(account: LastFmAccount) {
    val context = LocalContext.current
    val playing = LocalCover.current ?: return
    var tags by remember(playing) { mutableStateOf<Map<String, List<String>>?>(null) }
    LaunchedEffect(playing) {
        tags = withContext(Dispatchers.IO) { SongTagReader(context).read(playing, emptyMap()) }
    }
    val read = tags ?: return
    val sent = listenOf(read, account.formats, account.firstArtistOnly)
    val lines =
        if (sent == null) {
            "Not sent: it is skipped, or has no artist or title."
        } else {
            listOfNotNull(
                "Artist: ${sent.artist}",
                sent.albumArtist?.let { "Album artist: $it" },
                sent.album?.let { "Album: $it" },
                "Title: ${sent.title}",
                sent.mbid?.let { "MusicBrainz: $it" },
            ).joinToString("\n")
        }
    SectionTitle("For the song that's on")
    Text(lines, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(SettingSide, 4.dp))
}

private val tagPresets =
    listOf(
        "Artist" to "%artist%",
        "Album artist" to "%albumartist%",
        "Album" to "%album%",
        "Title" to "%title%",
        "Title with your rating" to "%title%[ (%rating% stars)]",
        "Composer" to "%composer%",
        "Genre" to "%genre%",
        "Year" to "%year%",
        "Rating" to "%rating%",
        "MusicBrainz track id" to "%musicbrainz_trackid%",
        "File name" to "%filename%",
        "Nothing" to "",
    )

private val skipPresets =
    listOf(
        "Never skip" to "",
        "Songs rated 1 star" to "%rating=1%",
        "Podcasts" to "%genre=podcast%",
        "Audiobooks" to "%genre=audiobook%",
        "Songs with a skipscrobble tag" to "%skipscrobble%",
    )
