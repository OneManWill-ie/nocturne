package dev.nocturne.player.artists

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nocturne.player.art.LocalPageCover
import dev.nocturne.player.logos.Blend
import dev.nocturne.player.logos.Logo
import dev.nocturne.player.logos.LogoBacking
import dev.nocturne.player.logos.LogoImage
import dev.nocturne.player.logos.LogoStore
import dev.nocturne.player.logos.LogoSwipe
import dev.nocturne.player.logos.clearsArrow
import dev.nocturne.player.logos.colourFrom
import dev.nocturne.player.logos.glowing
import dev.nocturne.player.logos.needsGlow
import dev.nocturne.player.logos.rememberGlow
import dev.nocturne.player.logos.washBehind
import dev.nocturne.player.ui.LocalSwipeGuard
import dev.nocturne.player.ui.isWide
import dev.nocturne.player.ui.keepsSideways
import kotlin.math.roundToInt

/** What goes behind a logo, and how it is drawn against it. */
internal class Behind(
    val wash: Color?,
    val glow: Boolean,
    /** Drawn in its own colours, however dark. */
    val plain: Boolean,
)

internal fun behind(
    logo: Logo?,
    backing: LogoBacking,
    colour: Color?,
): Behind {
    val ink = logo?.ink
    // A page colour that the logo already stands out from needs nothing more.
    val suits = colour?.let { colourSuitsLogo(it, logo?.light) } == true
    val wash = ink?.let { washBehind(backing, it, coloured = colour != null, suits) }?.let(::Color)
    val glow = ink?.let { !suits && needsGlow(backing, it) } == true
    // Whatever was chosen to set it off, or a colour that suits it, a dark logo keeps its own.
    return Behind(wash, glow, suits || (ink != null && backing != LogoBacking.None))
}

/** What one logo asks of the page without a cover: its room, and its colours. Lengths in dp. */
internal class Dress(
    val height: Float,
    val top: Float,
    val raised: Boolean,
    val colour: Color?,
    val behind: Behind,
)

/** A page whose logos are swiped between, and what each of them asks of it. */
internal class Dressed(
    val swipe: LogoSwipe,
    val dresses: List<Dress>,
) {
    /** How far up beside the back arrow the header is, from 0 to 1. */
    fun raised(): Float = swipe.blend().of(dresses.map { if (it.raised) 1f else 0f })
}

/** Null where there is nothing to swipe, or the logo is over a cover and asks nothing of the page. */
@Composable
internal fun rememberDressed(
    swipe: LogoSwipe?,
    look: ArtistLook,
    size: LogoSize,
): Dressed? {
    if (swipe == null || look.picture) return null
    val context = LocalContext.current
    val raise = remember(context) { LogoStore(context).load().raise }
    val width = LocalConfiguration.current.screenWidthDp.toFloat()
    val wide = isWide()
    val dresses =
        swipe.logos.map { logo ->
            val tall = logoTall(size, logo)
            val raised = raise && clearsArrow(width, tall, logo.aspect)
            val tinted = logo.ink?.takeIf { look.backing == LogoBacking.Tinted }
            val colour = look.chosen ?: tinted?.let(::colourFrom)?.let(::Color)
            val drawn = minOf(tall, (width - 2 * LogoSide.value) / logo.aspect)
            Dress(drawn, topRoom(wide, raised).value, raised, colour, behind(logo, look.backing, colour))
        }
    return Dressed(swipe, dresses)
}

/** The page's own colour follows the finger from one logo's to the next's. */
@Composable
internal fun SwipedColour(dressed: Dressed?) {
    if (dressed == null) return
    val page = LocalPageCover.current
    val set = remember(page) { arrayOfNulls<Color>(1) }
    LaunchedEffect(page, dressed.swipe.pager, dressed.dresses.size) {
        snapshotFlow { dressed.swipe.blend() }.collect { blend ->
            val colour = between(blend, dressed.dresses.map { it.colour })
            page.tint = colour
            set[0] = colour
        }
    }
    DisposableEffect(page) { onDispose { if (page.tint == set[0]) page.tint = null } }
}

