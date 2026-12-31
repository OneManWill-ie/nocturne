package dev.nocturne.player.lyrics

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.lyrics.LyricLine
import dev.nocturne.library.lyrics.LyricMoment
import dev.nocturne.library.lyrics.LyricSync
import dev.nocturne.library.lyrics.LyricWord
import dev.nocturne.library.lyrics.Lyrics
import dev.nocturne.library.lyrics.momentAt
import dev.nocturne.library.lyrics.parseLyrics
import dev.nocturne.library.lyrics.readLyrics
import dev.nocturne.library.lyrics.seekTarget
import dev.nocturne.player.art.cachedBackdrop
import dev.nocturne.player.art.loadBackdrop
import dev.nocturne.player.files.FileAccess
import dev.nocturne.player.ui.FullRate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.nio.file.Paths

/** A read that has finished; [lyrics] is null if the song has none. */
private class Found(val lyrics: Lyrics?)

/**
 * The cover, blurred, with the song's lyrics over it. Only the song that is
 * playing ([isCurrent]) follows along.
 */
@Composable
fun LyricsCover(
    track: TrackEntity?,
    player: Player,
    isCurrent: Boolean,
    settings: LyricSettings,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val path = track?.path
    var access by remember { mutableStateOf(FileAccess.canWrite(context)) }
    var found by remember(path, settings.preference, access) { mutableStateOf<Found?>(null) }
    val trial = path?.let { LyricDrafts.of(it) }?.text
    LaunchedEffect(path, settings.preference, access, LyricShelf.version, trial) {
        val kept = LyricShelf.kept(context)
        val read =
            withContext(Dispatchers.IO) {
                trial?.let(::parseLyrics) ?: path?.let { readLyrics(Paths.get(it), settings.preference, kept) }
            }
        found = Found(read)
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        Blurred(path)
        val read = found ?: return@Box
        val lyrics = read.lyrics
        if (lyrics == null) {
            NoLyrics(track, player, isCurrent, settings) { access = it }
        } else {
            // Under the words rather than over them.
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f)) {
                    when {
                        // Nothing to read out: the cover is about to be shown clear,
                        // unless this is only something on trial.
                        lyrics.instrumental ->
                            if (trial != null) {
                                Text("LRCLIB says it is an instrumental", Modifier.align(Alignment.Center), Color.White)
                            }
                        lyrics.sync == LyricSync.None -> PlainLyrics(lyrics)
                        else -> SyncedLyrics(lyrics, player, isCurrent, settings)
                    }
                }
                if (track != null && isCurrent) LyricTools(track, lyrics, settings.nudgeMs)
            }
        }
    }
}

/** In place of lyrics when the song has none. */
@Composable
private fun NoLyrics(
    track: TrackEntity?,
    player: Player,
    isCurrent: Boolean,
    settings: LyricSettings,
    onAccess: (Boolean) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("No lyrics found", color = Color.White)
        if (track != null && LyricDrafts.searching == track.path) {
            Text("Looking…", color = Color.White)
        } else if (settings.offerFind && track != null) {
            FindOnline(track) { if (isCurrent) player.duration else 0L }
        }
        ElrcAccess(onAccess)
    }
}

/** Shown only while .elrc files can't be seen; reports when that changes. */
@Composable
fun ElrcAccess(onChange: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(FileAccess.canWrite(context)) }
    val settingsScreen =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            allowed = FileAccess.canWrite(context)
            onChange(allowed)
        }
    // Older Android shows every file to anyone who can read music.
    if (allowed || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    TextButton(onClick = { settingsScreen.launch(FileAccess.settingsIntent(context)) }) {
        Text("Allow access to .elrc files")
    }
}

@Composable
private fun Blurred(path: String?) {
    var art by remember(path) { mutableStateOf<Bitmap?>(path?.let(::cachedBackdrop)) }
    LaunchedEffect(path) { art = path?.let { loadBackdrop(it) } }
    art?.let {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Medium,
        )
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SHADE)))
}

@Composable
private fun PlainLyrics(lyrics: Lyrics) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(Inset)) {
        itemsIndexed(lyrics.lines) { _, line ->
            Text(
                line.text,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = PlainGap),
            )
        }
    }
}

