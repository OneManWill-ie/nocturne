package dev.nocturne.player

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.playback.widget.EXTRA_OPENED_FROM
import dev.nocturne.playback.widget.FROM_NOTIFICATION
import dev.nocturne.playback.widget.FROM_WIDGET
import dev.nocturne.player.nowplaying.NowPlaying
import dev.nocturne.player.settings.PageChoices
import dev.nocturne.player.settings.SettingsColumn
import dev.nocturne.player.ui.SectionTitle

/** Where the app goes when it is opened by tapping something outside it. */
enum class Landing { LeftOff, NowPlaying, Queue, Library }

/** A page to bring up; [number] goes up each time, so the same one can be asked for again. */
data class OpenRequest(val page: Landing = Landing.LeftOff, val number: Int = 0) {
    fun next(page: Landing): OpenRequest = OpenRequest(page, number + 1)
}

/** The page chosen for each thing that can be tapped. */
class LandingStore(context: Context) {
    private val preferences = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    fun load(from: String): Landing {
        val saved = preferences.getString(key(from), null)
        return Landing.entries.firstOrNull { it.name == saved } ?: Landing.LeftOff
    }

    fun save(
        from: String,
        page: Landing,
    ) = preferences.edit().putString(key(from), page.name).apply()

    private fun key(from: String): String = "${from}_opens"
}

/**
 * The page [intent] asks for; null to leave the app as it was. Reopening from
 * the recent apps hands over the old intent again, which asks for nothing.
 */
fun LandingStore.asked(intent: Intent?): Landing? {
    val replayed = intent != null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
    val from = intent?.takeUnless { replayed }?.getStringExtra(EXTRA_OPENED_FROM)
    return from?.let(::load)?.takeIf { it != Landing.LeftOff }
}

@Composable
fun LandingPage(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { LandingStore(context) }
    SettingsColumn("Notification and widgets", onBack) {
        LandingChoice("Tapping the notification opens", store, FROM_NOTIFICATION)
        LandingChoice("Tapping a widget opens", store, FROM_WIDGET)
    }
}

@Composable
private fun LandingChoice(
    title: String,
    store: LandingStore,
    from: String,
) {
    var page by remember(from) { mutableStateOf(store.load(from)) }
    SectionTitle(title)
    PageChoices(Landing.entries, page, ::landingName) {
        page = it
        store.save(from, it)
    }
}

private fun landingName(page: Landing): String =
    when (page) {
        Landing.LeftOff -> "Where you left off"
        Landing.NowPlaying -> "Now Playing"
        Landing.Queue -> "The queue"
        Landing.Library -> "The library"
    }
