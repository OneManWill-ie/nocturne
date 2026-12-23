package dev.nocturne.player

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import dev.nocturne.library.tags.ArtExtractor
import dev.nocturne.library.tags.FileTagSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Paths

/** Decoded covers, downsampled to the size they are drawn at. */
private object ArtCache {
    private const val CACHE_BYTES = 32 * 1024 * 1024

    private data class Key(val path: String, val sizePx: Int)

    private val bitmaps =
        object : LruCache<Key, Bitmap>(CACHE_BYTES) {
            override fun sizeOf(
                key: Key,
                value: Bitmap,
            ): Int = value.byteCount
        }

    fun cached(
        path: String,
        sizePx: Int,
    ): Bitmap? = bitmaps.get(Key(path, sizePx))

    suspend fun load(
        path: String,
        sizePx: Int,
    ): Bitmap? =
        cached(path, sizePx) ?: withContext(Dispatchers.IO) {
            // A missing or damaged picture is just "no art".
            runCatching { decode(path, sizePx) }.getOrNull()?.also { bitmaps.put(Key(path, sizePx), it) }
        }

    private fun decode(
        path: String,
        sizePx: Int,
    ): Bitmap? {
        val data = FileTagSource(Paths.get(path)).use(ArtExtractor::extract) ?: return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, options)
        var sample = 1
        while (minOf(options.outWidth, options.outHeight) / (sample * 2) >= sizePx) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        return BitmapFactory.decodeByteArray(data, 0, data.size, options)
    }
}

@Composable
fun rememberArt(
    path: String?,
    sizePx: Int,
): Bitmap? {
    var art by remember(path, sizePx) { mutableStateOf(path?.let { ArtCache.cached(it, sizePx) }) }
    LaunchedEffect(path, sizePx) {
        if (path != null) art = ArtCache.load(path, sizePx)
    }
    return art
}

/** Cover of the file at [path], or a note placeholder. */
@Composable
fun AlbumArt(
    path: String?,
    sizePx: Int,
    corner: Dp,
    modifier: Modifier = Modifier,
) {
    val art = rememberArt(path, sizePx)
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(corner))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (art == null) {
            Icon(Glyphs.Note, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Image(
                bitmap = art.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
