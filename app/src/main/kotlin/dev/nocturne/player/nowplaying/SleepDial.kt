package dev.nocturne.player.nowplaying

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A knob to wind a time on: once round is an hour, and each full hour leaves a
 * ring behind it.
 */
@Composable
fun SleepDial(
    minutes: Int,
    onChange: (Int) -> Unit,
) {
    val now by rememberUpdatedState(minutes)
    val change by rememberUpdatedState(onChange)
    val rim = MaterialTheme.colorScheme.outlineVariant
    val dot = MaterialTheme.colorScheme.onSurface
    Canvas(
        Modifier
            .size(DialSize)
            .semantics {
                contentDescription = "Minutes"
                progressBarRangeInfo = ProgressBarRangeInfo(now.toFloat(), 1f..MOST_DIAL_MINUTES)
                setProgress {
                    change(it.roundToInt().coerceIn(1, MOST_DIAL_MINUTES.toInt()))
                    true
                }
            }.pointerInput(Unit) {
                val centre = Offset(size.width / 2f, size.height / 2f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // Taken at once, so the dialog doesn't scroll instead.
                    down.consume()
                    var angle = angleOf(down.position - centre)
                    var wound = now.toFloat()
                    var turned = false
                    drag(down.id) {
                        it.consume()
                        val next = angleOf(it.position - centre)
                        wound = woundOn(wound, angle, next)
                        angle = next
                        turned = true
                        change(wound.roundToInt())
                    }
                    // A tap goes straight there, within the hour already wound.
                    if (!turned) change(tappedAt(now, angle))
                }
            },
    ) { dial(minutes, rim, dot) }
}

/** Degrees clockwise from the top. */
internal fun angleOf(from: Offset): Float {
    val degrees = Math.toDegrees(atan2(from.x.toDouble(), -from.y.toDouble())).toFloat()
    return (degrees + FULL_TURN) % FULL_TURN
}

/** [minutes] after the knob is turned from one angle to another, the short way round. */
internal fun woundOn(
    minutes: Float,
    from: Float,
    to: Float,
): Float {
    val turned = (to - from + FULL_TURN + HALF_TURN) % FULL_TURN - HALF_TURN
    return (minutes + turned / DEGREES_PER_MINUTE).coerceIn(1f, MOST_DIAL_MINUTES)
}

/** The time at [angle] in the same hour as [minutes]. */
internal fun tappedAt(
    minutes: Int,
    angle: Float,
): Int {
    val hours = (minutes - 1) / HOUR
    val past = (angle / DEGREES_PER_MINUTE).roundToInt().let { if (it == 0) HOUR else it }
    return (hours * HOUR + past).coerceAtMost(MOST_DIAL_MINUTES.toInt())
}

private fun DrawScope.dial(
    minutes: Int,
    rim: Color,
    dot: Color,
) {
    val knob = KnobRadius.toPx()
    drawCircle(rim, knob, style = Stroke(RimWidth.toPx()))
    val angle = Math.toRadians((minutes * DEGREES_PER_MINUTE).toDouble())
    val out = knob * DOT_OUT
    drawCircle(dot, DotRadius.toPx(), center + Offset((out * sin(angle)).toFloat(), (-out * cos(angle)).toFloat()))
    // From blue for a short time, through green, towards red for a long one.
    val colour = Color.hsv((BLUE_HUE - minutes).coerceAtLeast(0f), RING_STRENGTH, 1f)
    for (ring in 0..(minutes - 1) / HOUR) {
        val radius = knob + FirstRing.toPx() + ring * RingGap.toPx()
        val sweep = (minutes - ring * HOUR).coerceAtMost(HOUR) * DEGREES_PER_MINUTE
        for ((width, alpha) in listOf(GlowWidth to GLOW_ALPHA, RingWidth to 1f)) {
            drawArc(
                color = colour.copy(alpha = alpha),
                startAngle = TOP,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = center - Offset(radius, radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

const val MOST_DIAL_MINUTES = 240f

private const val HOUR = 60
private const val FULL_TURN = 360f
private const val HALF_TURN = 180f
private const val DEGREES_PER_MINUTE = 6f
private const val TOP = -90f
private const val DOT_OUT = 0.75f
private const val BLUE_HUE = 230f
private const val RING_STRENGTH = 0.9f
private const val GLOW_ALPHA = 0.25f
private val DialSize = 196.dp
private val KnobRadius = 54.dp
private val RimWidth = 2.dp
private val DotRadius = 5.dp
private val FirstRing = 11.dp
private val RingGap = 10.dp
private val RingWidth = 4.dp
private val GlowWidth = 9.dp