/**
 * The logos, side by side under the finger. The room they take, and the shade
 * behind, move from one's to the next's as it goes.
 */
@Composable
internal fun SwipedLogos(
    dressed: Dressed,
    artist: String,
) {
    val swipe = dressed.swipe
    val dresses = dressed.dresses
    val page = LocalPageCover.current
    val bottom = bottomRoom(isWide())
    LaunchedEffect(page, swipe.pager, dresses) {
        snapshotFlow { swipe.blend() }.collect { page.shade = between(it, dresses.map { dress -> dress.behind.wash }) }
    }
    DisposableEffect(page) {
        onDispose {
            page.shade = null
            page.shadeEnd = 0f
        }
    }
    HorizontalPager(
        state = swipe.pager,
        beyondViewportPageCount = 1,
        modifier =
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { page.shadeEnd = it.positionInRoot().y + it.size.height }
                // Measured here, so that a swipe only lays out again.
                .layout { measurable, constraints ->
                    val blend = swipe.blend()
                    val tall = blend.of(dresses.map { it.top + it.height }).dp + bottom
                    val height = tall.toPx().roundToInt()
                    val placed = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                    layout(placed.width, height) { placed.place(0, 0) }
                }
                .keepsSideways(LocalSwipeGuard.current),
    ) { at ->
        val index = swipe.on(at)
        val logo = swipe.logos[index]
        val dress = dresses[index]
        val top = { blendTop(swipe, dresses) }
        Box(
            Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    val down = top().dp.toPx().roundToInt()
                    val height = (constraints.maxHeight - down).coerceAtLeast(0)
                    val placed = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                    layout(placed.width, constraints.maxHeight) { placed.place(0, down) }
                }
                .padding(start = LogoSide, end = LogoSide, bottom = bottom),
            Alignment.Center,
        ) {
            val halo = if (dress.behind.glow) rememberGlow(logo) else null
            // No taller than the room there is for now, so a tall one grows as the page makes way.
            val shape = Modifier.heightIn(max = dress.height.dp).aspectRatio(logo.aspect)
            LogoImage(logo, artist, shape.glowing(logo, halo), Alignment.Center, dress.behind.plain)
        }
    }
}

/** The same swipe for the logo lying over a cover, where its height never changes. */
@Composable
internal fun SwipedTitle(
    swipe: LogoSwipe,
    artist: String,
    height: Dp,
) {
    HorizontalPager(
        state = swipe.pager,
        beyondViewportPageCount = 1,
        pageSpacing = LogoSide,
        modifier = Modifier.fillMaxWidth().height(height).keepsSideways(LocalSwipeGuard.current),
    ) { at ->
        LogoImage(swipe.logos[swipe.on(at)], artist, Modifier.height(height), Alignment.CenterStart)
    }
}

private fun blendTop(
    swipe: LogoSwipe,
    dresses: List<Dress>,
): Float = swipe.blend().of(dresses.map { it.top })

/** Part way between two colours; none at all fades from or to nothing. */
internal fun between(
    blend: Blend,
    colours: List<Color?>,
): Color? {
    val from = colours[blend.from]
    val to = colours[blend.to]
    if (from == null && to == null) return null
    val start = from ?: to!!.copy(alpha = 0f)
    val end = to ?: start.copy(alpha = 0f)
    return lerp(start, end, blend.across)
}

/** The room over the logo: less under the arrow than beside it, and on its side none to spare. */
internal fun topRoom(
    wide: Boolean,
    raised: Boolean,
): Dp =
    if (wide) {
        WideWashEdge
    } else if (raised) {
        RaisedEdge
    } else {
        UnderArrowEdge
    }

internal fun bottomRoom(wide: Boolean): Dp = if (wide) WideWashEdge else BelowLogo

internal val LogoSide = 16.dp
private val UnderArrowEdge = 8.dp
private val BelowLogo = 14.dp
private val RaisedEdge = 16.dp
private val WideWashEdge = 8.dp
