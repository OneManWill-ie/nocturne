package dev.nocturne.player.files

import android.Manifest
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Runs things that change files, asking for permission the first time one is
 * wanted. Create it while the activity is being constructed: it registers for
 * results.
 */
class WriteGate(private val activity: ComponentActivity) {
    private class Request(
        val reason: String,
        val declineLabel: String,
        val proceed: (Boolean) -> Unit,
    )

    private var asking by mutableStateOf<Request?>(null)

    private val fromSettings =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { answer() }

    private val fromPrompt =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { answer() }

    /**
     * Calls [proceed] with whether files may be changed. If they may not and
     * [mayAsk] is set, the user is asked first.
     */
    fun run(
        reason: String,
        declineLabel: String,
        mayAsk: Boolean = true,
        proceed: (allowed: Boolean) -> Unit,
    ) {
        val allowed = FileAccess.canWrite(activity)
        if (allowed || !mayAsk) {
            proceed(allowed)
        } else {
            // Several changes asked for at once all run when the one answer comes.
            val waiting = asking?.proceed
            asking =
                Request(reason, declineLabel) {
                    waiting?.invoke(it)
                    proceed(it)
                }
        }
    }

    /** Draw this somewhere in the activity's content. */
    @Composable
    fun Prompt() {
        val request = asking ?: return
        WriteAccessDialog(
            reason = request.reason,
            onAllow = ::requestAccess,
            onDecline = ::answer,
            declineLabel = request.declineLabel,
        )
    }

    private fun requestAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            fromSettings.launch(FileAccess.settingsIntent(activity))
        } else {
            fromPrompt.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    private fun answer() {
        val request = asking ?: return
        asking = null
        request.proceed(FileAccess.canWrite(activity))
    }
}
