package dev.nocturne.player

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale

/** The file whose cover backs every screen: the current song's. */
val LocalCover = compositionLocalOf<String?> { null }

/** A softened copy of that cover, stretched and dimmed. Draw it first; it is opaque. */
@Composable
fun Backdrop() {
    val path = LocalCover.current
    val cover = LocalAppearance.current.cover
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (cover > 0f) Fading(path, 1f - cover)
    }
}

/**
 * The new picture fades in over the old one, which stays solid under it, so
 * nothing darkens in between. The same picture again changes nothing: songs of
 * one album each carry their own copy of its cover.
 */
@Composable
private fun Fading(
    path: String?,
    dimmed: Float,
) {
    var under by remember { mutableStateOf<Bitmap?>(null) }
    var over by remember { mutableStateOf(path?.let(::cachedBackdrop)) }
    val shown = remember { Animatable(1f) }
    LaunchedEffect(path) {
        // The last picture stays until the next one is ready.
        val next = path?.let { loadBackdrop(it) }
        val same = next === over || (next != null && over?.sameAs(next) == true)
        if (!same) {
            under = over
            over = next
            shown.snapTo(0f)
            shown.animateTo(1f, tween(FADE_MS))
        }
    }
    // With no new picture the old one has to fade away instead.
    under?.let { Picture(it) { if (over == null) 1f - shown.value else 1f } }
    over?.let { Picture(it) { shown.value } }
    if (over != null || under != null) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimmed)))
    }
}

@Composable
private fun Picture(
    art: Bitmap,
    opacity: () -> Float,
) {
    Image(
        bitmap = art.asImageBitmap(),
        contentDescription = null,
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = opacity() },
        contentScale = ContentScale.Crop,
        filterQuality = FilterQuality.Medium,
    )
}

private const val FADE_MS = 400
