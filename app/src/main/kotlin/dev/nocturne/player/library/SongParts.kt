package dev.nocturne.player.library

import android.content.Context
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.nocturne.library.browse.PartRow
import dev.nocturne.library.browse.PartTag
import dev.nocturne.library.browse.partRows
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.AllTags
import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.library.tags.tagName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** The ways a group of parts can be drawn. */
enum class PartsLook(val label: String, val detail: String) {
    Bracket("Bracket", "The parts set in, with a thin bracket beside them"),
    Panel("Soft panel", "The parts together on a faint card, closer together"),
}

/** Whether a long song's parts are grouped on album pages, how, and the tags that name them. */
data class PartsChoices(
    val on: Boolean = false,
    val look: PartsLook = PartsLook.Bracket,
    /** Whether the whole song's name is followed by the time all its parts take. */
    val total: Boolean = true,
    /** Tags holding the whole song's name, and the part's; several with commas between. */
    val wholeTag: String = "DISCNAME",
    val partTag: String = "DISCTITLE",
)

object SongParts {
    var choices by mutableStateOf(PartsChoices())
        private set

    fun load(context: Context) {
        val kept = preferences(context)
        val usual = PartsChoices()
        choices =
            PartsChoices(
                on = kept.getBoolean(ON, usual.on),
                look = PartsLook.entries.find { it.name == kept.getString(LOOK, null) } ?: usual.look,
                total = kept.getBoolean(TOTAL, usual.total),
                wholeTag = kept.getString(WHOLE, null) ?: usual.wholeTag,
                partTag = kept.getString(PART, null) ?: usual.partTag,
            )
    }

    fun set(
        context: Context,
        next: PartsChoices,
    ) {
        preferences(context).edit()
            .putBoolean(ON, next.on)
            .putString(LOOK, next.look.name)
            .putBoolean(TOTAL, next.total)
            .putString(WHOLE, next.wholeTag)
            .putString(PART, next.partTag)
            .apply()
        choices = next
    }

    private fun preferences(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    private const val ON = "song_parts"
    private const val LOOK = "song_parts_look"
    private const val TOTAL = "song_parts_total"
    private const val WHOLE = "song_parts_whole"
    private const val PART = "song_parts_title"
}

/** What a file's [tags] say of the song it is part of, or null unless they name both. */
fun partTagOf(
    tags: Map<String, List<String>>,
    choices: PartsChoices,
): PartTag? {
    fun first(names: String) = names.split(',').firstNotNullOfOrNull { tags[tagName(it)]?.firstOrNull() }
    val whole = first(choices.wholeTag)
    val part = first(choices.partTag)
    return if (whole != null && part != null) PartTag(whole, part) else null
}

/** What each file read so far said, so going back to an album reads nothing. */
private object PartShelf {
    private class Kept(val names: List<String>, val modified: Long, val tag: PartTag?)

    private fun names(choices: PartsChoices) = listOf(choices.wholeTag, choices.partTag)

    private val kept = LruCache<String, Kept>(KEPT)

    fun known(
        tracks: List<TrackEntity>,
        choices: PartsChoices,
    ): List<PartTag?>? {
        val found = tracks.map { track -> kept[track.path]?.takeIf { it.names == names(choices) } }
        return if (found.any { it == null }) null else found.map { it?.tag }
    }

    fun read(
        tracks: List<TrackEntity>,
        choices: PartsChoices,
    ): List<PartTag?> =
        tracks.map { track ->
            val file = File(track.path)
            val modified = file.lastModified()
            val held = kept[track.path]?.takeIf { it.names == names(choices) && it.modified == modified }
            if (held != null) {
                held.tag
            } else {
                val tags = runCatching { FileTagSource(file.toPath()).use(AllTags::extract) }.getOrDefault(emptyMap())
                partTagOf(tags, choices).also { kept.put(track.path, Kept(names(choices), modified, it)) }
            }
        }

    private const val KEPT = 2000
}

/** The album's rows that are parts of a longer song, or null while their tags are being read. */
@Composable
fun rememberPartRows(tracks: List<TrackEntity>): Map<Int, PartRow>? {
    val choices = SongParts.choices
    if (!choices.on) return emptyMap()
    var rows by remember(tracks, choices) {
        mutableStateOf(PartShelf.known(tracks, choices)?.let { partRows(tracks, it) })
    }
    LaunchedEffect(tracks, choices) {
        rows = withContext(Dispatchers.IO) { partRows(tracks, PartShelf.read(tracks, choices)) }
    }
    return rows
}
