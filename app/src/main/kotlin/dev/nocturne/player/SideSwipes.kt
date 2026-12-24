package dev.nocturne.player

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Where the preference for swiping back lives, among the library's. */
const val SWIPE_BACK = "swipe_back"

private val FarEnough = 72.dp

/** Whether a drag that moved by [dx] and [dy] went far enough, and level enough, to the right. */
fun goesBack(
    dx: Float,
    dy: Float,
    far: Float,
): Boolean = dx >= far && dx > abs(dy)

/**
 * Takes the sideways drags nothing inside wants, so that a swipe across a song
 * is not also a tap on it.
 */
fun Modifier.holdSideways(): Modifier {
    return pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume() } }
}

/** A swipe to the right anywhere calls [onBack]; does nothing when that is null. */
fun Modifier.swipeBack(onBack: (() -> Unit)?): Modifier =
    if (onBack == null) {
        this
    } else {
        pointerInput(onBack) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var dx = 0f
                var dy = 0f
                var ours = false
                while (true) {
                    // Ahead of the rows, so one that slides to be removed doesn't take it first.
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }?.takeIf { it.pressed } ?: break
                    dx = change.position.x - down.position.x
                    dy = change.position.y - down.position.y
                    // Gone up or down first: that is the list scrolling.
                    if (!ours && abs(dy) > viewConfiguration.touchSlop) return@awaitEachGesture
                    if (!ours) ours = dx > viewConfiguration.touchSlop
                    if (ours) change.consume()
                }
                if (ours && goesBack(dx, dy, FarEnough.toPx())) onBack()
            }
        }
    }
