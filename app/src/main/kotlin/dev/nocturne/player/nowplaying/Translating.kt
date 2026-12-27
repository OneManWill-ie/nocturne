package dev.nocturne.player.nowplaying

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.online.HttpWeb
import dev.nocturne.library.online.SongQuery
import dev.nocturne.library.online.TitleLookup
import dev.nocturne.library.online.Translations
import dev.nocturne.player.files.rememberFileTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * The file's tags for the song at [path], with whatever MusicBrainz adds about
 * its title when that is wanted.
 */
@Composable
fun rememberTitleTags(
    path: String?,
    title: String,
    choices: TitleChoices,
): Map<String, List<String>> {
    val context = LocalContext.current
    val tags = rememberFileTags(path)
    val wanted = path != null && tags != null && wantsLookup(title, tags, choices)
    var found by remember(path) { mutableStateOf<Translations?>(null) }
    LaunchedEffect(path, wanted) {
        if (path != null && tags != null && wanted) {
            found = translationsOf(context, path, title, tags)
            // Only a translation is worth keeping in the file, not a romanised stand-in.
            val translated = found?.translated
            if (choices.saveToFile && translated != null) TranslationSaver.save(context, path, translated)
        }
    }
    return withFound(tags.orEmpty(), found, choices.romanised)
}

/** From memory if the song has been asked about before, else from MusicBrainz. */
private suspend fun translationsOf(
    context: Context,
    path: String,
    title: String,
    tags: Map<String, List<String>>,
): Translations? {
    val artist = tags["ARTIST"]?.firstOrNull() ?: return null
    val memory = TranslationMemory(context)
    return memory.recall(artist, title) ?: run {
        // Skipping through songs shouldn't ask about every one of them.
        delay(SETTLE_MS)
        withContext(Dispatchers.IO) {
            val song =
                SongQuery(
                    title = title,
                    artist = artist,
                    durationMs = LibraryDatabase.getInstance(context).dao().byPath(path)?.durationMs,
                    recordingId = tags["MUSICBRAINZ_TRACKID"]?.firstOrNull(),
                )
            TitleLookup(HttpWeb).find(song)?.also { memory.remember(artist, title, it) }
        }
    }
}

/** What MusicBrainz has said, so that it is only asked once. */
class TranslationMemory(context: Context) {
    private val preferences = context.getSharedPreferences("translations", Context.MODE_PRIVATE)

    /** Null if never asked, or if it had nothing and that was a while ago. */
    fun recall(
        artist: String,
        title: String,
    ): Translations? {
        val saved = preferences.getString(key(artist, title), null)?.split('\t')
        return saved?.takeIf { it.size == FIELDS }?.let { (at, translated, romanized) ->
            val nothing = translated.isEmpty() && romanized.isEmpty()
            val stale = nothing && System.currentTimeMillis() - (at.toLongOrNull() ?: 0) > ASK_AGAIN_MS
            Translations(translated.ifEmpty { null }, romanized.ifEmpty { null }).takeUnless { stale }
        }
    }

    fun remember(
        artist: String,
        title: String,
        found: Translations,
    ) {
        val saved = listOf(System.currentTimeMillis(), found.translated.orEmpty(), found.romanized.orEmpty())
        preferences.edit().putString(key(artist, title), saved.joinToString("\t")).apply()
    }

    private fun key(
        artist: String,
        title: String,
    ) = "${artist.lowercase()}\t${title.lowercase()}"

    private companion object {
        const val FIELDS = 3
        const val ASK_AGAIN_MS = 30L * 24 * 60 * 60 * 1000
    }
}

private const val SETTLE_MS = 800L
