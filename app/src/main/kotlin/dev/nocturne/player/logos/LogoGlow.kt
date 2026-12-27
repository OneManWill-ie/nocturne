@file:Suppress("MatchingDeclarationName") // the glow and everything that draws it

package dev.nocturne.player.logos

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/** A soft white copy of a logo's shape, [spread] pixels larger than the logo on every side. */
class Glow(val image: ImageBitmap, val spread: Int)

@Composable
fun rememberGlow(logo: Logo): Glow = remember(logo) { glowOf(logo.image.asAndroidBitmap()) }

private fun glowOf(logo: Bitmap): Glow {
    val spread = (logo.height * SPREAD).roundToInt().coerceAtLeast(1)
    val blur = Paint().apply { maskFilter = BlurMaskFilter(spread * SOFTNESS, BlurMaskFilter.Blur.NORMAL) }
    val offset = IntArray(2)
    val shape = logo.extractAlpha(blur, offset)
    val out = Bitmap.createBitmap(logo.width + spread * 2, logo.height + spread * 2, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val white = Paint().apply { color = android.graphics.Color.WHITE }
    // Twice over, or it is too faint close to the lines.
    repeat(2) { canvas.drawBitmap(shape, spread + offset[0].toFloat(), spread + offset[1].toFloat(), white) }
    shape.recycle()
    return Glow(out.asImageBitmap(), spread)
}

/** Draws [glow] behind a box that [logo] fills. */
fun Modifier.glowing(
    logo: Logo,
    glow: Glow?,
): Modifier {
    if (glow == null) return this
    return drawBehind {
        val scale = size.width / logo.image.width
        val out = (glow.spread * scale).roundToInt()
        drawImage(
            glow.image,
            dstOffset = IntOffset(-out, -out),
            dstSize = IntSize(size.width.roundToInt() + out * 2, size.height.roundToInt() + out * 2),
        )
    }
}

private const val SPREAD = 0.14f
private const val SOFTNESS = 0.6f
