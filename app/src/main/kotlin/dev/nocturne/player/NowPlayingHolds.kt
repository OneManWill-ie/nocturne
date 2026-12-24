package dev.nocturne.player

import android.content.Context
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.Spot
import dev.nocturne.playback.wound
import kotlinx.coroutines.delay

/** What holding the buttons on Now Playing does. */
data class HoldChoices(
    val playStops: Boolean = true,
    val skipWinds: Boolean = true,
    /** How many times faster than playing a held button winds. */
    val windSpeed: Int = 10,
)

class HoldStore(context: Context) {
    private val preferences = context.getSharedPreferences("holds", Context.MODE_PRIVATE)

    fun load(): HoldChoices {
        val usual = HoldChoices()
        return HoldChoices(
            playStops = preferences.getBoolean(STOPS, usual.playStops),
            skipWinds = preferences.getBoolean(WINDS, usual.skipWinds),
            windSpeed = preferences.getInt(SPEED, usual.windSpeed),
        )
    }

    fun save(choices: HoldChoices) {
        preferences.edit()
            .putBoolean(STOPS, choices.playStops)
            .putBoolean(WINDS, choices.skipWinds)
            .putInt(SPEED, choices.windSpeed)
            .apply()
    }

    private companion object {
        const val STOPS = "play_stops"
        const val WINDS = "skip_winds"
        const val SPEED = "wind_speed"
    }
}

/** A button that does one thing when tapped and another when held. */
private class Hold(val source: MutableInteractionSource) {
    var held = false

    fun tap(action: () -> Unit) {
        // The release of a hold is not also a tap.
        if (!held) action()
        held = false
    }
}

/** [onHold] runs after a long press, and again every [everyMs] while still held. */
@Composable
private fun rememberHold(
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

/** Previous, play and next. */
@Composable
fun Transport(
    player: Player,
    isPlaying: Boolean,
    byId: Map<String, TrackEntity>,
) {
    val context = LocalContext.current
    val choices = remember(context) { HoldStore(context).load() }
    val step = choices.windSpeed * WIND_EVERY_MS
    val back = rememberHold(choices.skipWinds, WIND_EVERY_MS) { wind(player, byId, -step) }
    val forward = rememberHold(choices.skipWinds, WIND_EVERY_MS) { wind(player, byId, step) }
    val stop =
        rememberHold(choices.playStops, everyMs = null) {
            player.pause()
            player.seekTo(0)
        }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Edge),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = { back.tap { player.seekToPrevious() } },
            modifier = Modifier.size(SkipButton),
            interactionSource = back.source,
        ) {
            Icon(Glyphs.Previous, contentDescription = "Previous", modifier = Modifier.size(SkipIcon))
        }
        FilledIconButton(
            onClick = { stop.tap { if (isPlaying) player.pause() else player.play() } },
            shape = CircleShape,
            modifier = Modifier.size(PlayButton),
            interactionSource = stop.source,
        ) {
            Icon(
                if (isPlaying) Glyphs.Pause else Glyphs.Play,
                contentDescription = if (isPlaying) "Pause" else "Play",
                modifier = Modifier.size(SkipIcon),
            )
        }
        IconButton(
            onClick = { forward.tap { player.seekToNextMediaItem() } },
            modifier = Modifier.size(SkipButton),
            interactionSource = forward.source,
        ) {
            Icon(Glyphs.Next, contentDescription = "Next", modifier = Modifier.size(SkipIcon))
        }
    }
}

private fun wind(
    player: Player,
    byId: Map<String, TrackEntity>,
    deltaMs: Long,
) {
    val current = player.currentMediaItemIndex
    val spot =
        wound(
            Spot(current, player.currentPosition),
            deltaMs,
            next = player.nextMediaItemIndex.takeIf { it != C.INDEX_UNSET },
            previous = player.previousMediaItemIndex.takeIf { it != C.INDEX_UNSET },
        ) { index ->
            if (index == current) {
                player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
            } else {
                byId[player.getMediaItemAt(index).mediaId]?.durationMs ?: 0L
            }
        }
    player.seekTo(spot.index, spot.positionMs)
}

private const val WIND_EVERY_MS = 200L
private val Edge = 20.dp
private val PlayButton = 72.dp
private val SkipButton = 56.dp
private val SkipIcon = 32.dp
