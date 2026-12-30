package dev.nocturne.player.nowplaying

import android.content.Context
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.media3.common.Player
import dev.nocturne.player.ui.FullRate
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/**
 * The queue as swipeable pages: the neighbour follows the finger in, and one
 * swipe moves at most one track.
 */
@Suppress("LongParameterList") // one pager and how its pages look
@Composable
fun TrackPager(
    player: Player,
    nowPlaying: NowPlaying,
    modifier: Modifier = Modifier,
    /** Shapes a page [offset] places from the middle while it is swiped. */
    pageLayer: GraphicsLayerScope.(offset: Float) -> Unit = {},
    /** Passed in where something else moves with the swipe. */
    pager: PagerState = rememberTrackPager(nowPlaying),
    /** A finger on something else that turns these pages, through [turnsPages]. */
    elsewhere: InteractionSource? = null,
    page: @Composable (mediaId: String) -> Unit,
) {
    KeepInStep(pager, player, nowPlaying, elsewhere)

    HorizontalPager(state = pager, modifier = modifier, beyondViewportPageCount = 1) { index ->
        val mediaId =
            remember(index, nowPlaying.queueVersion) {
                if (index < player.mediaItemCount) player.getMediaItemAt(index).mediaId else ""
            }
        // Read in the layer block, so a swipe redraws without recomposing.
        // Worked out here: getOffsetDistanceInPages throws for a page the queue has just lost.
        Box(Modifier.graphicsLayer { pageLayer(index - pager.currentPage - pager.currentPageOffsetFraction) }) {
            page(mediaId)
        }
    }
}

/**
 * Lets a sideways swipe here turn [pager]'s pages, as one on the pages would.
 * [finger] is what [TrackPager] watches to know a swipe did it.
 */
@Composable
fun Modifier.turnsPages(
    pager: PagerState,
    finger: MutableInteractionSource,
): Modifier =
    scrollable(
        state = pager,
        orientation = Orientation.Horizontal,
        reverseDirection =
            ScrollableDefaults.reverseDirection(LocalLayoutDirection.current, Orientation.Horizontal, false),
        interactionSource = finger,
        flingBehavior = PagerDefaults.flingBehavior(pager),
    )

/** A page for every queued track, opening on the playing one. */
@Composable
fun rememberTrackPager(nowPlaying: NowPlaying): PagerState {
    val size by rememberUpdatedState(nowPlaying.queueSize)
    return rememberPagerState(initialPage = nowPlaying.index) { size }
}

/** What the pager is waiting on: coming to rest, or a new song to show. */
private data class Cue(val resting: Boolean, val playing: Int, val queueVersion: Int, val from: Int?)

/** What a finger has done to the pager. */
private class Finger {
    /** What was playing when it picked the pager up; null when none has since it last rested. */
    var from by mutableStateOf<Int?>(null)
    var held by mutableStateOf(false)
}

/**
 * A swipe changes the song as soon as it is let go, so that swiping on and on
 * doesn't leave the old one playing. Then, whenever the pager comes to rest, it
 * either plays what a finger left it on or shows what is playing, so the two
 * can't be left disagreeing. A song that changes while a finger is on it waits
 * for the finger to leave.
 */
@Composable
private fun KeepInStep(
    pager: PagerState,
    player: Player,
    nowPlaying: NowPlaying,
    elsewhere: InteractionSource?,
) {
    val context = LocalContext.current
    val finger = remember(pager) { Finger() }
    val playing by rememberUpdatedState(nowPlaying.index)
    val version by rememberUpdatedState(nowPlaying.queueVersion)

    LaunchedEffect(pager, player, elsewhere) {
        val own = pager.interactionSource.interactions
        val touches = elsewhere?.let { merge(own, it.interactions) } ?: own
        touches.collect { interaction ->
            if (interaction is DragInteraction.Start) finger.from = player.currentMediaItemIndex
            if (interaction is DragInteraction) finger.held = interaction is DragInteraction.Start
        }
    }
    // Pages of the old queue mean nothing in the new one.
    LaunchedEffect(nowPlaying.queueVersion) { finger.from = null }
    SkipWhenLetGo(pager, player, finger)
    LaunchedEffect(pager, player) {
        fun resting() = !finger.held && !pager.isScrollInProgress && abs(pager.currentPageOffsetFraction) < AT_REST
        snapshotFlow { Cue(resting(), playing, version, finger.from) }.collect {
            if (!resting()) return@collect
            val skipTo = swipedTo(finger.from, pager.currentPage, player)
            finger.from = null
            if (skipTo != null) {
                player.seekToDefaultPosition(skipTo)
            } else {
                // Its own scope: a finger interrupting the scroll must not end the watching.
                coroutineScope { launch { pager.follow(context, player.currentMediaItemIndex) } }
            }
        }
    }
}

/** Plays the page a let-go pager is making for, without waiting for it to get there. */
@Composable
private fun SkipWhenLetGo(
    pager: PagerState,
    player: Player,
    finger: Finger,
) {
    LaunchedEffect(pager, player) {
        fun position() = pager.currentPage + pager.currentPageOffsetFraction
        // A new touch cancels the wait, so only the last let-go counts.
        snapshotFlow { finger.held }.collectLatest { held ->
            if (held) return@collectLatest
            val released = position()
            val moved = snapshotFlow { position() }.first { abs(it - released) > AT_REST }
            val skipTo = swipedTo(finger.from, headingFor(released, moved), player) ?: return@collectLatest
            finger.from = skipTo
            player.seekToDefaultPosition(skipTo)
        }
    }
}

private fun swipedTo(
    from: Int?,
    page: Int,
    player: Player,
): Int? = swipedTo(from, page, player.currentMediaItemIndex, player.mediaItemCount)

/** The page a pager that was let go at [released] is making for, once it has [moved]. */
fun headingFor(
    released: Float,
    moved: Float,
): Int = if (moved > released) ceil(moved - AT_REST).toInt() else floor(moved + AT_REST).toInt()

/** The track a finger moved the pager to, or null when it should show the playing one. */
fun swipedTo(
    from: Int?,
    page: Int,
    playing: Int,
    count: Int,
): Int? = page.takeIf { from != null && it != from && it != playing && it < count }

private suspend fun PagerState.follow(
    context: Context,
    index: Int,
) {
    if (index == currentPage || index !in 0 until pageCount) return
    if (abs(index - currentPage) == 1) {
        FullRate.during(context) { animateScrollToPage(index) }
    } else {
        scrollToPage(index)
    }
}

private const val AT_REST = 0.01f
