package dev.nocturne.player.lyrics

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.lyrics.LyricPreference
import java.util.Locale

/** What tapping a word of word-by-word lyrics plays from. */
enum class LyricTap { Line, Word }

data class LyricSettings(
    /** Whether Now Playing has lyrics over the cover. */
    val shown: Boolean = false,
    val preference: LyricPreference = LyricPreference.MostDetailed,
    /** Positive shows lines later than the lyrics say, negative sooner. */
    val lineDelayMs: Int = 0,
    /** The same for the word-by-word highlight. */
    val wordDelayMs: Int = 0,
    val tap: LyricTap = LyricTap.Line,
    /** Lyrics are read after scans, so that searching them needn't wait. */
    val readAhead: Boolean = true,
    /** An instrumental is labelled on its cover even while lyrics are off. */
    val labelInstrumentals: Boolean = false,
)

class LyricStore(context: Context) {
    private val preferences = context.getSharedPreferences("lyrics", Context.MODE_PRIVATE)

    fun load(): LyricSettings {
        val source = preferences.getString(SOURCE, null)
        return LyricSettings(
            shown = preferences.getBoolean(SHOWN, false),
            preference = LyricPreference.entries.firstOrNull { it.name == source } ?: LyricPreference.MostDetailed,
            lineDelayMs = preferences.getInt(LINE_DELAY, 0),
            wordDelayMs = preferences.getInt(WORD_DELAY, 0),
            tap = if (preferences.getString(TAP, null) == LyricTap.Word.name) LyricTap.Word else LyricTap.Line,
            readAhead = preferences.getBoolean(READ_AHEAD, true),
            labelInstrumentals = preferences.getBoolean(LABEL_INSTRUMENTALS, false),
        )
    }

    fun save(settings: LyricSettings) {
        preferences.edit()
            .putBoolean(SHOWN, settings.shown)
            .putString(SOURCE, settings.preference.name)
            .putInt(LINE_DELAY, settings.lineDelayMs)
            .putInt(WORD_DELAY, settings.wordDelayMs)
            .putString(TAP, settings.tap.name)
            .putBoolean(READ_AHEAD, settings.readAhead)
            .putBoolean(LABEL_INSTRUMENTALS, settings.labelInstrumentals)
            .apply()
    }

    /** Calls [onChange] after every save until the returned function is run. */
    fun watch(onChange: (LyricSettings) -> Unit): () -> Unit {
        // Preferences holds its listeners weakly; the returned closure keeps this one alive.
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange(load()) }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private companion object {
        const val SHOWN = "shown"
        const val SOURCE = "source"
        const val LINE_DELAY = "line_delay_ms"
        const val WORD_DELAY = "word_delay_ms"
        const val TAP = "tap"
        const val READ_AHEAD = "read_ahead"
        const val LABEL_INSTRUMENTALS = "label_instrumentals"
    }
}

/** The saved settings, kept current while the caller is on screen. */
@Composable
fun rememberLyricSettings(): LyricSettings {
    val context = LocalContext.current
    val store = remember(context) { LyricStore(context) }
    var settings by remember { mutableStateOf(store.load()) }
    DisposableEffect(store) {
        val unwatch = store.watch { settings = it }
        onDispose { unwatch() }
    }
    return settings
}

fun timingLabel(ms: Int): String =
    when {
        ms == 0 -> "As written"
        ms > 0 -> "${seconds(ms)} later"
        else -> "${seconds(-ms)} sooner"
    }

private fun seconds(ms: Int): String = String.format(Locale.getDefault(), "%.2f s", ms / MS_PER_S)

private const val MS_PER_S = 1000.0