@Composable
private fun SyncedLyrics(
    lyrics: Lyrics,
    player: Player,
    isCurrent: Boolean,
    settings: LyricSettings,
) {
    val position = remember { mutableLongStateOf(0L) }
    LaunchedEffect(player, isCurrent) {
        while (isCurrent) {
            position.longValue = player.currentPosition
            delay(TICK_MS)
        }
    }
    // Read through derived state, so the list redraws only when a line or word changes.
    val moment by remember(lyrics, isCurrent, settings) {
        derivedStateOf {
            if (isCurrent) {
                val now = lyrics.momentAt(position.longValue, settings.lineDelayMs, settings.wordDelayMs)
                now.copy(over = now.over && settings.rests)
            } else {
                NOT_STARTED
            }
        }
    }
    // Kept when only the times change, or every nudge would jump the list to the top.
    val words = remember(lyrics) { lyrics.lines.map { it.text } }
    val list = remember(words) { LazyListState() }
    Following(list, moment.line, moment.over)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Room above and below, so the first and last lines can sit in the middle.
        LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(horizontal = Inset, vertical = maxHeight / 2)) {
            itemsIndexed(lyrics.lines) { index, line ->
                val lit = moment.takeIf { it.line == index && !it.over }
                SyncedLine(line, lit, settings.tap == LyricTap.Word) { word ->
                    if (isCurrent) player.seekTo(line.seekTarget(word, settings.lineDelayMs, settings.wordDelayMs))
                }
            }
        }
    }
}

/**
 * Keeps [line] in the middle, or once it is [over] the space under it; stands
 * aside for a while after a finger scrolls.
 */
@Composable
private fun Following(
    list: LazyListState,
    line: Int,
    over: Boolean,
) {
    var held by remember(list) { mutableStateOf(false) }
    val dragged by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) {
        if (dragged) {
            held = true
        } else if (held) {
            delay(HANDS_OFF_MS)
            held = false
        }
    }
    val context = LocalContext.current
    LaunchedEffect(list, line, over, held) {
        if (!held) list.centre(context, line.coerceAtLeast(0), over)
    }
}

private suspend fun LazyListState.centre(
    context: Context,
    index: Int,
    after: Boolean,
) {
    fun shown() = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (shown() == null) scrollToItem(index)
    // Once the line is the size it is now drawn at, lit or not.
    withFrameNanos {}
    val item = shown() ?: return
    val middle = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    val point = item.offset + if (after) item.size else item.size / 2
    FullRate.during(context) { animateScrollBy((point - middle).toFloat()) }
}

/**
 * [moment] is set only on the line being sung. [onTap] gets the word tapped,
 * if words are [tappable] and it was one of them, else null for the line.
 */
@Composable
private fun SyncedLine(
    line: LyricLine,
    moment: LyricMoment?,
    tappable: Boolean,
    onTap: (LyricWord?) -> Unit,
) {
    val waiting = Color.White.copy(alpha = WAITING)
    Text(
        if (line.text.isEmpty()) AnnotatedString("♪") else lineText(line, moment, onTap.takeIf { tappable }),
        style =
            if (moment != null) {
                MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.titleMedium
            },
        color = if (moment != null) Color.White else waiting,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clickable { onTap(null) }.padding(vertical = LineGap),
    )
}

/**
 * On the line being sung the words not reached yet stay dim. With [onWord],
 * each word takes its own taps.
 */
private fun lineText(
    line: LyricLine,
    moment: LyricMoment?,
    onWord: ((LyricWord) -> Unit)?,
): AnnotatedString {
    if (line.words.isEmpty() || (moment == null && onWord == null)) return AnnotatedString(line.text)
    return buildAnnotatedString {
        for ((index, word) in line.words.withIndex()) {
            val waiting = moment != null && index >= moment.words
            val style = if (waiting) SpanStyle(color = Color.White.copy(alpha = WAITING)) else SpanStyle()
            if (onWord == null) {
                withStyle(style) { append(word.text) }
            } else {
                withLink(LinkAnnotation.Clickable("word$index") { onWord(word) }) {
                    withStyle(style) { append(word.text) }
                }
            }
        }
    }
}

private val NOT_STARTED = LyricMoment(-1, 0)
private val Inset = 16.dp
private val LineGap = 8.dp
private val PlainGap = 2.dp
private const val SHADE = 0.5f
private const val WAITING = 0.45f
private const val TICK_MS = 50L
private const val HANDS_OFF_MS = 3000L
