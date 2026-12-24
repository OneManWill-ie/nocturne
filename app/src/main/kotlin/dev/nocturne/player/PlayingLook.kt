package dev.nocturne.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlin.math.PI
import kotlin.math.sin

/** How the queue marks the song it is on: moving bars, a filling row, or both. */
class PlayingLook(
    val player: Player,
    val moving: Boolean,
    val bars: Boolean,
    val fill: Boolean,
)

/** How tall bar [bar] stands, as a share of the most, [turn] of the way through a cycle. */
fun barHeight(
    turn: Float,
    bar: Int,
): Float {
    val wave = sin((turn * BEATS[bar] + bar * APART) * 2 * PI).toFloat()
    return SHORTEST + (1f - SHORTEST) * (wave + 1f) / 2f
}

/** Three bars over a darkened cover. Paused, they hold still where they are uneven. */
@Composable
fun PlayingBars(
    moving: Boolean,
    corner: Dp,
    modifier: Modifier = Modifier,
) {
    val turn = if (moving) turning() else null
    Canvas(modifier.background(Color.Black.copy(alpha = VEIL), RoundedCornerShape(corner))) {
        val wide = BarWidth.toPx()
        val apart = wide + BarGap.toPx()
        val most = BarTallest.toPx()
        val left = (size.width - apart * BEATS.size + BarGap.toPx()) / 2
        val foot = (size.height + most) / 2
        for (bar in BEATS.indices) {
            // Read while drawing, so the animation redraws without recomposing.
            val tall = most * barHeight(turn?.value ?: 0f, bar)
            drawRect(Color.White, Offset(left + apart * bar, foot - tall), Size(wide, tall))
        }
    }
}

@Composable
private fun turning(): State<Float> =
    rememberInfiniteTransition(label = "bars").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(CYCLE_MS, easing = LinearEasing)),
        label = "turn",
    )

/** Washes the row from the left as far as the song has played, with a line along its foot. */
fun Modifier.playedSoFar(
    progress: State<Progress>,
    wash: Color,
    line: Color,
): Modifier =
    drawBehind {
        val width = size.width * progress.value.fraction
        val thick = LineThickness.toPx()
        drawRect(wash, size = Size(width, size.height))
        drawRect(line, Offset(0f, size.height - thick), Size(width, thick))
    }

/** The time gone by and the whole length, in place of the length alone. */
@Composable
fun PlayedOfLength(
    progress: State<Progress>,
    lengthMs: Long,
) {
    // Recomposes once a second, however often the position is read.
    val played by remember(progress) { derivedStateOf { formatTime(progress.value.positionMs) } }
    Text(
        text = "$played / ${formatTime(lengthMs)}",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

// Whole numbers, so that every bar is back where it began when the cycle restarts.
@Suppress("MagicNumber") // beats to a cycle, one for each bar
private val BEATS = intArrayOf(2, 3, 1)
private const val APART = 0.33f
private const val SHORTEST = 0.25f
private const val VEIL = 0.55f
private const val CYCLE_MS = 1600
private val BarWidth = 4.dp
private val BarGap = 3.dp
private val BarTallest = 20.dp
private val LineThickness = 3.dp
