package dev.nocturne.playback.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import dev.nocturne.library.tags.ArtExtractor
import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.playback.R
import java.nio.file.Paths

// Widgets travel between processes: a full-size cover would be refused.
private const val COVER_PX = 720
private const val CORNER_PART = 0.07f
private const val SHADE_FROM = 0.45f
private const val SHADE_COLOUR = 0xD9000000.toInt()
private const val EMPTY_COLOUR = 0xFF151517.toInt()
private const val NOTE_PART = 0.3f

/** The song's cover, no larger than a widget needs; null when it has none. */
fun widgetCover(path: String?): Bitmap? {
    if (path == null) return null
    // A missing or damaged picture is just "no art".
    return runCatching { FileTagSource(Paths.get(path)).use(ArtExtractor::extract)?.let(::decoded) }.getOrNull()
}

private fun decoded(data: ByteArray): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(data, 0, data.size, options)
    var sample = 1
    while (minOf(options.outWidth, options.outHeight) / (sample * 2) >= COVER_PX) sample *= 2
    options.inJustDecodeBounds = false
    options.inSampleSize = sample
    return BitmapFactory.decodeByteArray(data, 0, data.size, options)
}

/** The shape and finish of a picture for a widget. */
data class Frame(
    val width: Int,
    val height: Int,
    /** The whole cover inside the frame, rather than filling it. */
    val whole: Boolean = false,
    /** Darkened low down, under the words. */
    val shade: Boolean = false,
)

/** [cover] framed with rounded corners, or a note when there is none. */
fun framedCover(
    context: Context,
    cover: Bitmap?,
    frame: Frame,
): Bitmap {
    val width = frame.width
    val height = frame.height
    val flat = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(flat)
    canvas.drawColor(EMPTY_COLOUR)
    if (cover == null) {
        drawNote(context, canvas, width, height)
    } else {
        canvas.drawBitmap(cover, null, placed(cover, width, height, frame.whole), Paint(Paint.FILTER_BITMAP_FLAG))
    }
    if (frame.shade) {
        val paint = Paint()
        val from = height * SHADE_FROM
        paint.shader =
            LinearGradient(0f, from, 0f, height.toFloat(), Color.TRANSPARENT, SHADE_COLOUR, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, from, width.toFloat(), height.toFloat(), paint)
    }
    return rounded(flat)
}

/** Where the cover goes: centred, scaled to fit inside or to fill. */
private fun placed(
    cover: Bitmap,
    width: Int,
    height: Int,
    whole: Boolean,
): Rect {
    val across = width.toFloat() / cover.width
    val down = height.toFloat() / cover.height
    val scale = if (whole) minOf(across, down) else maxOf(across, down)
    val w = (cover.width * scale).toInt()
    val h = (cover.height * scale).toInt()
    val left = (width - w) / 2
    val top = (height - h) / 2
    return Rect(left, top, left + w, top + h)
}

private fun drawNote(
    context: Context,
    canvas: Canvas,
    width: Int,
    height: Int,
) {
    val note = context.getDrawable(R.drawable.widget_no_art) ?: return
    val side = (minOf(width, height) * NOTE_PART).toInt()
    val left = (width - side) / 2
    val top = (height - side) / 2
    note.setBounds(left, top, left + side, top + side)
    note.draw(canvas)
}

private fun rounded(flat: Bitmap): Bitmap {
    val out = Bitmap.createBitmap(flat.width, flat.height, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = BitmapShader(flat, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    val corner = minOf(flat.width, flat.height) * CORNER_PART
    Canvas(out).drawRoundRect(RectF(0f, 0f, flat.width.toFloat(), flat.height.toFloat()), corner, corner, paint)
    return out
}
