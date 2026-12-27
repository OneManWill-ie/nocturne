@file:Suppress("MagicNumber") // the colour ramp and where the ticks go

package dev.nocturne.player.info

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.nocturne.dsp.analysis.Spectrogram
import dev.nocturne.player.nowplaying.formatTime
import kotlin.math.ln

/** Level by time (across) and pitch (up), brighter for louder, for both sides or one. */
@Composable
fun SpectrogramView(
    picture: Spectrogram,
    seconds: Double,
) {
    var shown by remember { mutableIntStateOf(0) }
    val sides = picture.right?.let { listOf("L" to picture.left, "R" to it) }.orEmpty()
    val views = listOf("Both" to picture.both) + sides
    val values = views.getOrElse(shown) { views.first() }.second
    val image = remember(picture, values) { painted(picture, values).asImageBitmap() }
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    Column {
        Text("Spectrogram", style = MaterialTheme.typography.labelMedium, color = style.color)
        if (views.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                views.forEachIndexed { index, view ->
                    FilterChip(selected = index == shown, onClick = { shown = index }, label = { Text(view.first) })
                }
            }
        }
        Canvas(Modifier.fillMaxWidth().height(240.dp)) {
            val left = 32.dp.toPx()
            val area = Size(size.width - left - 44.dp.toPx(), size.height - 18.dp.toPx())
            drawImage(
                image,
                dstOffset = IntOffset(left.toInt(), 0),
                dstSize = IntSize(area.width.toInt(), area.height.toInt()),
                filterQuality = FilterQuality.Low,
            )
            pitches(picture, area, measurer, style)
            times(seconds, left, area, measurer, style)
            scale(left + area.width + 8.dp.toPx(), area.height, measurer, style)
        }
    }
}

private fun DrawScope.pitches(
    picture: Spectrogram,
    area: Size,
    measurer: TextMeasurer,
    style: TextStyle,
) {
    val octaves = ln(picture.highestHz / picture.lowestHz)
    for ((hz, name) in PITCHES) {
        if (hz >= picture.highestHz) continue
        val y = area.height * (1 - ln(hz / picture.lowestHz) / octaves).toFloat()
        val text = measurer.measure(name, style)
        drawText(text, topLeft = Offset(0f, (y - text.size.height / 2).coerceIn(0f, area.height - text.size.height)))
    }
}

private fun DrawScope.times(
    seconds: Double,
    left: Float,
    area: Size,
    measurer: TextMeasurer,
    style: TextStyle,
) {
    // Whole minutes, or a fraction of a short song, and never so many that they run together.
    val step = TIME_STEPS.firstOrNull { seconds / it <= 6 } ?: TIME_STEPS.last()
    var at = 0
    while (at <= seconds) {
        val text = measurer.measure(formatTime(at * 1000L), style)
        val x = left + area.width * (at / seconds).toFloat() - text.size.width / 2
        drawText(text, topLeft = Offset(x.coerceAtMost(left + area.width - text.size.width), area.height + 2.dp.toPx()))
        at += step
    }
}

private fun DrawScope.scale(
    x: Float,
    height: Float,
    measurer: TextMeasurer,
    style: TextStyle,
) {
    val bar = 8.dp.toPx()
    drawRect(Brush.verticalGradient(RAMP.reversed(), endY = height), Offset(x, 0f), Size(bar, height))
    for ((db, part) in listOf("0" to 0f, "-60" to 0.5f, "-120" to 1f)) {
        val text = measurer.measure(db, style)
        val y = (height * part - text.size.height / 2).coerceIn(0f, height - text.size.height)
        drawText(text, topLeft = Offset(x + bar + 3.dp.toPx(), y))
    }
}

/** A pixel per column and row, the lowest pitch at the bottom. */
private fun painted(
    picture: Spectrogram,
    values: FloatArray,
): Bitmap {
    val colours = IntArray(SHADES) { colour(it.toFloat() / (SHADES - 1)).toArgb() }
    val pixels = IntArray(picture.columns * picture.rows)
    for (x in 0 until picture.columns) {
        for (row in 0 until picture.rows) {
            val part = 1 + values[x * picture.rows + row] / 120f
            val shade = (part.coerceIn(0f, 1f) * (SHADES - 1)).toInt()
            pixels[(picture.rows - 1 - row) * picture.columns + x] = colours[shade]
        }
    }
    val width = picture.columns.coerceAtLeast(1)
    return if (pixels.isEmpty()) {
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    } else {
        Bitmap.createBitmap(pixels, width, picture.rows, Bitmap.Config.ARGB_8888)
    }
}

private fun colour(part: Float): Color {
    val at = part * (RAMP.size - 1)
    val below = at.toInt().coerceAtMost(RAMP.size - 2)
    return lerp(RAMP[below], RAMP[below + 1], at - below)
}

private const val SHADES = 256

/** Silence to full scale: black, violet, red, orange, pale yellow. */
private val RAMP =
    listOf(Color(0xFF000004), Color(0xFF3B0F70), Color(0xFFB5367A), Color(0xFFFB8761), Color(0xFFFCFDBF))

private val PITCHES =
    listOf(
        50.0 to "50",
        100.0 to "100",
        200.0 to "200",
        500.0 to "500",
        1000.0 to "1k",
        2000.0 to "2k",
        5000.0 to "5k",
        10_000.0 to "10k",
        20_000.0 to "20k",
    )

private val TIME_STEPS = listOf(1, 2, 5, 10, 30, 60, 120, 300, 600, 1800)
