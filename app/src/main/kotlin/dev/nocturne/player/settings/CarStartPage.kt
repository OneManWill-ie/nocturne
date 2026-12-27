package dev.nocturne.player.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.nocturne.playback.OnConnect
import dev.nocturne.playback.PlaybackChoices
import dev.nocturne.playback.PlaybackStore
import dev.nocturne.playback.wake.applyPlayButtonStart
import dev.nocturne.player.ui.SectionTitle

/** What a car, speaker or headset can set going. */
@Composable
fun CarStartPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { PlaybackStore(context) }
    var choices by remember { mutableStateOf(store.load()) }
    var allowed by remember { mutableStateOf(mayUseBluetooth(context)) }

    fun change(next: PlaybackChoices) {
        choices = next
        store.save(next)
    }

    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            allowed = granted
        }
    SettingsColumn("Car and Bluetooth", onBack) {
        SectionTitle("When a speaker, headphones or car connects")
        PageChoices(OnConnect.entries, choices.onConnect, ::connectLabel, ::connectDetail) {
            change(choices.copy(onConnect = it))
            if (it != OnConnect.Nothing && !allowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ask.launch(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
        if (choices.onConnect != OnConnect.Nothing && !allowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Setting("Nearby devices is not allowed", "Needed to tell when a device connects. Tap to allow it.") {
                ask.launch(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
        SectionTitle("Play button")
        SettingSwitch("A car's or headset's play button starts Nocturne when it is closed", choices.buttonStarts) {
            change(choices.copy(buttonStarts = it))
            applyPlayButtonStart(context)
        }
        SettingNote(
            "If your phone closes apps to save battery, set Nocturne's battery use to unrestricted.",
            Modifier.padding(SettingSide, 8.dp),
        )
    }
}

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
        OnConnect.Nothing -> "Nocturne waits to be asked"
        OnConnect.Show -> "The car's screen has it ready, paused"
        OnConnect.Play -> "Carries on where you left off"
    }
