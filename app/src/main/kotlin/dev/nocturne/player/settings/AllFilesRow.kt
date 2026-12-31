package dev.nocturne.player.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.player.files.FileAccess
import dev.nocturne.player.files.seeHiddenFiles

/** Says whether "All files access" is on, or else what [missing] it, and opens Android's screen. */
@Composable
internal fun AllFilesRow(missing: String) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(FileAccess.canWrite(context)) }
    val screen =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            allowed = FileAccess.canWrite(context)
            seeHiddenFiles(context)
        }
    val detail = if (allowed) "Allowed: the music folder is read directly" else missing
    Setting("All files access", detail) { screen.launch(FileAccess.settingsIntent(context)) }
}
