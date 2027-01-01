package dev.nocturne.player.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.player.update.UpdateActivity
import dev.nocturne.player.update.UpdateJob
import dev.nocturne.player.update.UpdateState
import dev.nocturne.player.update.UpdateStore
import dev.nocturne.player.update.Updates
import dev.nocturne.player.update.currentVersion

private const val SENT = "Asks GitHub for the newest version about once a day. Nothing about you or your music is sent."

/** Whether new versions are looked for and announced. */
@Composable
internal fun UpdateSwitch(title: String) {
    val context = LocalContext.current
    val store = remember { UpdateStore(context) }
    var on by remember { mutableStateOf(store.enabled) }
    SettingSwitch(title, on, note = SENT) {
        on = it
        store.enabled = it
        UpdateJob.schedule(context)
    }
}

/** Looking now, with which version this is. */
@Composable
internal fun CheckForUpdate(title: String) {
    val context = LocalContext.current
    val newer = (Updates.state as? UpdateState.Available)?.release ?: UpdateStore(context).available()
    val have = "You have ${currentVersion(context)}"
    Setting(title, newer?.let { "${it.version} is out. $have" } ?: have) {
        Updates.check(context, asked = true)
        context.startActivity(UpdateActivity.intent(context))
    }
}
