package dev.nocturne.player.art

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import dev.nocturne.player.ui.LocalAppearance
import kotlin.math.floor

/** The file whose cover backs every screen: the current song's. */
val LocalCover = compositionLocalOf<String?> { null }

/**
 * A softened copy of that cover, stretched and dimmed. Draw it first; it is
 * opaque. [behindPages] is the library's, which an open page may colour.
 */
@Composable
fun Backdrop(behindPages: Boolean = false) {
    val playing = LocalCover.current
    val appearance = LocalAppearance.current
    val page = LocalPageCover.current.path.takeIf { behindPages }
    val covers = coversFor(appearance.pageColours, playing, page)
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (appearance.cover > 0f) {
            Fading(covers.behind, 1f - appearance.cover)
            if (behindPages) Box(Modifier.fillMaxSize().fadingDownwards()) { Fading(covers.top, 1f - appearance.cover) }
        }
        if (behindPages) {
            val open = LocalPageCover.current
            open.tint?.let { Wash(it) }
            Shade(open)
        }
    }
}

/**
 * The backdrop behind covers that are paged through: part-way between two songs
 * it is part-way between their covers.
 */
@Composable
fun PagedBackdrop(
    pager: PagerState,
    pathAt: (page: Int) -> String?,
) {
    val dimmed = 1f - LocalAppearance.current.cover
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (dimmed >= 1f) return@Box
        val page by remember(pager) {
            derivedStateOf { floor(pager.currentPage + pager.currentPageOffsetFraction).toInt() }
        }
        val from = rememberBackdrop(pathAt(page))
        val to = rememberBackdrop(pathAt(page + 1))
        // Made ready before a swipe can reach them.
        rememberBackdrop(pathAt(page - 1))
        rememberBackdrop(pathAt(page + 2))
        // Read while drawing, so a swipe redraws without recomposing.
        val along = { (pager.currentPage + pager.currentPageOffsetFraction - page).coerceIn(0f, 1f) }
        // A song without a cover is the plain background, which the other fades to.
        from?.let { Picture(it) { if (to == null) 1f - along() else 1f } }
        to?.let { Picture(it, along) }
        val dim = Color.Black.copy(alpha = dimmed)
        val there = {
            when {
                from != null && to != null -> 1f
                from != null -> 1f - along()
                to != null -> along()
                else -> 0f
            }
        }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = there() }.background(dim))
    }
}

@Composable
internal fun rememberBackdrop(path: String?): Bitmap? {
    var art by remember(path) { mutableStateOf(path?.let(::cachedBackdrop)) }
    LaunchedEffect(path) { if (art == null && path != null) art = loadBackdrop(path) }
    return art
}

/** Strongest at the very top and gone by the bottom of the header it is for. */
@Composable
private fun Shade(page: PageCover) {
    // Read while drawing, so that scrolling only redraws.
    Canvas(Modifier.fillMaxSize()) {
        val colour = page.shade ?: return@Canvas
        val end = page.shadeEnd
        val strength = shadeStrength(end, ShadeGoneAt.toPx())
        if (strength == 0f) return@Canvas
        val clear = colour.copy(alpha = 0f)
        val fade = Brush.verticalGradient(0f to colour, SHADE_FULL to colour, 1f to clear, endY = end)
        drawRect(fade, size = size.copy(height = end), alpha = strength)
    }
}

/** A page's own colour over the covers, strongest at the top. */
@Composable
private fun Wash(colour: Color) {
    val top = colour.copy(alpha = TINT_TOP)
    val fade =
        if (colour.luminance() > PALE) {
            // Grey writing is lost on a pale colour, so it stays behind the header.
            Brush.verticalGradient(0f to top, PALE_FULL to top, PALE_GONE to colour.copy(alpha = 0f))
        } else {
            Brush.verticalGradient(listOf(top, colour.copy(alpha = TINT_BOTTOM)))
        }
    Box(Modifier.fillMaxSize().background(fade))
}

private fun Modifier.fadingDownwards(): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val fade =
                Brush.verticalGradient(SOLID_UNTIL to Color.Black, GONE_BY to Color.Transparent, endY = size.height)
            drawRect(fade, blendMode = BlendMode.DstIn)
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
            under = null
        }
    }
    // With no new picture the old one has to fade away instead.
    val leaving = { if (over == null) 1f - shown.value else 1f }
    under?.let { Picture(it, leaving) }
    over?.let { Picture(it) { shown.value } }
    if (over != null || under != null) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = leaving() }.background(Color.Black.copy(alpha = dimmed)))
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
private const val SOLID_UNTIL = 0.25f
private const val GONE_BY = 0.85f
private const val TINT_TOP = 0.65f
private const val TINT_BOTTOM = 0.2f
private const val SHADE_FULL = 0.6f
private const val PALE = 0.4f
private const val PALE_FULL = 0.22f
private const val PALE_GONE = 0.4f
