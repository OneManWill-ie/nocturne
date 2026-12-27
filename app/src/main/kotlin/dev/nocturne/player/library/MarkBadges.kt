package dev.nocturne.player.library

import android.content.Context
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nocturne.library.lyrics.readLyrics
import dev.nocturne.library.tags.AllTags
import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.player.lyrics.LyricShelf
import dev.nocturne.player.lyrics.LyricStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

val LocalMarks = compositionLocalOf { MarkChoices() }

@Composable
fun rememberMarkChoices(): MarkChoices {
    val context = LocalContext.current
    val store = remember(context) { MarkStore(context) }
    var choices by remember { mutableStateOf(store.load()) }
    DisposableEffect(store) {
        val unwatch = store.watch { choices = it }
        onDispose { unwatch() }
    }
    return choices
}

/** What each file seen so far is marked with, so scrolling back reads nothing. */
private object MarkShelf {
    private class Kept(val choices: MarkChoices, val modified: Long, val marks: List<Mark>)

    private val kept = LruCache<String, Kept>(KEPT)

    fun known(
        path: String,
        choices: MarkChoices,
    ): List<Mark>? = kept[path]?.takeIf { it.choices == choices }?.marks

    fun read(
        context: Context,
        path: String,
        title: String,
        choices: MarkChoices,
    ): List<Mark> {
        val file = File(path)
        val modified = file.lastModified()
        kept[path]?.takeIf { it.choices == choices && it.modified == modified }?.let { return it.marks }
        val tags =
            if (choices.readsTags) {
                runCatching { FileTagSource(file.toPath()).use(AllTags::extract) }.getOrDefault(emptyMap())
            } else {
                emptyMap()
            }
        val sungNothing =
            choices.readsLyrics &&
                runCatching { shownLyrics(context, file) }
                    .getOrNull()?.instrumental == true
        val marks = marksOf(title, tags, sungNothing, choices)
        kept.put(path, Kept(choices, modified, marks))
        return marks
    }

    private fun shownLyrics(
        context: Context,
        file: File,
    ) = readLyrics(file.toPath(), LyricStore(context).load().preference, LyricShelf.kept(context))

    private const val KEPT = 4000
}

@Composable
private fun rememberMarks(
    path: String?,
    title: String,
): List<Mark> {
    val choices = LocalMarks.current
    if (path == null || !choices.any) return emptyList()
    val context = LocalContext.current
    var marks by remember(path, choices) { mutableStateOf(MarkShelf.known(path, choices).orEmpty()) }
    LaunchedEffect(path, choices) {
        marks = withContext(Dispatchers.IO) { MarkShelf.read(context, path, title, choices) }
    }
    return marks
}

/** The title [text] draws, with the song's marks after it; the title gives way first. */
@Composable
fun MarkedTitle(
    path: String?,
    title: String,
    modifier: Modifier = Modifier,
    text: @Composable (Modifier) -> Unit,
) {
    val marks = rememberMarks(path, title)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MarkGap),
    ) {
        text(Modifier.weight(1f, fill = false))
        for (mark in marks) Badge(mark)
    }
}

@Composable
private fun Badge(mark: Mark) {
    Box(
        modifier =
            Modifier
                .size(BadgeSize)
                .background(MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(BadgeCorner))
                .semantics { contentDescription = mark.label },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            mark.letter,
            color = MaterialTheme.colorScheme.surface,
            fontSize = LetterSize,
            lineHeight = LetterSize,
            fontWeight = FontWeight.Bold,
        )
    }
}

private val MarkGap = 6.dp
private val BadgeSize = 15.dp
private val BadgeCorner = 3.dp
private val LetterSize = 10.sp
