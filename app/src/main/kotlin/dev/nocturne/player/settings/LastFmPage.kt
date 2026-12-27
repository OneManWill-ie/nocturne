package dev.nocturne.player.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.nocturne.playback.lastfm.LastFmAccount
import dev.nocturne.playback.lastfm.LastFmApi
import dev.nocturne.playback.lastfm.LastFmStore
import dev.nocturne.playback.lastfm.Reply
import dev.nocturne.playback.lastfm.problemOf
import dev.nocturne.playback.lastfm.sessionOf
import dev.nocturne.playback.lastfm.valueOf
import dev.nocturne.player.ui.SectionTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Connecting a Last.fm account, and what is sent to it. */
@Composable
fun LastFmPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { LastFmStore(context) }
    var account by remember { mutableStateOf(store.load()) }
    val save = { next: LastFmAccount ->
        account = next
        store.save(next)
    }
    SettingsColumn("Last.fm", onBack) {
        ApiFields(account, save)
        Connection(account, save)
        SettingSwitch("Enable scrobbling", account.enabled) { save(account.copy(enabled = it)) }
        SettingSwitch("Send Now Playing notifications", account.nowPlaying) { save(account.copy(nowPlaying = it)) }
        val waiting = remember(account) { store.queue.all().size }
        if (waiting > 0) SettingNote("$waiting waiting to be sent", Modifier.padding(SettingSide, Gap))
        LastFmFields(account, save)
    }
}

@Composable
private fun ApiFields(
    account: LastFmAccount,
    save: (LastFmAccount) -> Unit,
) {
    val context = LocalContext.current
    Field("API key", account.apiKey, hidden = false) { save(account.copy(apiKey = it.trim(), token = null)) }
    Field("Shared secret", account.secret, hidden = true) { save(account.copy(secret = it.trim(), token = null)) }
    SettingNote(
        "Register a free API account at last.fm/api/account/create to get these. They are kept only on this phone.",
        Modifier.padding(SettingSide, Gap),
    )
    TextButton(onClick = { browse(context, NEW_ACCOUNT_PAGE) }) { Text("Open that page") }
}

/** Two steps with a visit to Last.fm's own page between them: no password is typed here. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Connection(
    account: LastFmAccount,
    save: (LastFmAccount) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var problem by remember { mutableStateOf<String?>(null) }
    var left by remember { mutableStateOf(false) }
    // Coming back from the approval page finishes the job, if it was approved.
    LifecycleResumeEffect(Unit) {
        val saved = LastFmStore(context).load()
        if (left && saved.token != null) scope.launch { finishSignIn(saved, save) }
        onPauseOrDispose { left = true }
    }
    val row = Modifier.padding(SettingSide, Gap)
    SectionTitle(if (account.isConnected) "Connected as ${account.user}" else "Not connected")
    FlowRow(row, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!account.isConnected) {
            Button(
                enabled = account.apiKey.isNotEmpty() && account.secret.isNotEmpty(),
                onClick = { scope.launch { problem = requestApproval(context, account, save) } },
            ) { Text("Request authorization") }
            OutlinedButton(
                enabled = account.token != null,
                onClick = { scope.launch { problem = finishSignIn(account, save) } },
            ) { Text("I've authorized: get session") }
        }
        OutlinedButton(
            enabled = account.isConnected || account.token != null,
            onClick = {
                problem = null
                save(account.copy(token = null, sessionKey = null, user = null))
            },
        ) { Text("Sign out") }
    }
    problem?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = row) }
}

/** Opens Last.fm's approval page. Returns why it couldn't, or null. */
private suspend fun requestApproval(
    context: Context,
    account: LastFmAccount,
    save: (LastFmAccount) -> Unit,
): String? {
    val api = LastFmApi(account.api)
    val reply = withContext(Dispatchers.IO) { api.token() }
    val token = (reply as? Reply.Ok)?.let { valueOf(it.body, "token") } ?: return problemOf(reply)
    save(account.copy(token = token))
    browse(context, api.approvalPage(token))
    return null
}

/** Swaps the approved token for a session. Returns why it couldn't, or null. */
private suspend fun finishSignIn(
    account: LastFmAccount,
    save: (LastFmAccount) -> Unit,
): String? {
    val reply = withContext(Dispatchers.IO) { LastFmApi(account.api).session(account.token.orEmpty()) }
    val session = (reply as? Reply.Ok)?.let { sessionOf(it.body) } ?: return problemOf(reply)
    save(account.copy(token = null, sessionKey = session.key, user = session.user))
    return null
}

@Composable
private fun Field(
    label: String,
    value: String,
    hidden: Boolean,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = Modifier.fillMaxWidth().padding(SettingSide, Gap),
    )
}

private fun browse(
    context: Context,
    address: String,
) {
    // A phone with no browser has nowhere to go; nothing else to do about it.
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) }
}

private const val NEW_ACCOUNT_PAGE = "https://www.last.fm/api/account/create"
private val Gap = 6.dp
