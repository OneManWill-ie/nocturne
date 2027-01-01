package dev.nocturne.player.playlists

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import dev.nocturne.player.ui.menu.PopAnswer
import dev.nocturne.player.ui.menu.PopupDialog

/** Reads the playlist files as whatever shows them opens. */
@Composable
fun ReadPlaylists(shelf: PlaylistShelf) {
    LaunchedEffect(Unit) { shelf.reload() }
}

/** Asks for a playlist's name. */
@Composable
fun NameDialog(
    title: String,
    confirm: String,
    initial: String,
    onDismiss: () -> Unit,
    onName: (String) -> Unit,
) {
    // An old name starts selected, so typing replaces it.
    var name by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    PopupDialog(
        title = title,
        onDismiss = onDismiss,
        answers =
            listOf(
                PopAnswer("Cancel", run = onDismiss),
                PopAnswer(confirm, enabled = name.text.isNotBlank()) {
                    onName(name.text)
                    onDismiss()
                },
            ),
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            singleLine = true,
            label = { Text("Name") },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}
