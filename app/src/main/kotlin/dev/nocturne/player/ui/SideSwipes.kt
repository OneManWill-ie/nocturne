package dev.nocturne.player.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Where the preference for swiping back lives, among the library's. */
const val SWIPE_BACK = "swipe_back"

private val FarEnough = 72.dp

/** Set while a finger that came down on something with sideways drags of its own is down. */
class SwipeGuard {
    var held = false
}

val LocalSwipeGuard = staticCompositionLocalOf { SwipeGuard() }

/** Keeps [guard] held while a finger is on this, so that swiping back leaves it be. */
fun Modifier.keepsSideways(guard: SwipeGuard): Modifier =
    pointerInput(guard) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            guard.held = true
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
            } finally {
                guard.held = false
            }
        }
    }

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

/** Whether a drag's first movement past [slop] is rightwards, rather than left, up or down. */
fun headsRight(
    dx: Float,
    dy: Float,
    slop: Float,
): Boolean = dx > slop && dx > abs(dy)

/**
 * For a row that only swipes to the left: a drag that sets off rightwards is
 * taken before the row or anything in it sees it, so it neither moves nor taps.
 */
fun Modifier.refuseRightSwipes(): Modifier {
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var ours = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }?.takeIf { it.pressed } ?: break
                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y
                val slop = viewConfiguration.touchSlop
                // Leftwards, or the list scrolling: not ours.
                val scrolling = abs(dy) > slop && abs(dy) >= abs(dx)
                if (!ours && (dx < -slop || scrolling)) return@awaitEachGesture
                ours = ours || headsRight(dx, dy, slop)
                if (ours) change.consume()
            }
        }
    }
}

/** A swipe to the right anywhere calls [onBack]; does nothing when that is null. */
fun Modifier.swipeBack(
    guard: SwipeGuard,
    onBack: (() -> Unit)?,
): Modifier =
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
                    // Something under the finger swipes sideways itself.
                    if (!ours && guard.held) return@awaitEachGesture
                    // Gone up or down first: that is the list scrolling.
                    if (!ours && abs(dy) > viewConfiguration.touchSlop) return@awaitEachGesture
                    if (!ours) ours = dx > viewConfiguration.touchSlop
                    if (ours) change.consume()
                }
                if (ours && goesBack(dx, dy, FarEnough.toPx())) onBack()
            }
        }
    }
