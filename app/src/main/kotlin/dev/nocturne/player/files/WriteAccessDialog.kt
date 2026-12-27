package dev.nocturne.player.files

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** Explains the one permission the app needs to change files, before asking for it. */
@Composable
fun WriteAccessDialog(
    reason: String,
    onAllow: () -> Unit,
    onDecline: () -> Unit,
    declineLabel: String,
) {
    AlertDialog(
        onDismissRequest = onDecline,
        title = { Text("Let Nocturne change files?") },
        text = { Text("$reason Android calls this \"All files access\".") },
        confirmButton = { TextButton(onClick = onAllow) { Text("Allow…") } },
        dismissButton = { TextButton(onClick = onDecline) { Text(declineLabel) } },
    )
}
