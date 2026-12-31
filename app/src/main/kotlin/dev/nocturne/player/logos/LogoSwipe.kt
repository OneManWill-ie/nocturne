@file:Suppress("MatchingDeclarationName") // everything about going between logos with a finger

package dev.nocturne.player.logos

import android.content.Context
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.player.settings.Stores
import dev.nocturne.player.settings.current
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import java.io.File

/** Which two of an artist's logos are on screen part way through a swipe, and how far [across]. */
data class Blend(
    val from: Int,
    val to: Int,
    val across: Float,
) {
    /** A measure that differs between the logos, as it stands part way. */
    fun of(values: List<Float>): Float = values[from] + (values[to] - values[from]) * across
}

/**
 * Where a pager that goes round and round through [count] logos stands: on
 * [page], [offset] of a page (either way) from it.
 */
fun blendOf(
    page: Int,
    offset: Float,
    count: Int,
): Blend {
    // Kept apart from the page number, which is too large to add a fraction to.
    val first = if (offset < 0) page - 1 else page
    val across = if (offset < 0) 1 + offset else offset
    return Blend(Math.floorMod(first, count), Math.floorMod(first + 1, count), across)
}

/** The fewest pages to turn to get from logo [from] to logo [to] of [count]. */
fun turnsTo(
    from: Int,
    to: Int,
    count: Int,
): Int {
    val on = Math.floorMod(to - from, count)
    return if (on * 2 > count) on - count else on
}

/** An artist's logos, all read, and the pager that swipes between them. */
class LogoSwipe(
    val logos: List<Logo>,
    val pager: PagerState,
) {
    fun blend(): Blend = blendOf(pager.currentPage, pager.currentPageOffsetFraction, logos.size)

    fun on(page: Int): Int = Math.floorMod(page, logos.size)
}

/**
 * The swipe between [artist]'s logos; null when that is off, or until there are
 * two of them to go between. The logo left showing is the one kept.
 */
@Composable
fun rememberLogoSwipe(
    artist: TrackGroup,
    musicRoot: String,
): LogoSwipe? {
    val context = LocalContext.current
    val choices = Stores.logos.current()
    val wanted = choices.show && choices.several && choices.swipe
    return if (wanted) swipeOf(context, artist, musicRoot, choices.lighten) else null
}

@Composable
private fun swipeOf(
    context: Context,
    artist: TrackGroup,
    musicRoot: String,
    lighten: Boolean,
): LogoSwipe? {
    val paths = remember(artist.tracks) { artist.tracks.map { it.path } }
    var read by remember(artist.key) { mutableStateOf(emptyList<Pair<File, Logo>>()) }
    LaunchedEffect(artist.key, LogoShelf.version, musicRoot) {
        read =
            withContext(Dispatchers.IO) {
                LogoSet.all(context, artist.name, paths, musicRoot).mapNotNull { file ->
                    cachedPicture(file, lighten)?.let { file to it }
                }
            }
    }
    return if (read.size < 2) null else pagedOver(context, artist, musicRoot, paths, read)
}

@Composable
private fun pagedOver(
    context: Context,
    artist: TrackGroup,
    musicRoot: String,
    paths: List<String>,
    read: List<Pair<File, Logo>>,
): LogoSwipe {
    val showing =
        remember(artist.key, LogoShelf.version, musicRoot) {
            LogoSet.current(context, artist.name, paths, musicRoot)
        }
    val start = read.indexOfFirst { it.first == showing }.coerceAtLeast(0)
    val pager = rememberPagerState(read.size * LAPS / 2 + start) { read.size * LAPS }
    KeepsUp(context, artist, read, showing, pager)
    return LogoSwipe(read.map { it.second }, pager)
}

/** Keeps the choice of logo and the page showing the same, whichever of them moved. */
@Composable
private fun KeepsUp(
    context: Context,
    artist: TrackGroup,
    read: List<Pair<File, Logo>>,
    showing: File?,
    pager: PagerState,
) {
    val files by rememberUpdatedState(read.map { it.first })
    val kept by rememberUpdatedState(showing)
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { page ->
            val file = files[Math.floorMod(page, files.size)]
            if (file != kept) LogoSet.pick(context, artist.name, file)
        }
    }
    // Chosen another way, by Next logo or from the list of them: turn to it.
    LaunchedEffect(showing, read.size) {
        val wanted = files.indexOf(showing)
        if (wanted < 0 || pager.isScrollInProgress) return@LaunchedEffect
        val turns = turnsTo(Math.floorMod(pager.settledPage, files.size), wanted, files.size)
        if (turns != 0) pager.animateScrollToPage(pager.settledPage + turns)
    }
}

private fun cachedPicture(
    file: File,
    lighten: Boolean,
): Logo? {
    val key = listOf("file", file.path, file.lastModified(), lighten).joinToString("\u0000")
    if (!LogoCache.knows(key)) LogoCache.put(key, readPicture(file, lighten))
    return LogoCache.get(key)
}

/** Times round the logos there is room to swipe, either way. */
private const val LAPS = 1000
