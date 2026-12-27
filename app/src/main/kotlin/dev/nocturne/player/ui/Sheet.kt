package dev.nocturne.player.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How far a slow drag must travel to flip a sheet. */
private const val SNAP_FRACTION = 0.25f
private val FlingVelocity = 400.dp

/**
 * Where a released sheet ends up. A fling wins; a slow drag flips the sheet
 * once it has travelled a quarter of the way. [velocityY] is positive downwards.
 */
fun openAfterRelease(
    fraction: Float,
    velocityY: Float,
    wasOpen: Boolean,
    flingVelocity: Float,
): Boolean =
    when {
        velocityY < -flingVelocity -> true
        velocityY > flingVelocity -> false
        wasOpen -> fraction > 1f - SNAP_FRACTION
        else -> fraction > SNAP_FRACTION
    }

/** A full-screen sheet that rises from the bottom and follows the finger. */
class SheetState(
    initiallyOpen: Boolean,
    private val scope: CoroutineScope,
) {
    /** 0 = off screen, 1 = fully open. */
    var fraction by mutableFloatStateOf(if (initiallyOpen) 1f else 0f)
        private set
    var isOpen by mutableStateOf(initiallyOpen)
        private set
    var heightPx = 1f
    private var settling: Job? = null

    fun dragBy(deltaY: Float) {
        settling?.cancel()
        fraction = (fraction - deltaY / heightPx).coerceIn(0f, 1f)
    }

    fun release(
        velocityY: Float,
        flingVelocity: Float,
    ) = show(openAfterRelease(fraction, velocityY, isOpen, flingVelocity), velocityY)

    fun show(
        open: Boolean,
        velocityY: Float = 0f,
    ) {
        isOpen = open
        settling?.cancel()
        settling =
            scope.launch {
                animate(
                    initialValue = fraction,
                    targetValue = if (open) 1f else 0f,
                    initialVelocity = -velocityY / heightPx,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.001f),
                ) { value, _ -> fraction = value.coerceIn(0f, 1f) }
            }
    }
}

@Composable
fun rememberSheetState(): SheetState {
    val scope = rememberCoroutineScope()
    var saved by rememberSaveable { mutableStateOf(false) }
    val state = remember { SheetState(saved, scope) }
    SideEffect { saved = state.isOpen }
    return state
}

/** Dragging here moves [sheet]. */
@Composable
fun Modifier.sheetDrag(sheet: SheetState): Modifier {
    val fling = with(LocalDensity.current) { FlingVelocity.toPx() }
    return draggable(
        state = rememberDraggableState { sheet.dragBy(it) },
        orientation = Orientation.Vertical,
        onDragStopped = { sheet.release(it, fling) },
    )
}

/** Now Playing: dragging down closes [player], dragging up pulls [queue] in. */
@Composable
fun Modifier.playerDrag(
    player: SheetState,
    queue: SheetState,
): Modifier {
    val fling = with(LocalDensity.current) { FlingVelocity.toPx() }
    return draggable(
        state =
            rememberDraggableState { delta ->
                val pullingQueue = queue.fraction > 0f || (player.fraction >= 1f && delta < 0f)
                if (pullingQueue) queue.dragBy(delta) else player.dragBy(delta)
            },
        orientation = Orientation.Vertical,
        onDragStopped = { velocity ->
            val sheet = if (queue.fraction > 0f) queue else player
            sheet.release(velocity, fling)
        },
    )
}

/** A list inside [sheet]: pulling down once it is at its top closes the sheet. */
@Composable
fun Modifier.sheetScroll(sheet: SheetState): Modifier {
    val fling = with(LocalDensity.current) { FlingVelocity.toPx() }
    return nestedScroll(remember(sheet, fling) { SheetScroll(sheet, fling) })
}

private class SheetScroll(
    private val sheet: SheetState,
    private val fling: Float,
) : NestedScrollConnection {
    // Once the sheet is moving, it takes an upward drag back before the list does.
    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset =
        if (source == NestedScrollSource.UserInput && sheet.fraction < 1f && available.y < 0f) {
            drag(available.y)
        } else {
            Offset.Zero
        }

    // Only the finger moves it: a flick that runs into the top stays in the list.
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = if (source == NestedScrollSource.UserInput && available.y > 0f) drag(available.y) else Offset.Zero

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (sheet.fraction >= 1f) return Velocity.Zero
        sheet.release(available.y, fling)
        return available
    }

    private fun drag(deltaY: Float): Offset {
        sheet.dragBy(deltaY)
        return Offset(0f, deltaY)
    }
}

/**
 * Hosts [content] while the sheet is on screen. [gestures] sits on a box that
 * does not move, so a drag is not measured against the thing it is moving.
 */
@Composable
fun Sheet(
    state: SheetState,
    gestures: Modifier,
    content: @Composable () -> Unit,
) {
    val visible by remember(state) { derivedStateOf { state.isOpen || state.fraction > 0f } }
    if (!visible) return
    Box(modifier = Modifier.fillMaxSize().then(gestures)) {
        Box(modifier = Modifier.fillMaxSize().graphicsLayer { translationY = (1f - state.fraction) * size.height }) {
            content()
        }
    }
}
