package dev.nocturne.player

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale

/** The file whose cover backs every screen: the current song's. */
val LocalCover = compositionLocalOf<String?> { null }

/** A softened copy of that cover, stretched and dimmed. Draw it first; it is opaque. */
@Composable
fun Backdrop() {
    val path = LocalCover.current
    // The last picture stays until the next one is ready.
    var shown by remember { mutableStateOf(path?.let(::cachedBackdrop)) }
    val cover = LocalAppearance.current.cover
    LaunchedEffect(path) { shown = path?.let { loadBackdrop(it) } }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (cover > 0f) {
            Crossfade(targetState = shown, label = "backdrop") { Picture(it, 1f - cover) }
        }
    }
}

@Composable
private fun Picture(
    art: Bitmap?,
    dimmed: Float,
) {
    if (art == null) return
    Image(
        bitmap = art.asImageBitmap(),
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        filterQuality = FilterQuality.Medium,
    )
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimmed)))
}
