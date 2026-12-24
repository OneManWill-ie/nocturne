package dev.nocturne.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** What a grip needs of the list it moves. */
private class Scrolled(
    val state: Any,
    val first: () -> Int,
    val jumpTo: suspend (Int) -> Unit,
)

/**
 * A grip to drag down the right edge of a long list. [labelAt] says where in the
 * list's order a row is; null where the order has nothing to say.
 */
@Composable
fun FastScroll(
    state: LazyListState,
    count: Int,
    labelAt: (Int) -> String?,
    modifier: Modifier = Modifier,
) {
    val scrolled = remember(state) { Scrolled(state, { state.firstVisibleItemIndex }, state::scrollToItem) }
    Grip(scrolled, count, labelAt, modifier)
}

@Composable
fun FastScroll(
    state: LazyGridState,
    count: Int,
    labelAt: (Int) -> String?,
    modifier: Modifier = Modifier,
) {
    val scrolled = remember(state) { Scrolled(state, { state.firstVisibleItemIndex }, state::scrollToItem) }
    Grip(scrolled, count, labelAt, modifier)
}

@Composable
private fun Grip(
    list: Scrolled,
    count: Int,
    labelAt: (Int) -> String?,
    modifier: Modifier,
) {
    if (count < MIN_ROWS) return
    val scope = rememberCoroutineScope()
    var dragged by remember { mutableStateOf<Float?>(null) }
    val position by remember(list, count) { derivedStateOf { list.first().toFloat() / (count - 1) } }
    BoxWithConstraints(modifier = modifier.fillMaxHeight().width(TouchWidth)) {
        val travel = maxHeight - GripHeight
        val fraction = (dragged ?: position).coerceIn(0f, 1f)
        Box(
            Modifier
                .fillMaxHeight()
                .width(TouchWidth)
                .pointerInput(list, count) {
                    fun jump(y: Float) {
                        val at = (y / size.height).coerceIn(0f, 1f)
                        dragged = at
                        scope.launch { list.jumpTo((at * (count - 1)).toInt()) }
                    }
                    detectVerticalDragGestures(
                        onDragStart = { jump(it.y) },
                        onDragEnd = { dragged = null },
                        onDragCancel = { dragged = null },
                    ) { change, _ -> jump(change.position.y) }
                },
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(y = travel * fraction)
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
            val label = labelAt((at * (count - 1)).toInt()) ?: return@let
            Bubble(label, Modifier.align(Alignment.TopEnd).offset(x = -TouchWidth - Gap, y = travel * at))
        }
    }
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

private const val MIN_ROWS = 40
private const val IDLE_ALPHA = 0.5f
private const val SHORT = 3
private val TouchWidth = 28.dp
private val GripWidth = 6.dp
private val GripHeight = 48.dp
private val BubbleSize = 64.dp
private val BubbleSide = 14.dp
private val Gap = 12.dp
