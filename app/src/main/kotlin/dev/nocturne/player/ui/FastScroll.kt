package dev.nocturne.player.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** What a grip needs of the list it moves. */
private class Scrolled(
    val state: ScrollableState,
    val rows: () -> List<ShownRow>,
    val view: () -> IntRange,
    val total: () -> Int,
    val jumpTo: suspend (index: Int, offset: Int) -> Unit,
)

/**
 * A grip to drag down the right edge of a list, there whenever the list has
 * anywhere to go. [labelAt] says where in the list's order a row is; null where
 * the order has nothing to say.
 */
@Composable
fun FastScroll(
    state: LazyListState,
    modifier: Modifier = Modifier,
    labelAt: (Int) -> String? = { null },
) {
    val scrolled =
        remember(state) {
            Scrolled(
                state,
                rows = { state.layoutInfo.visibleItemsInfo.map { ShownRow(it.index, it.offset, it.size) } },
                view = { state.layoutInfo.run { viewportStartOffset..viewportEndOffset } },
                total = { state.layoutInfo.totalItemsCount },
                jumpTo = state::scrollToItem,
            )
        }
    Grip(scrolled, labelAt, modifier)
}

@Composable
fun FastScroll(
    state: LazyGridState,
    modifier: Modifier = Modifier,
    labelAt: (Int) -> String? = { null },
) {
    val scrolled =
        remember(state) {
            Scrolled(
                state,
                rows = { state.layoutInfo.visibleItemsInfo.map { ShownRow(it.index, it.offset.y, it.size.height) } },
                view = { state.layoutInfo.run { viewportStartOffset..viewportEndOffset } },
                total = { state.layoutInfo.totalItemsCount },
                jumpTo = state::scrollToItem,
            )
        }
    Grip(scrolled, labelAt, modifier)
}

/** A list with a grip. Takes no more height than its rows unless [modifier] says. */
@Composable
fun GrippedColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: LazyListScope.() -> Unit,
) {
    Box(modifier) {
        LazyColumn(Modifier.fillMaxWidth(), state, contentPadding, content = content)
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) { FastScroll(state) }
    }
}

@Composable
private fun Grip(
    list: Scrolled,
    labelAt: (Int) -> String?,
    modifier: Modifier,
) {
    val scrolls by remember(list) { derivedStateOf { list.state.canScrollForward || list.state.canScrollBackward } }
    if (!scrolls) return
    val scope = rememberCoroutineScope()
    var dragged by remember { mutableStateOf<Float?>(null) }
    val position by remember(list) { derivedStateOf { offView(list.rows(), list.view(), list.total()).place } }
    val buzz = rememberLetterBuzz(labelAt)
    BoxWithConstraints(modifier = modifier.fillMaxHeight().width(TouchWidth)) {
        val travel = maxHeight - GripHeight
        Box(
            Modifier
                .fillMaxHeight()
                .width(TouchWidth)
                .pointerInput(list) {
                    fun jump(y: Float) {
                        val at = (y / size.height).coerceIn(0f, 1f)
                        dragged = at
                        buzz.at((at * (list.total() - 1)).toInt())
                        val to = jumpFor(list.rows(), list.view(), list.total(), at)
                        scope.launch { list.jumpTo(to.index, to.offset) }
                    }
                    val release = {
                        dragged = null
                        buzz.release()
                    }
                    detectVerticalDragGestures(
                        onDragStart = { jump(it.y) },
                        onDragEnd = release,
                        onDragCancel = release,
                    ) { change, _ -> jump(change.position.y) }
                },
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                // Read while placing, so that scrolling needn't redraw the rest.
                .offset { IntOffset(0, (travel.toPx() * (dragged ?: position).coerceIn(0f, 1f)).roundToInt()) }
                .size(GripWidth, GripHeight)
                .background(
                    if (dragged == null) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = IDLE_ALPHA)
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    RoundedCornerShape(GripWidth),
                ),
        )
        dragged?.let { at ->
            val label = labelAt((at * (list.total() - 1)).toInt()) ?: return@let
            Bubble(label, Modifier.align(Alignment.TopEnd).offset(x = -TouchWidth - Gap, y = travel * at))
        }
    }
}

/** Buzzes as the grip reaches a row whose label differs from the last one's. */
private class Buzzer(
    private val context: Context,
    private val labelAt: State<(Int) -> String?>,
) {
    private var last: String? = null

    fun at(row: Int) {
        val label = labelAt.value(row)
        if (reachesNewLetter(last, label)) {
            LetterBuzz.saved(context).play(context)
        }
        last = label
    }

    fun release() {
        last = null
    }
}

@Composable
private fun rememberLetterBuzz(labelAt: (Int) -> String?): Buzzer {
    val context = LocalContext.current
    // The order can change under a grip that stays on screen.
    val latest = rememberUpdatedState(labelAt)
    return remember(context) { Buzzer(context, latest) }
}

/** As wide as what it says, which may be a letter or a month and year. */
@Composable
private fun Bubble(
    label: String,
    modifier: Modifier,
) {
    val style = MaterialTheme.typography
    Box(
        modifier
            // Wider than the grip's own strip, which would otherwise squeeze it.
            .wrapContentSize(Alignment.TopEnd, unbounded = true)
            .defaultMinSize(BubbleSize, BubbleSize)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .padding(horizontal = BubbleSide),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = if (label.length > SHORT) style.titleMedium else style.headlineMedium,
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1,
        )
    }
}

private const val IDLE_ALPHA = 0.5f
private const val SHORT = 3

/** What rows with something to drag at their right end leave clear for the grip. */
val GripRoom = 16.dp
private val TouchWidth = 28.dp
private val GripWidth = 6.dp
private val GripHeight = 48.dp
private val BubbleSize = 64.dp
private val BubbleSide = 14.dp
private val Gap = 12.dp
