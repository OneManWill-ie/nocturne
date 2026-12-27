package dev.nocturne.player.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.dsp.ReplayGainMode
import dev.nocturne.dsp.ReplayGainSettings
import dev.nocturne.dsp.ReplayGainSource
import dev.nocturne.playback.ReplayGainStore
import dev.nocturne.player.ui.SectionTitle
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

/** spec-replaygain §4; every change applies to what is playing. */
@Composable
fun ReplayGainPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { ReplayGainStore(context) }
    val settings = rememberReplayGainSettings()
    SettingsColumn("ReplayGain", onBack) {
        SectionTitle("Loudness levelling")
        PageChoices(ReplayGainMode.entries, settings.mode, ::modeLabel) { store.save(settings.copy(mode = it)) }
        SectionTitle("Which gain")
        PageChoices(ReplayGainSource.entries, settings.source, ::sourceLabel) {
            store.save(settings.copy(source = it))
        }
        SectionTitle("Preamp")
        Preamp("All songs", settings.preampDb) { store.save(settings.copy(preampDb = it)) }
        Preamp("Songs without ReplayGain", settings.untaggedPreampDb) {
            store.save(settings.copy(untaggedPreampDb = it))
        }
    }
}

private fun modeLabel(mode: ReplayGainMode): String =
    when (mode) {
        ReplayGainMode.Off -> "Don't apply"
        ReplayGainMode.Apply -> "Apply gain"
        ReplayGainMode.ApplyPreventClip -> "Apply gain and prevent clipping"
    }

private fun sourceLabel(source: ReplayGainSource): String =
    when (source) {
        ReplayGainSource.Track -> "Track"
        ReplayGainSource.Album -> "Album"
        ReplayGainSource.Auto -> "Auto (album while an album plays through)"
    }

@Composable
private fun Preamp(
    title: String,
    value: Float,
    onChange: (Float) -> Unit,
) {
    SettingSlider("$title: ${formatDb(value.toDouble())}", value, -PREAMP_RANGE_DB..PREAMP_RANGE_DB) {
        onChange((it * TENTHS_PER_DB).roundToInt() / TENTHS_PER_DB)
    }
}

private const val PREAMP_RANGE_DB = 16f
private const val TENTHS_PER_DB = 10f
