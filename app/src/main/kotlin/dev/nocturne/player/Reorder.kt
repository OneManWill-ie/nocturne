package dev.nocturne.player

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos

private const val EDGE_SCROLL_PX = 18f

/** Drag-to-reorder for a LazyColumn: rows swap live, the move is reported once on drop. */
class Reorder(
    private val list: LazyListState,
    private val swap: (from: Int, to: Int) -> Unit,
    private val drop: (from: Int, to: Int) -> Unit,
    /** Rows above this one are headings: nothing is dragged in among them. */
    private val first: Int = 0,
) {
    /** Current index of the row being dragged. */
    var index by mutableStateOf<Int?>(null)
        private set

    /** How far the dragged row is drawn from its slot. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** Where the dragged row started. */
    var origin = 0
        private set

    fun start(at: Int) {
        index = at
        origin = at
        offset = 0f
    }

    fun drag(deltaY: Float) {
        offset += deltaY
        val from = index ?: return
        val visible = list.layoutInfo.visibleItemsInfo
        visible.firstOrNull { it.index == from }?.let { swapIfPassed(it, visible) }
    }

    private fun swapIfPassed(
        dragged: LazyListItemInfo,
        visible: List<LazyListItemInfo>,
    ) {
        val centre = dragged.offset + offset + dragged.size / 2
        val target =
            visible.firstOrNull {
                it.index >= first && it.index != dragged.index &&
                    centre >= it.offset && centre < it.offset + it.size
            } ?: return
        // Keep the list still when the first visible row is one of the pair.
        list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        swap(dragged.index, target.index)
        offset += dragged.offset - target.offset
        index = target.index
    }

    fun end() {
        val to = index ?: return
        if (to != origin) drop(origin, to)
        index = null
        offset = 0f
    }

    /** Scroll step while the dragged row is pushed against an edge. */
    fun edgeScroll(): Float {
        val info = list.layoutInfo
        val dragged = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return 0f
        val top = dragged.offset + offset
        return when {
            top < info.viewportStartOffset && offset < 0f -> -EDGE_SCROLL_PX
            top + dragged.size > info.viewportEndOffset && offset > 0f -> EDGE_SCROLL_PX
            else -> 0f
        }
    }

    suspend fun autoScroll() {
        while (index != null) {
            val step = edgeScroll()
            if (step != 0f) drag(list.scrollBy(step))
            withFrameNanos {}
        }
    }
}

/**
 * Where the row that was at [index] sits while the row from [from] is held at
 * [to]. Anything that belongs to a row, not to a place, has to move with it.
 */
fun indexAfterMove(
    index: Int,
    from: Int,
    to: Int,
): Int =
    when {
        index == from -> to
        index in (from + 1)..to -> index - 1
        index in to until from -> index + 1
        else -> index
    }

@Composable
fun rememberReorder(
    list: LazyListState,
    swap: (Int, Int) -> Unit,
    drop: (Int, Int) -> Unit,
    fixed: Int = 0,
): Reorder {
    val reorder = remember(list, swap, drop) { Reorder(list, swap, drop, fixed) }
    LaunchedEffect(reorder, reorder.index != null) { reorder.autoScroll() }
    return reorder
}
