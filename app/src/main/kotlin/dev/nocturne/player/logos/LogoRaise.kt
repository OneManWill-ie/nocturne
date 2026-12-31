package dev.nocturne.player.logos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.floor
import kotlin.math.roundToInt

/** What a logo keeps clear of each side of the page, in dp. */
private const val LOGO_SIDE = 16f

/** How much of the page's left edge the back arrow needs, in dp. */
private const val ARROW_ROOM = 56f

/**
 * How tall a logo of this [aspect] may be: up to [most] while it still leaves the
 * arrow its corner either side, and never less than [usual]. Lengths in dp.
 */
fun logoHeight(
    pageWidth: Float,
    usual: Float,
    most: Float,
    aspect: Float,
): Float = maxOf(usual, minOf(most, floor((pageWidth - 2 * ARROW_ROOM) / aspect)))

/**
 * Whether a centred logo, as wide as it gets at [tall] high, leaves the corner
 * clear for the back arrow and so can sit level with it. Lengths in dp.
 */
fun clearsArrow(
    pageWidth: Float,
    tall: Float,
    aspect: Float,
): Boolean {
    val width = minOf(pageWidth - 2 * LOGO_SIDE, tall * aspect)
    return (pageWidth - width) / 2 >= ARROW_ROOM
}

/**
 * How much of the top of the list to cut off so that rows don't run under an
 * [arrow] tall strip. [headerBottom] is where the header ends on screen, null
 * once it has gone: the cut comes down only as the header leaves.
 */
fun cutUnderArrow(
    arrow: Int,
    headerBottom: Int?,
): Int = if (headerBottom == null) arrow else (2 * arrow - headerBottom).coerceIn(0, arrow)

/**
 * [cutUnderArrow] for a list that starts [down] from the top of the screen, in
 * the list's own lengths; [headerBottom] is then measured from the list's top.
 */
fun listCut(
    arrow: Int,
    headerBottom: Int?,
    down: Int,
): Int = (cutUnderArrow(arrow, headerBottom?.plus(down)) - down).coerceAtLeast(0)

/**
 * A list under the back [arrow]. As [raised] goes from 0 to 1 its header comes up
 * to start level with the arrow, for a header that leaves the arrow's corner clear.
 */
@Composable
fun UnderArrow(
    raised: () -> Float,
    arrow: @Composable () -> Unit,
    list: @Composable (Modifier, LazyListState) -> Unit,
) {
    val state = rememberLazyListState()
    var arrowHeight by remember { mutableIntStateOf(0) }
    val down = { ((1f - raised()) * arrowHeight).roundToInt() }
    val cut =
        Modifier.drawWithContent {
            // Read while drawing, so that scrolling only redraws.
            val header = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }
            val top = listCut(arrowHeight, header?.let { it.offset + it.size }, down())
            clipRect(top = top.toFloat()) { this@drawWithContent.drawContent() }
        }
    // The arrow is measured first, so the list is in its place from the first frame.
    Layout(
        contents =
            listOf(
                { Box(Modifier.onSizeChanged { arrowHeight = it.height }) { arrow() } },
                { list(Modifier.fillMaxSize().then(cut), state) },
            ),
        modifier = Modifier.fillMaxSize(),
    ) { (arrows, lists), constraints ->
        val bar = arrows.map { it.measure(constraints.copy(minHeight = 0)) }
        val from = ((1f - raised()) * (bar.maxOfOrNull { it.height } ?: 0)).roundToInt()
        val height = (constraints.maxHeight - from).coerceAtLeast(0)
        val placed = lists.map { it.measure(constraints.copy(minHeight = height, maxHeight = height)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            placed.forEach { it.place(0, from) }
            // Last, so it lies over a list that has come up under it.
            bar.forEach { it.place(0, 0) }
        }
    }
}
