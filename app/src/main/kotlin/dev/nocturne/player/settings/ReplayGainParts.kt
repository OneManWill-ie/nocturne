package dev.nocturne.player.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.dsp.ReplayGainSettings
import dev.nocturne.playback.ReplayGainStore
import java.util.Locale
import kotlin.math.roundToInt

/** The saved settings, kept current while the caller is on screen. */
@Composable
fun rememberReplayGainSettings(): ReplayGainSettings {
    val context = LocalContext.current
    val store = remember(context) { ReplayGainStore(context) }
    var settings by remember { mutableStateOf(store.load()) }
    DisposableEffect(store) {
        val unwatch = store.watch { settings = it }
        onDispose { unwatch() }
    }
    return settings
}

/** "−6.2 dB", with a sign on anything that isn't zero. */
fun formatDb(db: Double): String {
    val tenths = (db * TENTHS_PER_DB).roundToInt()
    val sign = if (tenths > 0) "+" else ""
    return sign + String.format(Locale.getDefault(), "%.1f dB", tenths / TENTHS_PER_DB)
}

/** One preamp, in tenths of a decibel. */
@Composable
internal fun Preamp(
    title: String,
    get: (ReplayGainSettings) -> Float,
    set: (ReplayGainSettings, Float) -> ReplayGainSettings,
) {
    val context = LocalContext.current.applicationContext
    val settings = rememberReplayGainSettings()
    val value = get(settings)
    SettingSlider("$title: ${formatDb(value.toDouble())}", value, -PREAMP_RANGE_DB..PREAMP_RANGE_DB) {
        ReplayGainStore(context).save(set(settings, (it * TENTHS_PER_DB).roundToInt() / TENTHS_PER_DB))
    }
}

private const val PREAMP_RANGE_DB = 16f
private const val TENTHS_PER_DB = 10f
