package dev.nocturne.player.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.nocturne.library.update.Release
import dev.nocturne.player.ui.menu.PopAnswer
import dev.nocturne.player.ui.menu.PopupDialog

/** The popup about an update, following it from the offer to the installing. */
@Composable
fun UpdatePrompt(
    /** Whether to start on the download without being asked again. */
    now: Boolean,
    onClose: () -> Unit,
) {
    when (val state = Updates.state) {
        is UpdateState.Available -> Offer(state, now, onClose)
        is UpdateState.Downloading -> Downloading(state, onClose)
        is UpdateState.Installing -> Installing(state, onClose)
        UpdateState.Checking -> Notice("Looking for a new version…", onClose)
        UpdateState.Current -> Notice("You have the newest version, ${currentVersion(LocalContext.current)}.", onClose)
        UpdateState.Unreachable -> Notice("Couldn't check for a new version. Try again when you're online.", onClose)
        UpdateState.Idle -> LaunchedEffect(Unit) { onClose() }
    }
}

@Composable
private fun Notice(
    text: String,
    onClose: () -> Unit,
) {
    PopupDialog("Updates", onClose, listOf(PopAnswer("Close", run = onClose))) { Text(text) }
}

@Composable
private fun Offer(
    state: UpdateState.Available,
    now: Boolean,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val release = state.release
    // Set once "Update now" is said, here or on the notification, until the download starts.
    var wanted by remember { mutableStateOf(now) }
    var mayInstall by remember { mutableStateOf(Installer.allowed(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { mayInstall = Installer.allowed(context) }
    LaunchedEffect(wanted, mayInstall) {
        if (wanted && mayInstall && state.problem == null) {
            wanted = false
            Updates.install(context, release)
        }
    }
    val notNow =
        PopAnswer("Not now") {
            Updates.notNow(context, release.version)
            onClose()
        }
    if (wanted && !mayInstall) {
        PopupDialog(
            "Allow updates",
            onClose,
            listOf(notNow, PopAnswer("Open that setting") { askToInstall(context) }),
        ) {
            Text("Android needs your OK for Nocturne to install its updates. Allow it there, then come back.")
        }
    } else {
        val update =
            PopAnswer("Update now") {
                if (mayInstall) Updates.install(context, release) else wanted = true
            }
        PopupDialog("Nocturne ${release.version}", onClose, listOf(notNow, update)) {
            Notes(release, state.problem)
        }
    }
}

@Composable
private fun Notes(
    release: Release,
    problem: String?,
) {
    problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Text("You have ${currentVersion(LocalContext.current)}.")
    Text(release.notes, Modifier.fillMaxWidth().heightIn(max = NotesHeight).verticalScroll(rememberScrollState()))
}

@Composable
private fun Downloading(
    state: UpdateState.Downloading,
    onClose: () -> Unit,
) {
    PopupDialog("Nocturne ${state.release.version}", onClose, listOf(PopAnswer("Hide", run = onClose))) {
        Text("Downloading…")
        LinearProgressIndicator(progress = { state.done }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Installing(
    state: UpdateState.Installing,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val ask = { state.confirm?.let(context::startActivity) }
    // Android's own question, as soon as it is ready.
    LaunchedEffect(state.confirm) { ask() }
    val answers =
        listOfNotNull(
            PopAnswer("Close", run = onClose),
            state.confirm?.let { PopAnswer("Install") { ask() } },
        )
    PopupDialog("Nocturne ${state.release.version}", onClose, answers) {
        Text("Waiting for Android to install it. The app closes while it does.")
    }
}

private fun askToInstall(context: Context) {
    val page = Uri.parse("package:${context.packageName}")
    context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, page))
}

private val NotesHeight = 240.dp
