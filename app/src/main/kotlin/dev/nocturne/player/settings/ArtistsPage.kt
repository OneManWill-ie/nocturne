package dev.nocturne.player.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.ArtistSeparators
import dev.nocturne.library.browse.FEATURING
import dev.nocturne.player.nowplaying.shownArtistMark
import dev.nocturne.player.ui.SectionTitle

private val Usual = listOf("/", ",", "&", FEATURING)
private val Marks = listOf(", ", " & ", " / ", "; ")

/** Which marks come between two names in one artist tag. */
@Composable
fun ArtistsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { ArtistSeparators(context) }
    var chosen by remember { mutableStateOf(store.load()) }
    val save = { next: Set<String> ->
        chosen = next
        store.save(next)
    }
    SettingsColumn("Multiple artists", onBack) {
        SettingNote(
            "Some files name several artists in one tag, such as \"Alex; Sam\" or \"Alex / Sam\". Tick the " +
                "marks your files put between names, and each artist is listed on their own.",
            Modifier.padding(SettingSide, Space),
        )
        SettingNote(
            "Only tick a mark if it isn't part of a name you have: ticking & would split a name " +
                "like \"Bright & Early\" in two.",
            Modifier.padding(SettingSide, Space),
        )
        SectionTitle("Split names at")
        AlwaysRow("Semicolon  ;", "Always split here, as are artist tags repeated in a file")
        for (mark in Usual + (chosen - Usual.toSet()).sorted()) {
            MarkRow(mark, mark in chosen) { on -> save(if (on) chosen + mark else chosen - mark) }
        }
        OwnMark { save(chosen + it) }
        SectionTitle("Show several artists as")
        PageChoices(Marks, shownArtistMark, { "Ed${it}Sam" }) {
            store.saveMark(it)
            shownArtistMark = it
        }
        SettingNote(
            "The notification picks this up from the next song you queue.",
            Modifier.padding(SettingSide, Space),
        )
    }
}

@Composable
private fun MarkRow(
    mark: String,
    ticked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().toggleable(ticked, onValueChange = onChange).padding(SettingSide, Space),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = ticked, onCheckedChange = null)
        Text(nameOf(mark), style = MaterialTheme.typography.bodyLarge)
    }
}

/** A mark that is split at whatever is chosen, shown so that it isn't a surprise. */
@Composable
private fun AlwaysRow(
    name: String,
    detail: String,
) {
    Row(
        Modifier.fillMaxWidth().padding(SettingSide, Space),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = true, onCheckedChange = null, enabled = false)
        Column {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            SettingNote(detail)
        }
    }
}

private fun nameOf(mark: String): String =
    when (mark) {
        "/" -> "Slash  /"
        "," -> "Comma  ,"
        "&" -> "Ampersand  &"
        FEATURING -> "feat.  ft.  featuring"
        else -> mark
    }

/** Unticking one of the user's own takes it off the list. */
@Composable
private fun OwnMark(onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Row(
        Modifier.fillMaxWidth().padding(SettingSide, Space),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Your own, such as x or +") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            enabled = text.isNotBlank(),
            onClick = {
                onAdd(text.trim())
                text = ""
            },
        ) { Text("Add") }
    }
}

private val Space = 8.dp
