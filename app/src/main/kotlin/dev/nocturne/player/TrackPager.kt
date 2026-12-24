package dev.nocturne.player

import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.pager.HorizontalPager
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
import androidx.media3.common.Player
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * The queue as swipeable pages: the neighbour follows the finger in, and one
 * swipe moves at most one track.
 */
@Composable
fun TrackPager(
    player: Player,
    nowPlaying: NowPlaying,
    modifier: Modifier = Modifier,
    /** Shapes a page [offset] places from the middle while it is swiped. */
    pageLayer: GraphicsLayerScope.(offset: Float) -> Unit = {},
    page: @Composable (mediaId: String) -> Unit,
) {
    val size by rememberUpdatedState(nowPlaying.queueSize)
    val pager = rememberPagerState(initialPage = nowPlaying.index) { size }
    KeepInStep(pager, player, nowPlaying)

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

/** What the pager is waiting on: coming to rest, or a new song to show. */
private data class Cue(val resting: Boolean, val playing: Int, val queueVersion: Int, val from: Int?)

/**
 * Whenever the pager comes to rest it either plays what a finger left it on or
 * shows what is playing, so the two can't be left disagreeing. A song that
 * changes while a finger is on it waits for the finger to leave.
 */
@Composable
private fun KeepInStep(
    pager: PagerState,
    player: Player,
    nowPlaying: NowPlaying,
) {
    val playing by rememberUpdatedState(nowPlaying.index)
    val version by rememberUpdatedState(nowPlaying.queueVersion)
    // Where a finger picked the pager up; null when none has moved it since it last rested.
    var from by remember { mutableStateOf<Int?>(null) }
    var held by remember { mutableStateOf(false) }

    LaunchedEffect(pager) {
        pager.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) from = from ?: pager.settledPage
            if (interaction is DragInteraction) held = interaction is DragInteraction.Start
        }
    }
    // Pages of the old queue mean nothing in the new one.
    LaunchedEffect(nowPlaying.queueVersion) { from = null }
    LaunchedEffect(pager, player) {
        fun resting() = !held && !pager.isScrollInProgress && abs(pager.currentPageOffsetFraction) < AT_REST
        snapshotFlow { Cue(resting(), playing, version, from) }.collect {
            if (!resting()) return@collect
            val skipTo = swipedTo(from, pager.currentPage, player.currentMediaItemIndex, player.mediaItemCount)
            from = null
            if (skipTo != null) {
                player.seekToDefaultPosition(skipTo)
            } else {
                // Its own scope: a finger interrupting the scroll must not end the watching.
                coroutineScope { launch { pager.follow(player.currentMediaItemIndex) } }
            }
        }
    }
}

/** The track a finger moved the pager to, or null when it should show the playing one. */
fun swipedTo(
    from: Int?,
    page: Int,
    playing: Int,
    count: Int,
): Int? = page.takeIf { from != null && it != from && it != playing && it < count }

private suspend fun PagerState.follow(index: Int) {
    if (index == currentPage || index !in 0 until pageCount) return
    if (abs(index - currentPage) == 1) animateScrollToPage(index) else scrollToPage(index)
}

private const val AT_REST = 0.01f
