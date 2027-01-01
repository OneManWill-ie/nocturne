package dev.nocturne.player.files

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.nocturne.player.ui.menu.PopAnswer
import dev.nocturne.player.ui.menu.PopupDialog

/** Explains the one permission the app needs to change files, before asking for it. */
@Composable
fun WriteAccessDialog(
    reason: String,
    onAllow: () -> Unit,
    onDecline: () -> Unit,
    declineLabel: String,
) {
    PopupDialog(
        title = "Let Nocturne change files?",
        onDismiss = onDecline,
        answers = listOf(PopAnswer(declineLabel, run = onDecline), PopAnswer("Allow…", run = onAllow)),
    ) { Text("$reason Android calls this \"All files access\".") }
}
