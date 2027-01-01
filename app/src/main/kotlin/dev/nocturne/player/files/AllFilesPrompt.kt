package dev.nocturne.player.files

import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.player.art.forgetCovers
import dev.nocturne.player.logos.LogoShelf
import dev.nocturne.player.ui.menu.PopAnswer
import dev.nocturne.player.ui.menu.PopupDialog

/**
 * Asks, once, for "All files access". Android has no allow-or-refuse box for
 * it, only a screen with a switch, so this says why and then opens that. It can
 * be turned on later from Settings → Library.
 */
@Composable
fun AllFilesPrompt(hasLibrary: Boolean) {
    // Older Android shows every file to anyone who can read music.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !hasLibrary) return
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    var asking by remember {
        mutableStateOf(!preferences.getBoolean(ASKED_ALL_FILES, false) && !FileAccess.canWrite(context))
    }
    val screen =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            seeHiddenFiles(context)
        }
    if (!asking) return
    val answered = {
        preferences.edit().putBoolean(ASKED_ALL_FILES, true).apply()
        asking = false
    }
    PopupDialog(
        title = "Let Nocturne read all your files?",
        onDismiss = answered,
        answers =
            listOf(
                PopAnswer("Not now", run = answered),
                PopAnswer("Continue") {
                    answered()
                    screen.launch(FileAccess.settingsIntent(context))
                },
            ),
    ) {
        Text(
            "Without Android's \"All files access\", Nocturne can miss songs, and can't see logo.png " +
                "files or folder pictures. Saving ratings and editing playlists need it too. " +
                "The next screen has the switch.",
        )
    }
}

/** Looks again for what Android was hiding, if "All files access" is now on. */
fun seeHiddenFiles(context: Context) {
    if (!FileAccess.canWrite(context)) return
    LogoShelf.changed()
    forgetCovers()
    Scans.lookAgain(context, LibraryKeeper.folderIn(context))
}

/** Set once the question has been put; it stays with this phone. */
private const val ASKED_ALL_FILES = "asked_all_files"
