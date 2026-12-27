package dev.nocturne.player.nowplaying

import android.content.Context
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalViewConfiguration
import kotlinx.coroutines.delay

/** How the buttons on Now Playing look, and what holding them does. */
data class TransportChoices(
    val playStops: Boolean = true,
    val skipWinds: Boolean = true,
    /** How many times faster than playing a held button winds. */
    val windSpeed: Int = 10,
    /** A button at each end to jump an album. */
    val albumButtons: Boolean = false,
    /** A black circle behind each button. */
    val circles: Boolean = true,
)

class TransportStore(context: Context) {
    private val preferences = context.getSharedPreferences("holds", Context.MODE_PRIVATE)

    fun load(): TransportChoices {
        val usual = TransportChoices()
        return TransportChoices(
            playStops = preferences.getBoolean(STOPS, usual.playStops),
            skipWinds = preferences.getBoolean(WINDS, usual.skipWinds),
            windSpeed = preferences.getInt(SPEED, usual.windSpeed),
            albumButtons = preferences.getBoolean(ALBUMS, usual.albumButtons),
            circles = preferences.getBoolean(CIRCLES, usual.circles),
        )
    }

    fun save(choices: TransportChoices) {
        preferences.edit()
            .putBoolean(STOPS, choices.playStops)
            .putBoolean(WINDS, choices.skipWinds)
            .putInt(SPEED, choices.windSpeed)
            .putBoolean(ALBUMS, choices.albumButtons)
            .putBoolean(CIRCLES, choices.circles)
            .apply()
    }

    private companion object {
        const val STOPS = "play_stops"
        const val WINDS = "skip_winds"
        const val SPEED = "wind_speed"
        const val ALBUMS = "album_buttons"
        const val CIRCLES = "button_circles"
    }
}

/** A button that does one thing when tapped and another when held. */
class Hold(val source: MutableInteractionSource) {
    var held = false

    fun tap(action: () -> Unit) {
        // The release of a hold is not also a tap.
        if (!held) action()
        held = false
    }
}

/** [onHold] runs after a long press, and again every [everyMs] while still held. */
@Composable
fun rememberHold(
    enabled: Boolean,
    everyMs: Long?,
    onHold: () -> Unit,
): Hold {
    val hold = remember { Hold(MutableInteractionSource()) }
    val pressed by hold.source.collectIsPressedAsState()
    val act by rememberUpdatedState(onHold)
    val wait = LocalViewConfiguration.current.longPressTimeoutMillis
    LaunchedEffect(pressed, enabled) {
        if (!pressed || !enabled) return@LaunchedEffect
        hold.held = false
        delay(wait)
        hold.held = true
        act()
        while (everyMs != null) {
            delay(everyMs)
            act()
        }
    }
    return hold
}
