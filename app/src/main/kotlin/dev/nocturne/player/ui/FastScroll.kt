package dev.nocturne.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** What a grip needs of the list it moves. */
private class Scrolled(
    val state: ScrollableState,
    val rows: () -> List<ShownRow>,
    val view: () -> IntRange,
    val total: () -> Int,
    val jumpTo: suspend (index: Int, offset: Int) -> Unit,
)

/**
 * A grip to drag down the right edge of a list, there whenever the list has
 * anywhere to go. [labelAt] says where in the list's order a row is; null where
 * the order has nothing to say.
 */
@Composable
fun FastScroll(
    state: LazyListState,
    modifier: Modifier = Modifier,
    labelAt: RowLabel = { _, _ -> null },
) {
    val scrolled =
        remember(state) {
            Scrolled(
                state,
                rows = { state.layoutInfo.visibleItemsInfo.map { ShownRow(it.index, it.offset, it.size) } },
                view = { state.layoutInfo.run { viewportStartOffset..viewportEndOffset } },
                total = { state.layoutInfo.totalItemsCount },
                jumpTo = state::scrollToItem,
            )
        }
    Grip(scrolled, labelAt, modifier)
}

@Composable
fun FastScroll(
    state: LazyGridState,
    modifier: Modifier = Modifier,
    labelAt: RowLabel = { _, _ -> null },
) {
    val scrolled =
        remember(state) {
            Scrolled(
                state,
                rows = { state.layoutInfo.visibleItemsInfo.map { ShownRow(it.index, it.offset.y, it.size.height) } },
                view = { state.layoutInfo.run { viewportStartOffset..viewportEndOffset } },
                total = { state.layoutInfo.totalItemsCount },
                jumpTo = state::scrollToItem,
            )
        }
    Grip(scrolled, labelAt, modifier)
}

/** A list with a grip. Takes no more height than its rows unless [modifier] says. */
@Composable
fun GrippedColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: LazyListScope.() -> Unit,
) {
    Box(modifier) {
        LazyColumn(Modifier.fillMaxWidth(), state, contentPadding, content = content)
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) { FastScroll(state) }
    }
}

@Composable
private fun Grip(
    list: Scrolled,
    labelAt: RowLabel,
    modifier: Modifier,
) {
    val scrolls by remember(list) { derivedStateOf { list.state.canScrollForward || list.state.canScrollBackward } }
    if (!scrolls) return
    var held by remember { mutableStateOf<Held?>(null) }
    val position by remember(list) { derivedStateOf { offView(list.rows(), list.view(), list.total()).place } }
    // From the list's left edge to the strip's, for what is drawn over that side.
    var across by remember { mutableIntStateOf(0) }
    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxHeight()
                .width(TouchWidth)
                .onGloballyPositioned { across = it.positionInParent().x.roundToInt() },
    ) {
        val track = maxHeight
        Box(Modifier.fillMaxHeight().width(TouchWidth).then(scrubbing(list, labelAt) { held = it }))
        val now = held
        Bar(track, now, { position }, Modifier.align(Alignment.TopEnd))
        // Pulled out, the hand is over the right side: a second bar goes down the left.
        if (now?.step?.pulled == true) {
            Bar(track, now, { position }, Modifier.align(Alignment.TopStart).offset { IntOffset(-across, 0) })
        }
        if (now != null) HeldBubble(now, track, across)
    }
}

/** The grip on its track, with the letter's own stretch of it while it is held to one. */
@Composable
private fun Bar(
    track: Dp,
    held: Held?,
    position: () -> Float,
    modifier: Modifier,
) {
    Box(modifier.fillMaxHeight().width(GripWidth)) {
        held?.step?.run?.let { ends ->
            val density = LocalDensity.current
            val top = with(density) { ends.start.toDp() }.coerceIn(0.dp, track)
            val length = with(density) { (ends.endInclusive - ends.start).toDp() }.coerceIn(0.dp, track - top)
            Box(
                Modifier
                    .offset(y = top)
                    .size(GripWidth, length)
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = RUN_ALPHA),
                        RoundedCornerShape(GripWidth),
                    ),
            )
        }
        Box(
            Modifier
                // Read while placing, so that scrolling needn't redraw the rest.
                .offset {
                    val at = (held?.step?.grip ?: position()).coerceIn(0f, 1f)
                    IntOffset(0, ((track - GripHeight).toPx() * at).roundToInt())
                }
                .size(GripWidth, GripHeight)
                .background(
                    if (held == null) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = IDLE_ALPHA)
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    RoundedCornerShape(GripWidth),
                ),
        )
    }
}

