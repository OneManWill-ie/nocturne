package dev.nocturne.player.ui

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** How near an end of the list a held row has to be for the list to move. */
private val EdgeZone = 56.dp

/** The most the list moves in a frame, in rows: a whole one could take the held row's slot off the screen. */
private const val MOST_OF_A_ROW = 0.75f
private const val NANOS_A_SECOND = 1_000_000_000f

/** Drag-to-reorder for a LazyColumn: rows swap live, the move is reported once on drop. */
class Reorder(
    private val list: LazyListState,
    private val swap: (from: Int, to: Int) -> Unit,
    private val drop: (from: Int, to: Int) -> Unit,
    /** Rows above this one are headings: nothing is dragged in among them. */
    private val first: Int,
    private val edges: EdgeScroll,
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

    /** The middle of the row as picked up, and how far the finger has taken it since. */
    private var grabbed = 0f
    private var travel = 0f

    fun start(at: Int) {
        index = at
        origin = at
        offset = 0f
        travel = 0f
        val row = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == at }
        grabbed = if (row == null) 0f else row.offset + row.size / 2f
        edges.reset()
    }

    /** The finger has moved. */
    fun drag(deltaY: Float) {
        travel += deltaY
        move(deltaY)
    }

    /** The row has moved against its slot, by the finger or by the list scrolling under it. */
    private fun move(deltaY: Float) {
        offset += deltaY
        val from = index ?: return
        val visible = list.layoutInfo.visibleItemsInfo
        visible.firstOrNull { it.index == from }?.let { swapIfPassed(it, visible) }
    }

    private fun swapIfPassed(
        dragged: LazyListItemInfo,
        visible: List<LazyListItemInfo>,
    ) {
        val info = list.layoutInfo
        // Held past an end of the list, the row still goes to the slot at that end.
        val centre =
            (dragged.offset + offset + dragged.size / 2)
                .coerceIn(info.viewportStartOffset.toFloat(), info.viewportEndOffset - 1f)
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

    /** How far to scroll for a frame of [seconds] with the row where it is. */
    private fun edgeStep(seconds: Float): Float {
        val info = list.layoutInfo
        val row = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return 0f
        val view = info.viewportStartOffset.toFloat()..info.viewportEndOffset.toFloat()
        val most = row.size * MOST_OF_A_ROW
        return edges.step(grabbed + travel, view, travel, seconds).coerceIn(-most, most)
    }

    suspend fun autoScroll() {
        var last = withFrameNanos { it }
        while (index != null) {
            val now = withFrameNanos { it }
            val step = edgeStep((now - last) / NANOS_A_SECOND)
            last = now
            if (step != 0f) move(list.scrollBy(step))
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
    val context = LocalContext.current
    val density = LocalDensity.current
    val edges =
        remember(context, density) {
            with(density) { EdgeScroll(EdgeZone.toPx(), DragSpeed.saved(context).dpPerSecond.dp.toPx()) }
        }
    val reorder = remember(list, swap, drop, edges) { Reorder(list, swap, drop, fixed, edges) }
    LaunchedEffect(reorder, reorder.index != null) { reorder.autoScroll() }
    return reorder
}
