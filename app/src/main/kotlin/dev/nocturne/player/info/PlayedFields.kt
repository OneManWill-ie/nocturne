package dev.nocturne.player.info

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.PlayEntity
import dev.nocturne.player.ui.Glyphs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** How often and when last, with a button to start the count again. */
@Composable
fun PlayedFields(path: String) {
    val context = LocalContext.current
    val dao = remember(context) { LibraryDatabase.getInstance(context).plays() }
    val scope = rememberCoroutineScope()
    var play by remember(path) { mutableStateOf<PlayEntity?>(null) }
    var asking by remember { mutableStateOf(false) }
    LaunchedEffect(path) { play = withContext(Dispatchers.IO) { dao.byPath(path) } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val last = play?.let { DateFormat.getDateInstance().format(Date(it.lastPlayedMs)) }
        Field("Times played", "${play?.count ?: 0}", Modifier.weight(1f))
        Field("Last played", last, Modifier.weight(1f))
        IconButton(onClick = { asking = true }, enabled = play != null) {
            Icon(Glyphs.Close, contentDescription = "Start the count again")
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            text = { Text("Forget how often this song has been played, and when?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        asking = false
                        scope.launch {
                            withContext(Dispatchers.IO) { dao.forget(path) }
                            play = null
                        }
                    },
                ) { Text("Forget") }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Keep") } },
        )
    }
}