/** The bubble for a held grip: beside it, or clear of the hand once pulled out. */
@Composable
private fun BoxScope.HeldBubble(
    held: Held,
    track: Dp,
    across: Int,
) {
    val label = held.step.label ?: return
    if (!held.step.pulled) {
        val down = (track - GripHeight) * held.step.grip
        Bubble(label, Modifier.align(Alignment.TopEnd).offset(x = -TouchWidth - Gap, y = down))
    } else {
        val density = LocalDensity.current
        val fromLeft = with(density) { (across + held.x).toDp() }
        val width = with(density) { across.toDp() } + TouchWidth
        val spot = pulledSpot(held.place, fromLeft.value, (track * held.step.grip).value, width.value, track.value)
        Box(
            Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(-across, 0) }
                .offset(spot.left.dp, spot.top.dp)
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .width(SPOT_DP.dp),
            contentAlignment =
                if (held.place == PulledBubble.AboveFinger) Alignment.TopCenter else Alignment.TopStart,
        ) {
            Bubble(label, Modifier)
        }
    }
}

/** A drag in progress: what it last did, where the finger is across from the strip, and where its letters go. */
private class Held(
    val step: ScrubStep,
    val x: Float,
    val place: PulledBubble,
)

/** Takes a drag begun up or down the strip, then follows it wherever it goes. */
@Composable
private fun scrubbing(
    list: Scrolled,
    labelAt: RowLabel,
    onHeld: (Held?) -> Unit,
): Modifier {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // The order can change under a grip that stays on screen.
    val label = rememberUpdatedState(labelAt)
    val show = rememberUpdatedState(onHeld)
    return Modifier.pointerInput(list) {
        val sizes =
            ScrubSizes(
                pullOut = PullOut.toPx(),
                comeBack = ComeBack.toPx(),
                perRow = PerRow.toPx(),
                perPair = PerPair.toPx(),
                shortest = Shortest.toPx(),
                room = Room.toPx(),
            )
        val scrubbed = list.asScrubList { row, letters -> label.value(row, letters) }
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start =
                awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                    ?: return@awaitEachGesture
            val scrub = Scrub(scrubbed, sizes, SecondLetter.saved(context))
            val place = PulledBubble.saved(context)
            var last: String? = null

            fun move(change: PointerInputChange) {
                change.consume()
                val step = scrub.move(change.position.x, change.position.y, size.height.toFloat())
                show.value(Held(step, change.position.x, place))
                if (reachesNewLetter(last, step.label)) LetterBuzz.saved(context).play(context)
                last = step.label
                list.jump(step.to)?.let { to -> scope.launch { list.jumpTo(to.index, to.offset) } }
            }
            try {
                move(start)
                drag(start.id, ::move)
            } finally {
                show.value(null)
            }
        }
    }
}

private fun Scrolled.asScrubList(labelAt: RowLabel): ScrubList =
    object : ScrubList {
        override val total get() = this@asScrubList.total()
        override val label = labelAt

        override fun place(): Float = offView(rows(), view(), total).place

        override fun centreRow(): Int {
            val middle = view().run { (first + last) / 2 }
            return rows().minByOrNull { abs(it.start + it.size / 2 - middle) }?.index ?: 0
        }
    }

/** The scroll a step asks for: a row asked for by itself is put in the middle of the view. */
private fun Scrolled.jump(to: ScrubTo): Jump? =
    when (to) {
        ScrubTo.Stay -> null
        is ScrubTo.Place -> jumpFor(rows(), view(), total(), to.at)
        is ScrubTo.Row -> {
            val size = rows().map(ShownRow::size).average()
            val space = view().run { last - first }
            Jump(to.index, -((space - size) / 2).toInt())
        }
    }

/** As wide as what it says, which may be a letter or a month and year. */
@Composable
private fun Bubble(
    label: String,
    modifier: Modifier,
) {
    val style = MaterialTheme.typography
    Box(
        modifier
            // Wider than the grip's own strip, which would otherwise squeeze it.
            .wrapContentSize(Alignment.TopEnd, unbounded = true)
            .defaultMinSize(BubbleSize, BubbleSize)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .padding(horizontal = BubbleSide),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = if (label.length > SHORT) style.titleMedium else style.headlineMedium,
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1,
        )
    }
}

private const val IDLE_ALPHA = 0.5f
private const val RUN_ALPHA = 0.3f
private const val SHORT = 3

/** What rows with something to drag at their right end leave clear for the grip. */
val GripRoom = 16.dp
private val TouchWidth = 28.dp
private val GripWidth = 6.dp
private val GripHeight = 48.dp
private val BubbleSize = BUBBLE_DP.dp
private val BubbleSide = 14.dp
private val Gap = 36.dp

/** How far left of the strip to pull for the second letter, and how near to come back. */
private val PullOut = 56.dp
private val ComeBack = 24.dp
private val PerRow = 24.dp
private val PerPair = 32.dp
private val Shortest = 200.dp
private val Room = 48.dp
