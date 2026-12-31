package dev.nocturne.player.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.online.PictureSource
import dev.nocturne.player.files.FileAccess
import dev.nocturne.player.logos.LogoChoices
import dev.nocturne.player.logos.LogoMisses

/** The sites Find online asks, for logos and icons alike, and the user's keys for them. */
@Composable
internal fun SearchSites() {
    val context = LocalContext.current
    val choices = Stores.logos.current()
    val save = { next: LogoChoices -> Stores.logos.save(context.applicationContext, next) }
    val note = Modifier.padding(SettingSide, 0.dp)
    SettingNote("Hold an artist, choose a logo or an icon, then Find online.", Modifier.padding(SettingSide, 4.dp))
    for (source in PictureSource.entries) {
        SettingSwitch("Search ${source.label}", source.name !in choices.skipped) { on ->
            val skipped = if (on) choices.skipped - source.name else choices.skipped + source.name
            save(choices.copy(skipped = skipped))
        }
    }
    val keyed = { next: LogoChoices ->
        save(next)
        // Those not found before may be at the new source.
        LogoMisses(context).retry()
    }
    KeyField("Your fanart.tv key", choices.fanartKey) { keyed(choices.copy(fanartKey = it)) }
    SettingNote("fanart.tv has by far the most. A personal key is free at fanart.tv/get-an-api-key.", note)
    KeyField("Your TheAudioDB key (optional)", choices.audioDbKey) { keyed(choices.copy(audioDbKey = it)) }
    SettingNote("Its free test key is meant for development, so use a key of your own.", note)
    SettingNote("Logos and photos belong to their bands and whoever made them.", note)
}

@Composable
private fun KeyField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().padding(SettingSide, 8.dp),
    )
}

/** Shown only while files can't be written. */
@Composable
fun WriteAccess() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(FileAccess.canWrite(context)) }
    val screen =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            allowed = FileAccess.canWrite(context)
        }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    if (allowed) return
    TextButton(
        onClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                screen.launch(FileAccess.settingsIntent(context))
            } else {
                ask.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        },
    ) { Text("Allow Nocturne to write files") }
}
