package dev.nocturne.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.nocturne.playback.lastfm.SongTag
import dev.nocturne.playback.lastfm.TagChoice

/** Which of a song's tags Last.fm is given as its artist, track and album. */
@Composable
fun LastFmTags(
    choice: TagChoice,
    onChange: (TagChoice) -> Unit,
) {
    val tags: List<SongTag?> = SongTag.entries
    SectionTitle("Send as artist")
    TagChips(tags, choice.artist) { picked -> picked?.let { onChange(choice.copy(artist = it)) } }
    SectionTitle("Send as track")
    TagChips(tags, choice.title) { picked -> picked?.let { onChange(choice.copy(title = it)) } }
    SectionTitle("Send as album")
    TagChips(tags + null, choice.album) { onChange(choice.copy(album = it)) }
    SettingNote(
        "Each picks which tag from your file is sent. A song without the chosen artist or track tag " +
            "sends its usual one. Changes apply from the next song.",
        Modifier.padding(SettingSide, 6.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagChips(
    options: List<SongTag?>,
    chosen: SongTag?,
    onPick: (SongTag?) -> Unit,
) {
    FlowRow(Modifier.padding(horizontal = SettingSide), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { tag ->
            FilterChip(
                selected = tag == chosen,
                onClick = { onPick(tag) },
                label = { Text(label(tag)) },
                colors = chosenChipColors(),
            )
        }
    }
}

private fun label(tag: SongTag?): String =
    when (tag) {
        SongTag.Title -> "Title"
        SongTag.Artist -> "Artist"
        SongTag.AlbumArtist -> "Album artist"
        SongTag.Album -> "Album"
        null -> "Nothing"
    }
