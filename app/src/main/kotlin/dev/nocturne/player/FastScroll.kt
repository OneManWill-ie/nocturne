package dev.nocturne.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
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

/** The alphabet grip: drag the right edge to jump through a long list. */
@Composable
fun FastScroll(
    state: LazyListState,
    count: Int,
    labelAt: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    if (count < MIN_ROWS) return
    val scope = rememberCoroutineScope()
    var dragged by remember { mutableStateOf<Float?>(null) }
    val scrolled by remember(count) {
        derivedStateOf { state.firstVisibleItemIndex.toFloat() / (count - 1) }
    }
    BoxWithConstraints(modifier = modifier.fillMaxHeight().width(TouchWidth)) {
        val travel = maxHeight - GripHeight
        val fraction = dragged ?: scrolled
        Box(
            Modifier
                .fillMaxHeight()
                .width(TouchWidth)
                .pointerInput(count) {
                    fun jump(y: Float) {
                        val at = (y / size.height).coerceIn(0f, 1f)
                        dragged = at
                        scope.launch { state.scrollToItem((at * (count - 1)).toInt()) }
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
        dragged?.let {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = -TouchWidth - Bubble / 2, y = travel * it)
                    .size(Bubble)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    labelAt((it * (count - 1)).toInt()),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

private const val MIN_ROWS = 40
private const val IDLE_ALPHA = 0.5f
private val TouchWidth = 28.dp
private val GripWidth = 6.dp
private val GripHeight = 48.dp
private val Bubble = 64.dp
