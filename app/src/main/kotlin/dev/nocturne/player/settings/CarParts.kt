package dev.nocturne.player.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import dev.nocturne.playback.OnConnect
import dev.nocturne.playback.wake.applyPlayButtonStart

/** What a device connecting sets going, asking for the permission that needs. */
@Composable
internal fun ConnectChoice() {
    val context = LocalContext.current.applicationContext
    val choices = Stores.playback.current()
    var allowed by remember { mutableStateOf(mayUseBluetooth(context)) }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            allowed = granted
        }
    val wants = { on: OnConnect -> on != OnConnect.Nothing && !allowed && Build.VERSION.SDK_INT >= ASKS_FROM }
    Column {
        PageChoices(OnConnect.entries, choices.onConnect, ::connectLabel, ::connectDetail) {
            Stores.playback.save(context, choices.copy(onConnect = it))
            if (wants(it)) ask.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (wants(choices.onConnect)) {
            Setting("Nearby devices is not allowed", "Needed to tell when a device connects. Tap to allow it.") {
                ask.launch(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
    }
}

/** Whether a play button may start the app, which the system has to be told as well. */
@Composable
internal fun PlayButtonStarts(title: String) {
    val context = LocalContext.current.applicationContext
    val choices = Stores.playback.current()
    SettingSwitch(
        title,
        choices.buttonStarts,
        note = "If your phone closes apps to save battery, set Nocturne's battery use to unrestricted.",
    ) {
        Stores.playback.save(context, choices.copy(buttonStarts = it))
        applyPlayButtonStart(context)
    }
}

private val ASKS_FROM = Build.VERSION_CODES.S

private fun mayUseBluetooth(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
        PackageManager.PERMISSION_GRANTED

private fun connectLabel(choice: OnConnect): String =
    when (choice) {
        OnConnect.Nothing -> "Do nothing"
        OnConnect.Show -> "Show the last song"
        OnConnect.Play -> "Start playing"
    }

private fun connectDetail(choice: OnConnect): String =
    when (choice) {
        OnConnect.Nothing -> "Nothing plays until you press play"
        OnConnect.Show -> "The car's screen has it ready, paused"
        OnConnect.Play -> "Carries on where you left off"
    }
