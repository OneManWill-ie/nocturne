package dev.nocturne.player

import android.content.Context
import android.util.LruCache
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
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

/** Whether a long song's parts are grouped on album pages, and the tags that name them. */
data class PartsChoices(
    val on: Boolean = false,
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
            .putString(WHOLE, next.wholeTag)
            .putString(PART, next.partTag)
            .apply()
        choices = next
    }

    private fun preferences(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    private const val ON = "song_parts"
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
    private class Kept(val choices: PartsChoices, val modified: Long, val tag: PartTag?)

    private val kept = LruCache<String, Kept>(KEPT)

    fun known(
        tracks: List<TrackEntity>,
        choices: PartsChoices,
    ): List<PartTag?>? {
        val found = tracks.map { track -> kept[track.path]?.takeIf { it.choices == choices } }
        return if (found.any { it == null }) null else found.map { it?.tag }
    }

    fun read(
        tracks: List<TrackEntity>,
        choices: PartsChoices,
    ): List<PartTag?> =
        tracks.map { track ->
            val file = File(track.path)
            val modified = file.lastModified()
            val held = kept[track.path]?.takeIf { it.choices == choices && it.modified == modified }
            if (held != null) {
                held.tag
            } else {
                val tags = runCatching { FileTagSource(file.toPath()).use(AllTags::extract) }.getOrDefault(emptyMap())
                partTagOf(tags, choices).also { kept.put(track.path, Kept(choices, modified, it)) }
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

/**
 * A song's [row], and for a part of a longer song the whole's name over the
 * first and a line down the side of them all. [discHeading] is not said twice.
 */
@Composable
fun PartOfSong(
    part: PartRow?,
    discHeading: String?,
    row: @Composable () -> Unit,
) {
    if (part == null) {
        row()
        return
    }
    val heading = part.heading?.takeUnless { it == discHeading }
    val colour = MaterialTheme.colorScheme.primary.copy(alpha = LINE_STRENGTH)
    val line =
        Modifier.drawBehind {
            val x = LineAt.toPx()
            val top = if (part.heading != null) LineInset.toPx() else 0f
            val bottom = if (part.last) size.height - LineInset.toPx() else size.height
            drawLine(colour, Offset(x, top), Offset(x, bottom), LineWidth.toPx(), StrokeCap.Butt)
        }
    Column(Modifier.fillMaxWidth().then(line)) {
        if (heading != null) {
            Text(
                heading,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = HeadingStart, top = LineInset),
            )
        }
        row()
    }
}

private const val LINE_STRENGTH = 0.6f
private val LineAt = 7.dp
private val LineWidth = 2.dp
private val LineInset = 10.dp
private val HeadingStart = 16.dp
