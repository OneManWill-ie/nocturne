package dev.nocturne.player.settings

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.playback.widget.redrawWidgets
import dev.nocturne.player.ui.SectionTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Settings out to a file and back in, for a new phone or after a reinstall. */
@Composable
fun BackupPage(
    musicRoot: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var withKeys by rememberSaveable { mutableStateOf(false) }

    val save =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val text = SettingsBackup.export(context, musicRoot, withKeys)
                val saved = withContext(Dispatchers.IO) { write(context, uri, text) }
                say(context, if (saved) "Settings saved" else "Couldn't save the file")
            }
        }
    val load =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val incoming = withContext(Dispatchers.IO) { read(context, uri)?.let { readSettings(it, musicRoot) } }
                if (incoming == null) {
                    say(context, "That isn't a Nocturne settings file")
                } else {
                    SettingsBackup.apply(context, incoming)
                    withContext(Dispatchers.IO) { redrawWidgets(context.applicationContext) }
                    say(context, "Settings imported")
                    // Starts the screen again, so everything reads its settings anew.
                    (context as? Activity)?.recreate()
                }
            }
        }

    SettingsColumn("Export and import", onBack) {
        SectionTitle("Export")
        SettingSwitch("Include API keys", withKeys) { withKeys = it }
        SettingNote(
            "Your Last.fm key and secret, and your TheAudioDB and fanart.tv keys. Anyone with the file can read them.",
            Modifier.padding(SettingSide, 0.dp),
        )
        Setting("Export settings", "Save them to a file") { save.launch("nocturne-settings.json") }
        SectionTitle("Import")
        // Some file apps don't know a .json file for what it is, so any can be picked.
        Setting("Import settings", "Replace these with the ones in a file") { load.launch(arrayOf("*/*")) }
        SettingNote(
            "Not included: the music folder, the Last.fm sign-in, play history, ratings, " +
                "the queue, and logos and pictures you chose in the app.",
            Modifier.padding(SettingSide, 0.dp),
        )
    }
}

private fun write(
    context: Context,
    uri: Uri,
    text: String,
): Boolean =
    runCatching {
        // "wt" so that saving over an older, longer file leaves none of it behind.
        context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
    }.isSuccess

/** The file's text; null if it can't be read or is far too big to be settings. */
private fun read(
    context: Context,
    uri: Uri,
): String? =
    runCatching {
        context.contentResolver.openInputStream(uri)!!.reader().use { reader ->
            val room = CharArray(MOST_CHARS)
            var filled = 0
            while (filled < MOST_CHARS) {
                val got = reader.read(room, filled, MOST_CHARS - filled)
                if (got < 0) return@use String(room, 0, filled)
                filled += got
            }
            null
        }
    }.getOrNull()

private fun say(
    context: Context,
    message: String,
) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

private const val MOST_CHARS = 1_000_000
