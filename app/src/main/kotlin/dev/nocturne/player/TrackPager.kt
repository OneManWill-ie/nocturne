package dev.nocturne.player

import androidx.compose.foundation.interaction.collectIsDraggedAsState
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
    // Only a finger may change the track; programmatic scrolls must not.
    var swiped by remember { mutableStateOf(false) }
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) swiped = true }

    LaunchedEffect(nowPlaying.index, nowPlaying.queueVersion) {
        swiped = false
        pager.follow(nowPlaying.index)
    }
    LaunchedEffect(pager, player) {
        snapshotFlow { pager.settledPage }.collect { settled ->
            val moved = settled != player.currentMediaItemIndex && settled < player.mediaItemCount
            if (swiped && moved) player.seekToDefaultPosition(settled)
            swiped = false
        }
    }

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

private suspend fun PagerState.follow(index: Int) {
    if (index == currentPage || index !in 0 until pageCount) return
    if (abs(index - currentPage) == 1) animateScrollToPage(index) else scrollToPage(index)
}
