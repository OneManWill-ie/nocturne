package dev.nocturne.player.settings

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.player.files.FileAccess
import dev.nocturne.player.files.ScanChoices
import dev.nocturne.player.files.seeHiddenFiles

/** Settings → Library: what a scan takes in. */
@Composable
internal fun ScanSettings() {
    val context = LocalContext.current
    val choices = remember(context) { ScanChoices(context) }
    var finds by remember { mutableStateOf(choices.findsNew) }
    SettingSwitch("Find new and removed songs automatically", finds) {
        finds = it
        choices.findsNew = it
    }
    var skips by remember { mutableStateOf(choices.skipsMarked) }
    SettingSwitch("Skip folders with a .nomedia file (from the next scan)", skips) {
        skips = it
        choices.skipsMarked = it
    }
    // Older Android shows every file to anyone who can read music.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        AllFilesRow(
            "Not allowed: only songs Android has listed are found, and no logo.png or folder pictures",
        )
    }
}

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
