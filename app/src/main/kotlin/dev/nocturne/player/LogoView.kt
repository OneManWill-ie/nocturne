@file:Suppress("MatchingDeclarationName") // everything that draws or picks a logo

package dev.nocturne.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import kotlinx.coroutines.withContext
import java.io.File

/** A logo ready to draw; [whiten] if it is too dark to see as it is. */
class Logo(val image: ImageBitmap, val whiten: Boolean)

/**
 * The artist's logo where there is one and logos are on, and otherwise [name],
 * their name in words.
 */
@Composable
fun ArtistTitle(
    artist: TrackGroup,
    musicRoot: String,
    height: Dp,
    alignment: Alignment = Alignment.CenterStart,
    name: @Composable () -> Unit,
) {
    val logo = rememberLogo(artist, musicRoot)
    if (logo == null) {
        name()
    } else {
        Image(
            bitmap = logo.image,
            contentDescription = artist.name,
            contentScale = ContentScale.Fit,
            alignment = alignment,
            colorFilter = if (logo.whiten) ColorFilter.tint(Color.White) else null,
            modifier = Modifier.height(height).fillMaxWidth(),
        )
    }
}

@Composable
private fun rememberLogo(
    artist: TrackGroup,
    musicRoot: String,
): Logo? {
    val context = LocalContext.current
    val choices = remember(context) { LogoStore(context).load() }
    var logo by remember(artist.key) { mutableStateOf<Logo?>(null) }
    LaunchedEffect(artist.key, LogoShelf.version, musicRoot) {
        if (!choices.show) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            if (choices.save) keepWithMusic(context, artist, musicRoot)
            logo = load(context, artist, musicRoot, choices)
            // Looked for online only when there is nothing here.
            if (logo == null && choices.fetch && fetchLogo(context, artist, choices)) LogoShelf.changed()
        }
    }
    return logo
}

private fun load(
    context: Context,
    artist: TrackGroup,
    musicRoot: String,
    choices: LogoChoices,
): Logo? {
    val file = LogoShelf.find(context, artist.name, artist.tracks.map { it.path }, musicRoot)
    val bitmap = file?.let(::decoded) ?: return null
    return Logo(bitmap.asImageBitmap(), choices.lighten && darkOnClear(samples(bitmap)))
}

/** No larger than a screen is wide. */
private fun decoded(file: File): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= WIDEST) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
}

/** A grid of the picture's pixels, enough to judge its colour by. */
private fun samples(bitmap: Bitmap): IntArray =
    IntArray(SAMPLES * SAMPLES) {
        val x = (it % SAMPLES) * bitmap.width / SAMPLES
        val y = (it / SAMPLES) * bitmap.height / SAMPLES
        bitmap.getPixel(x, y)
    }

/**
 * Whether the pixels (ARGB) are a dark drawing on a clear background. A picture
 * with its own background is left alone, however dark.
 */
fun darkOnClear(pixels: IntArray): Boolean {
    val solid = pixels.filter { (it ushr ALPHA) > HALF }
    if (solid.isEmpty() || solid.size > pixels.size * MOSTLY_SOLID) return false
    val light = solid.sumOf(::brightness)
    return light / solid.size < DARK
}

/** How light a colour looks, out of 255. */
private fun brightness(argb: Int): Double {
    val red = (argb shr RED_AT) and BYTE
    val green = (argb shr GREEN_AT) and BYTE
    return RED * red + GREEN * green + BLUE * (argb and BYTE)
}

/** Fetches the chosen picture whenever a menu asks for one. */
@Composable
fun LogoPicker(menus: Menus) {
    val context = LocalContext.current
    var artist by rememberSaveable { mutableStateOf("") }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) LogoShelf.choose(context, artist, uri)
        }
    val asked = menus.logoFor ?: return
    LaunchedEffect(asked) {
        artist = asked
        picker.launch("image/*")
        menus.logoFor = null
    }
}

private const val WIDEST = 1000
private const val SAMPLES = 48
private const val ALPHA = 24
private const val RED_AT = 16
private const val GREEN_AT = 8
private const val BYTE = 0xff
private const val HALF = 0x80
private const val MOSTLY_SOLID = 0.9
private const val RED = 0.299
private const val GREEN = 0.587
private const val BLUE = 0.114
private const val DARK = 70.0
