package dev.nocturne.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.nocturne.playback.lastfm.LastFmAccount
import dev.nocturne.playback.lastfm.LastFmApi
import dev.nocturne.playback.lastfm.LastFmStore
import dev.nocturne.playback.lastfm.Reply
import dev.nocturne.playback.lastfm.problemOf
import dev.nocturne.playback.lastfm.sessionOf
import dev.nocturne.playback.lastfm.valueOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Connecting a Last.fm account, and whether to send it what is played. */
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
        if (account.isConnected) {
            Connected(account, remember(account) { store.queue.all().size }, save)
        } else {
            SignIn(account, save)
        }
        LastFmTags(account.tags) { save(account.copy(tags = it)) }
    }
}

@Composable
private fun Connected(
    account: LastFmAccount,
    waiting: Int,
    save: (LastFmAccount) -> Unit,
) {
    SectionTitle("Connected as ${account.user}")
    Row(
        Modifier.fillMaxWidth().padding(SettingSide, Gap),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Send what I play", style = MaterialTheme.typography.bodyLarge)
        Switch(checked = account.enabled, onCheckedChange = { save(account.copy(enabled = it)) })
    }
    if (waiting > 0) SettingNote("$waiting waiting to be sent", Modifier.padding(SettingSide, Gap))
    TextButton(onClick = { save(account.copy(sessionKey = null, user = null)) }) { Text("Disconnect") }
}

/** Two steps, with a visit to Last.fm's own page between them: no password is typed here. */
@Composable
private fun SignIn(
    account: LastFmAccount,
    save: (LastFmAccount) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var problem by remember { mutableStateOf<String?>(null) }
    val note = Modifier.padding(SettingSide, Gap)
    SettingNote(
        "Last.fm needs an API account of your own. Make one, paste its two values here, then sign in " +
            "on Last.fm's page and come back to finish.",
        note,
    )
    TextButton(onClick = { browse(context, NEW_ACCOUNT_PAGE) }) { Text("Make an API account") }
    Field("API key", account.apiKey, hidden = false) { save(account.copy(apiKey = it.trim(), token = null)) }
    Field("Shared secret", account.secret, hidden = true) { save(account.copy(secret = it.trim(), token = null)) }
    val api = LastFmApi(account.api)
    Button(
        enabled = account.apiKey.isNotEmpty() && account.secret.isNotEmpty(),
        onClick = {
            scope.launch {
                val reply = withContext(Dispatchers.IO) { api.token() }
                val token = (reply as? Reply.Ok)?.let { valueOf(it.body, "token") }
                problem = if (token == null) problemOf(reply) else null
                if (token != null) {
                    save(account.copy(token = token))
                    browse(context, api.approvalPage(token))
                }
            }
        },
        modifier = note,
    ) { Text("Sign in on Last.fm") }
    account.token?.let { token ->
        Button(
            onClick = {
                scope.launch {
                    val reply = withContext(Dispatchers.IO) { api.session(token) }
                    val session = (reply as? Reply.Ok)?.let { sessionOf(it.body) }
                    problem = if (session == null) problemOf(reply) else null
                    if (session != null) {
                        save(account.copy(token = null, sessionKey = session.key, user = session.user))
                    }
                }
            },
            modifier = note,
        ) { Text("I've allowed it: finish") }
    }
    problem?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = note) }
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
