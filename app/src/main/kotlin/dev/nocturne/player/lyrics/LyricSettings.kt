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
import dev.nocturne.library.lyrics.USUAL_SWEARS
import dev.nocturne.library.tags.LyricsExtractor
import java.util.Locale

/** What tapping a word of word-by-word lyrics plays from. */
enum class LyricTap { Line, Word }

/** Where lyrics that were looked up are saved to. */
enum class LyricSaveAs { File, Tags, Ask }

/** The tag each kind of lyrics goes under, when saved to a song's tags. */
data class LyricTagNames(
    val plain: String = "UNSYNCEDLYRICS",
    val lines: String = "LYRICS",
    val words: String = "LYRICS",
)

data class LyricSettings(
    /** Whether Now Playing has lyrics over the cover. */
    val shown: Boolean = false,
    val preference: LyricPreference = LyricPreference.MostDetailed,
    /** Positive shows lines later than the lyrics say, negative sooner. */
    val lineDelayMs: Int = 0,
    /** The same for the word-by-word highlight. */
    val wordDelayMs: Int = 0,
    val tap: LyricTap = LyricTap.Line,
    /** A line whose end is known goes dim there, until the next starts. */
    val rests: Boolean = true,
    /** Lyrics are read after scans, so that searching them needn't wait. */
    val readAhead: Boolean = true,
    /** An instrumental is labelled on its cover even while lyrics are off. */
    val labelInstrumentals: Boolean = false,
    /** A song without lyrics has a button to look them up on LRCLIB. */
    val offerFind: Boolean = true,
    /** They are also looked up by themselves as songs play. */
    val autoFind: Boolean = false,
    val saveAs: LyricSaveAs = LyricSaveAs.File,
    /** What is found is saved at once, instead of when asked from Now Playing. */
    val autoSave: Boolean = false,
    /** Now Playing shows a save button while lyrics on screen are only Nocturne's. */
    val saveButton: Boolean = true,
    val tagNames: LyricTagNames = LyricTagNames(),
    /** How far one tap of a timing button moves lyrics. */
    val nudgeMs: Int = 100,
    /** "f***" and the like are written out when lyrics are saved. */
    val restoreWords: Boolean = false,
    /** The words looked for behind stars, as typed; null for the usual ones. */
    val swears: String? = null,
) {
    fun swearList(): List<String> = swears?.split(',', '\n', ' ')?.filter { it.isNotBlank() } ?: USUAL_SWEARS
}

class LyricStore(context: Context) {
    private val preferences = context.getSharedPreferences("lyrics", Context.MODE_PRIVATE)

    fun load(): LyricSettings {
        val source = preferences.getString(SOURCE, null)
        val saveAs = preferences.getString(SAVE_AS, null)
        return LyricSettings(
            shown = preferences.getBoolean(SHOWN, false),
            preference = LyricPreference.entries.firstOrNull { it.name == source } ?: LyricPreference.MostDetailed,
            lineDelayMs = preferences.getInt(LINE_DELAY, 0),
            wordDelayMs = preferences.getInt(WORD_DELAY, 0),
            tap = if (preferences.getString(TAP, null) == LyricTap.Word.name) LyricTap.Word else LyricTap.Line,
            rests = preferences.getBoolean(RESTS, true),
            readAhead = preferences.getBoolean(READ_AHEAD, true),
            labelInstrumentals = preferences.getBoolean(LABEL_INSTRUMENTALS, false),
            offerFind = preferences.getBoolean(OFFER_FIND, true),
            autoFind = preferences.getBoolean(AUTO_FIND, false),
            saveAs = LyricSaveAs.entries.firstOrNull { it.name == saveAs } ?: LyricSaveAs.File,
            autoSave = preferences.getBoolean(AUTO_SAVE, false),
            saveButton = preferences.getBoolean(SAVE_BUTTON, true),
            tagNames = tagNames(),
            nudgeMs = preferences.getInt(NUDGE, LyricSettings().nudgeMs),
            restoreWords = preferences.getBoolean(RESTORE, false),
            swears = preferences.getString(SWEARS, null),
        )
    }

    private fun tagNames(): LyricTagNames {
        val usual = LyricTagNames()
        return LyricTagNames(
            plain = preferences.getString(PLAIN_TAG, null) ?: usual.plain,
            lines = preferences.getString(LINE_TAG, null) ?: usual.lines,
            words = preferences.getString(WORD_TAG, null) ?: usual.words,
        )
    }

    /** Has lyrics looked for under every name they are or were saved as. */
    fun readTagsUnderChosenNames() {
        val names = tagNames()
        val chosen = listOf(names.plain, names.lines, names.words) + preferences.getStringSet(USED_TAGS, null).orEmpty()
        LyricsExtractor.alsoNames = chosen.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
    }

    /** Keeps [name] looked for even after another is chosen. */
    fun usedTag(name: String) {
        val used = preferences.getStringSet(USED_TAGS, null).orEmpty()
        preferences.edit().putStringSet(USED_TAGS, used + name).apply()
        readTagsUnderChosenNames()
    }

    fun save(settings: LyricSettings) {
        preferences.edit()
            .putBoolean(SHOWN, settings.shown)
            .putString(SOURCE, settings.preference.name)
            .putInt(LINE_DELAY, settings.lineDelayMs)
            .putInt(WORD_DELAY, settings.wordDelayMs)
            .putString(TAP, settings.tap.name)
            .putBoolean(RESTS, settings.rests)
            .putBoolean(READ_AHEAD, settings.readAhead)
            .putBoolean(LABEL_INSTRUMENTALS, settings.labelInstrumentals)
            .putBoolean(OFFER_FIND, settings.offerFind)
            .putBoolean(AUTO_FIND, settings.autoFind)
            .putString(SAVE_AS, settings.saveAs.name)
            .putBoolean(AUTO_SAVE, settings.autoSave)
            .putBoolean(SAVE_BUTTON, settings.saveButton)
            .putString(PLAIN_TAG, settings.tagNames.plain)
            .putString(LINE_TAG, settings.tagNames.lines)
            .putString(WORD_TAG, settings.tagNames.words)
            .putInt(NUDGE, settings.nudgeMs)
            .putBoolean(RESTORE, settings.restoreWords)
            .putString(SWEARS, settings.swears)
            .apply()
        readTagsUnderChosenNames()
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
        const val RESTS = "rests"
        const val READ_AHEAD = "read_ahead"
        const val LABEL_INSTRUMENTALS = "label_instrumentals"
        const val OFFER_FIND = "offer_find"
        const val AUTO_FIND = "auto_find"
        const val SAVE_AS = "save_as"
        const val AUTO_SAVE = "auto_save"
        const val SAVE_BUTTON = "save_button"
        const val PLAIN_TAG = "plain_tag"
        const val LINE_TAG = "line_tag"
        const val WORD_TAG = "word_tag"
        const val USED_TAGS = "used_tags"
        const val NUDGE = "nudge_ms"
        const val RESTORE = "restore_words"
        const val SWEARS = "swear_words"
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
