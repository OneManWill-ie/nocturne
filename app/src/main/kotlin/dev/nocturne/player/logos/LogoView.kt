@file:Suppress("MatchingDeclarationName") // everything that draws or picks a logo

package dev.nocturne.player.logos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import dev.nocturne.library.browse.TrackGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * A logo ready to draw; [whiten] if it is too dark to see as it is. [ink] is
 * what it is drawn in, null for a picture with its own background.
 */
class Logo(
    val image: ImageBitmap,
    val whiten: Boolean,
    val ink: Ink?,
    /** How much of its box a drawing takes as an icon with nothing behind it. */
    val fill: Float = 1f,
) {
    /** Which way its drawing leans. */
    val light: Boolean? = ink?.let { it.brightness >= MIDDLE }

    /** Width over height, with any clear border cut off. */
    val aspect: Float = image.width.toFloat() / image.height
}

/** Logos already drawn, so a list doesn't read them again as it scrolls. */
internal object LogoCache {
    private class Kept(val logo: Logo?)

    private val kept =
        object : LruCache<String, Kept>(CACHE_BYTES) {
            override fun sizeOf(
                key: String,
                value: Kept,
            ): Int = value.logo?.let { it.image.width * it.image.height * PIXEL_BYTES } ?: PIXEL_BYTES
        }

    fun knows(key: String): Boolean = kept.get(key) != null

    fun get(key: String): Logo? = kept.get(key)?.logo

    fun put(
        key: String,
        logo: Logo?,
    ) {
        kept.put(key, Kept(logo))
    }
}

/**
 * The artist's logo where there is one and logos are on, and otherwise [name],
 * their name in words.
 */
@Composable
fun ArtistTitle(
    look: LogoLook,
    artist: String,
    height: Dp,
    alignment: Alignment = Alignment.CenterStart,
    name: @Composable () -> Unit,
) {
    val logo = look.logo
    if (logo != null) {
        LogoImage(logo, artist, Modifier.height(height), alignment)
    } else if (look.coming) {
        // Its room is held, so the name doesn't show only to be swapped out.
        Spacer(Modifier.height(height))
    } else {
        name()
    }
}

/** [plain] draws it in its own colours, however dark. */
@Composable
fun LogoImage(
    logo: Logo,
    artist: String,
    modifier: Modifier,
    alignment: Alignment,
    plain: Boolean = false,
) {
    Image(
        bitmap = logo.image,
        contentDescription = artist,
        contentScale = ContentScale.Fit,
        alignment = alignment,
        colorFilter = if (logo.whiten && !plain) ColorFilter.tint(Color.White) else null,
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * [listed] is for a long list of artists: what is already known is enough, and
 * nothing is looked up online or copied anywhere.
 */
@Composable
fun rememberLogo(
    artist: TrackGroup,
    musicRoot: String,
    listed: Boolean = false,
): Logo? = lookForLogo(artist, musicRoot, listed).logo

/** A search for a logo: the [logo] so far, and whether one may still be [coming]. */
class LogoLook(val logo: Logo?, val coming: Boolean)

@Composable
fun lookForLogo(
    artist: TrackGroup,
    musicRoot: String,
    listed: Boolean = false,
): LogoLook {
    val context = LocalContext.current
    val choices = remember(context) { LogoStore(context).load() }
    val key = listOf(artist.name, LogoShelf.version, musicRoot, choices.lighten).joinToString("\u0000")
    var logo by remember(artist.key) { mutableStateOf(LogoCache.get(key).takeIf { choices.show }) }
    var settled by remember(artist.key) { mutableStateOf(!choices.show || LogoCache.knows(key)) }
    LaunchedEffect(artist.key, key) {
        if (!choices.show) return@LaunchedEffect
        if (listed && LogoCache.knows(key)) {
            logo = LogoCache.get(key)
            settled = true
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            if (choices.save && !listed) keepWithMusic(context, artist, musicRoot)
            logo = load(context, artist, musicRoot, choices)
            LogoCache.put(key, logo)
            // Looked for online only when there is nothing here.
            val wanted = logo == null && choices.fetch && !listed && !LogoMisses(context).missed(artist.name)
            if (!wanted) {
                settled = true
            } else {
                // A slow connection shouldn't leave the page with no name on it.
                val patience =
                    launch {
                        delay(LOGO_PATIENCE_MS)
                        settled = true
                    }
                val fetched = fetchLogo(context, artist, choices)
                patience.cancel()
                // Found: not settled yet, the next look is the one that reads it.
                if (fetched) LogoShelf.changed() else settled = true
            }
        }
    }
    return LogoLook(logo, coming = logo == null && !settled)
}

private fun load(
    context: Context,
    artist: TrackGroup,
    musicRoot: String,
    choices: LogoChoices,
): Logo? {
    val file = LogoShelf.find(context, artist.name, artist.tracks.map { it.path }, musicRoot)
    return file?.let { readPicture(it, choices.lighten) }
}

/** The picture in [file] ready to draw, or null if it can't be read. */
internal fun readPicture(
    file: File,
    lighten: Boolean,
): Logo? {
    val bitmap = decoded(file) ?: return null
    // Judged before the clear border goes, which is part of what says it is a drawing on nothing.
    val pixels = samples(bitmap)
    val ink = inkOf(pixels)
    val drawn = trimmed(bitmap)
    val fill = if (ink == null) 1f else fillOf(drawn)
    return Logo(drawn.asImageBitmap(), lighten && darkOnClear(pixels), ink, fill)
}

/** [drawnFill] of a copy small enough to go over pixel by pixel. */
private fun fillOf(bitmap: Bitmap): Float {
    val shrink = minOf(1f, EDGE_SIZE.toFloat() / maxOf(bitmap.width, bitmap.height))
    val width = (bitmap.width * shrink).toInt().coerceAtLeast(1)
    val height = (bitmap.height * shrink).toInt().coerceAtLeast(1)
    val small = Bitmap.createScaledBitmap(bitmap, width, height, true)
    val pixels = IntArray(width * height)
    small.getPixels(pixels, 0, width, 0, 0, width, height)
    return drawnFill(pixels, width)
}

/** No larger than a screen is wide. */
private fun decoded(file: File): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= WIDEST) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
}

/** [bitmap] without the see-through space round it, so its size is the logo's. */
private fun trimmed(bitmap: Bitmap): Bitmap {
    if (!bitmap.hasAlpha()) return bitmap
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val area = drawnBounds(pixels, bitmap.width)
    return area?.let { Bitmap.createBitmap(bitmap, it.left, it.top, it.width, it.height) } ?: bitmap
}

/** A grid of the picture's pixels, enough to judge its colour by. */
private fun samples(bitmap: Bitmap): IntArray =
    IntArray(SAMPLES * SAMPLES) {
        val x = (it % SAMPLES) * bitmap.width / SAMPLES
        val y = (it / SAMPLES) * bitmap.height / SAMPLES
        bitmap.getPixel(x, y)
    }

private const val LOGO_PATIENCE_MS = 2_000L
private const val WIDEST = 1000
private const val SAMPLES = 48
private const val EDGE_SIZE = 128
private const val CACHE_BYTES = 24 * 1024 * 1024
private const val PIXEL_BYTES = 4
