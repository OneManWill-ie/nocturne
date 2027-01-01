package dev.nocturne.player.settings

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.playback.log.EventLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date

private const val EXITS = 8

/** Whether a log is kept of what the player has been doing. */
@Composable
internal fun KeepLog(title: String) {
    val context = LocalContext.current
    var keeping by remember { mutableStateOf(EventLog.enabled) }
    SettingSwitch(title, keeping) {
        keeping = it
        EventLog.keep(context, it)
    }
}

/** Saving that log to a file to send on. */
@Composable
internal fun ExportLogs(title: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val save =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val saved = withContext(Dispatchers.IO) { write(context, uri) }
                val said = if (saved) "Log saved" else "Couldn't save the file"
                Toast.makeText(context, said, Toast.LENGTH_SHORT).show()
            }
        }
    Setting(title, "Save the last few hours to a file. It includes the names of songs played.") {
        save.launch("nocturne-log-${LocalDate.now()}.txt")
    }
}

private fun write(
    context: Context,
    uri: Uri,
): Boolean =
    runCatching {
        val text = aboutThisPhone(context) + "\n" + EventLog.text()
        context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
    }.isSuccess

/** What it is running on, and what the system has lately done to it. */
private fun aboutThisPhone(context: Context): String {
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
    val power = context.getSystemService(PowerManager::class.java)
    val unrestricted = power.isIgnoringBatteryOptimizations(context.packageName)
    return buildString {
        appendLine("Nocturne $version")
        appendLine("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
        appendLine("Battery use unrestricted: $unrestricted, power saving now: ${power.isPowerSaveMode}")
        exits(context).forEach(::appendLine)
    }
}

/** When the app was last closed from outside, and why; Android 11 and up say. */
private fun exits(context: Context): List<String> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
    val activity = context.getSystemService(ActivityManager::class.java)
    val times = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM)
    return activity.getHistoricalProcessExitReasons(context.packageName, 0, EXITS).map {
        "Closed ${times.format(Date(it.timestamp))}: reason ${it.reason}, ${it.description.orEmpty()}"
    }
}
