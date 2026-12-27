package dev.nocturne.player.art

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import kotlin.math.abs

/** How a cover sits when it is [offset] pages from the middle of the player. */
data class CoverPose(
    val tilt: Float,
    val turn: Float,
    /** How far down, as a share of the cover's height. */
    val drop: Float,
    val scale: Float,
    val alpha: Float,
)

/**
 * A cover-flow swipe: moving away, a cover tips outwards, turns its face to
 * the middle, sinks, shrinks and fades. [offset] is negative to the left.
 */
fun coverPose(offset: Float): CoverPose {
    val side = offset.coerceIn(-1f, 1f)
    val away = abs(side)
    return CoverPose(
        tilt = side * TILT_DEGREES,
        turn = -side * TURN_DEGREES,
        drop = away * DROP,
        scale = 1f - away * SHRINK,
        alpha = 1f - away * FADE,
    )
}

fun GraphicsLayerScope.pose(pose: CoverPose) {
    rotationZ = pose.tilt
    rotationY = pose.turn
    translationY = pose.drop * size.height
    scaleX = pose.scale
    scaleY = pose.scale
    alpha = pose.alpha
    cameraDistance = CAMERA * density
}

/** Widens past the parent's padding by [by] on each side. */
fun Modifier.bleed(by: Dp) =
    layout { measurable, constraints ->
        val extra = by.roundToPx()
        val wide = constraints.maxWidth + extra * 2
        val placed = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
        layout(constraints.maxWidth, placed.height) { placed.place(-extra, 0) }
    }

private const val TILT_DEGREES = 8f
private const val TURN_DEGREES = 40f
private const val DROP = 0.14f
private const val SHRINK = 0.2f
private const val FADE = 0.75f
private const val CAMERA = 12f
