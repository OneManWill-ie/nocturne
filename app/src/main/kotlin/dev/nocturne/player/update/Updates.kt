package dev.nocturne.player.update

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.online.HttpWeb
import dev.nocturne.library.update.LATEST_RELEASE
import dev.nocturne.library.update.Release
import dev.nocturne.library.update.parseRelease
import dev.nocturne.playback.log.EventLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Looking for a newer release and putting it on; it belongs to the app, not to a screen. */
object Updates {
    private val scope = MainScope()

    var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    private val busy get() = state.let { it is UpdateState.Downloading || it is UpdateState.Installing }

    /**
     * Looks for a newer release. Unasked, that is about once a day, only if
     * switched on, and a newer one is announced; [asked] looks now and says
     * whatever it finds.
     */
    fun check(
        context: Context,
        asked: Boolean,
        then: () -> Unit = {},
    ) {
        val app = context.applicationContext
        val store = UpdateStore(app)
        val due = System.currentTimeMillis() - store.checkedAt >= DUE_MS
        if (busy || (!asked && !store.enabled)) return then()
        if (!asked && !due) {
            store.available()?.let { announce(app, it) }
            return then()
        }
        if (asked) state = UpdateState.Checking
        scope.launch {
            val found = withContext(Dispatchers.IO) { fetch(store) }
            val release = store.available()
            when {
                release != null && (asked || found) -> if (asked) offer(release) else announce(app, release)
                asked -> state = if (found) UpdateState.Current else UpdateState.Unreachable
            }
            then()
        }
    }

    /** Whether GitHub answered with a release, which is then kept. */
    private fun fetch(store: UpdateStore): Boolean {
        val text = HttpWeb.get(LATEST_RELEASE)?.decodeToString()
        if (text == null || parseRelease(text) == null) return false
        store.answered(text, System.currentTimeMillis())
        return true
    }

    fun offer(release: Release) {
        if (!busy) state = UpdateState.Available(release)
    }

    /** Says once that there is a newer release, unless "Not now" was the answer to it. */
    private fun announce(
        context: Context,
        release: Release,
    ) {
        val store = UpdateStore(context)
        if (release.version == store.skipped) return
        offer(release)
        if (release.version != store.told && UpdateNotices.offer(context, release)) store.told = release.version
    }

    fun notNow(
        context: Context,
        version: String,
    ) {
        UpdateStore(context).skipped = version
        UpdateNotices.withdraw(context)
        if (state is UpdateState.Available) state = UpdateState.Idle
    }

    /** Downloads [release], checks it, and hands it to Android to install. */
    fun install(
        context: Context,
        release: Release,
    ) {
        if (busy) return
        val app = context.applicationContext
        state = UpdateState.Downloading(release, 0f)
        UpdateNotices.withdraw(app)
        scope.launch {
            val problem =
                withContext(Dispatchers.IO) {
                    try {
                        val file = Installer.download(app, release) { state = UpdateState.Downloading(release, it) }
                        if (file == null || !Installer.isUpdate(app, file)) {
                            "The download didn't arrive whole. Try again."
                        } else {
                            UpdateStore(app).installing = release.version
                            state = UpdateState.Installing(release)
                            Installer.commit(app, file)
                            null
                        }
                    } catch (e: IOException) {
                        EventLog.warn("Update failed", e)
                        "Couldn't download it. Check the connection and try again."
                    }
                }
            if (problem != null) state = UpdateState.Available(release, problem)
        }
    }

    /** Android wants the user's word before installing. */
    fun confirm(intent: Intent) {
        val now = state
        if (now is UpdateState.Installing) state = now.copy(confirm = intent)
    }

    /** Android didn't install it; [problem] is null when the user was the one to say no. */
    fun notInstalled(problem: String?) {
        val now = state
        if (now is UpdateState.Installing) state = UpdateState.Available(now.release, problem)
    }

    // A little under a day, so that a daily look is never put off to the next one.
    private const val DUE_MS = 20 * 60 * 60 * 1000L
}
