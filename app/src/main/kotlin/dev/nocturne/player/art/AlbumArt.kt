package dev.nocturne.player.art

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
import dev.nocturne.library.tags.coverData
import dev.nocturne.player.ui.Glyphs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Paths
import java.util.concurrent.ConcurrentHashMap

/** Decoded covers, downsampled to the size they are drawn at. */
private object ArtCache {
    private const val CACHE_BYTES = 32 * 1024 * 1024

    private data class Key(val path: String, val sizePx: Int)

    // A few at a time: decoding a screenful of covers at once churns memory.
    private val decoders = Dispatchers.IO.limitedParallelism(2)

    // Files already found to have no picture, so scrolling doesn't reread them.
    private val artless = ConcurrentHashMap.newKeySet<String>()

    private val sizes = LargestSizes()

    private val bitmaps =
        object : LruCache<Key, Bitmap>(CACHE_BYTES) {
            override fun sizeOf(
                key: Key,
                value: Bitmap,
            ): Int = value.byteCount
        }

    /** Forgets every cover, after a change in where they come from. */
    fun clear() {
        artless.clear()
        sizes.clear()
        bitmaps.evictAll()
    }

    fun cached(
        path: String,
        sizePx: Int,
    ): Bitmap? = bitmaps.get(Key(path, sizePx))

    /** The cover at [sizePx], or at another size to show while that one is made. */
    fun standIn(
        path: String,
        sizePx: Int,
    ): Bitmap? = cached(path, sizePx) ?: sizes[path]?.let { cached(path, it) }

    suspend fun load(
        path: String,
        sizePx: Int,
    ): Bitmap? =
        cached(path, sizePx) ?: if (path in artless) {
            null
        } else {
            withContext(decoders) {
                // A missing or damaged picture is just "no art".
                val art = runCatching { decode(path, sizePx) }.getOrNull()
                if (art == null) {
                    artless.add(path)
                } else {
                    bitmaps.put(Key(path, sizePx), art)
                    sizes.note(path, sizePx)
                }
                art
            }
        }

    private fun decode(
        path: String,
        sizePx: Int,
    ): Bitmap? {
        val data = coverData(Paths.get(path)) ?: return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, options)
        var sample = 1
        while (minOf(options.outWidth, options.outHeight) / (sample * 2) >= sizePx) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        return BitmapFactory.decodeByteArray(data, 0, data.size, options)
    }

    fun cachedBackdrop(path: String): Bitmap? = cached(path, BACKDROP_KEY)

    /** A small, softened copy of the cover for use behind a screen. */
    suspend fun backdrop(path: String): Bitmap? =
        cached(path, BACKDROP_KEY) ?: load(path, BACKDROP_SOURCE_PX)?.let { source ->
            withContext(decoders) { soften(source).also { bitmaps.put(Key(path, BACKDROP_KEY), it) } }
        }

    private fun soften(source: Bitmap): Bitmap {
        val small = Bitmap.createScaledBitmap(source, BACKDROP_PX, BACKDROP_PX, true)
        val pixels = IntArray(BACKDROP_PX * BACKDROP_PX)
        small.getPixels(pixels, 0, BACKDROP_PX, 0, 0, BACKDROP_PX, BACKDROP_PX)
        val blurred = boxBlur(pixels, BACKDROP_PX, BACKDROP_PX, BLUR_RADIUS)
        return Bitmap.createBitmap(blurred, BACKDROP_PX, BACKDROP_PX, Bitmap.Config.ARGB_8888)
    }

    private const val BACKDROP_KEY = -1
    private const val BACKDROP_SOURCE_PX = 144
    private const val BACKDROP_PX = 48
    private const val BLUR_RADIUS = 6
}

fun forgetCovers() = ArtCache.clear()

/** The cover of the file at [path], about [sizePx] across; null if it has none. */
suspend fun coverBitmap(
    path: String,
    sizePx: Int,
): Bitmap? = ArtCache.load(path, sizePx)

/** The softened cover behind the screens, if it has been made already. */
fun cachedBackdrop(path: String): Bitmap? = ArtCache.cachedBackdrop(path)

suspend fun loadBackdrop(path: String): Bitmap? = ArtCache.backdrop(path)

/** The colour of the file's cover, or null without one. */
suspend fun loadCoverColour(path: String): Int? {
    val art = ArtCache.backdrop(path) ?: return null
    val pixels = IntArray(art.width * art.height)
    art.getPixels(pixels, 0, art.width, 0, 0, art.width, art.height)
    return coverColour(pixels)
}

@Composable
fun rememberArt(
    path: String?,
    sizePx: Int,
): Bitmap? {
    var art by remember(path, sizePx) { mutableStateOf(path?.let { ArtCache.standIn(it, sizePx) }) }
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
