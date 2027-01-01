package dev.nocturne.player.update

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import dev.nocturne.player.ui.NocturneTheme
import dev.nocturne.player.ui.menu.LocalBlurs

/** The update popup on its own, reached from the notification or from settings. */
class UpdateActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UpdateNotices.withdraw(this)
        // Coming from the notification the app may only just have started: take up what was found.
        if (Updates.state == UpdateState.Idle) {
            UpdateStore(this).available()?.let(Updates::offer)
        }
        val now = savedInstanceState == null && intent.getBooleanExtra(NOW, false)
        setContent {
            NocturneTheme {
                // Whatever was on screen shows behind, and that can't be blurred from here.
                CompositionLocalProvider(LocalBlurs provides false) { UpdatePrompt(now, ::finish) }
            }
        }
    }

    companion object {
        private const val NOW = "now"

        fun intent(
            context: Context,
            now: Boolean = false,
        ): Intent =
            Intent(context, UpdateActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(NOW, now)
    }
}
