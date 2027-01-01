package dev.nocturne.player.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

// Once closed, it stays closed until the app is started again.
private var nudged = false

/**
 * Looks for an update as the app opens. Where notifications are switched off,
 * the popup comes up in the app itself instead.
 */
@Composable
fun UpdateNudge() {
    val context = LocalContext.current
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { Updates.check(context, asked = false) }
    val state = Updates.state
    LaunchedEffect(state) {
        if (state is UpdateState.Available && !nudged && !UpdateNotices.allowed(context)) {
            nudged = true
            shown = true
        }
    }
    if (shown) UpdatePrompt(now = false) { shown = false }
}
