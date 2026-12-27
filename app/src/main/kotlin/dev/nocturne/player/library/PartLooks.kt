@file:Suppress("MatchingDeclarationName") // the looks, and the little they ask of a row

package dev.nocturne.player.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.PartRow
import dev.nocturne.player.nowplaying.formatTime

/** The room a song's row keeps at its sides, and above and below. */
data class RowShape(val side: Dp = 16.dp, val vertical: Dp = 12.dp)

/**
 * A song's [row], and for a part of a longer song what shows which others it
 * goes with. [discHeading] is not said twice.
 */
@Composable
fun PartOfSong(
    part: PartRow?,
    discHeading: String?,
    row: @Composable (RowShape) -> Unit,
) {
    if (part == null) {
        row(RowShape())
        return
    }
    val choices = SongParts.choices
    val name = part.heading?.takeUnless { it == discHeading }
    val heading = @Composable { side: Dp -> Heading(name, part.totalMs.takeIf { choices.total && it > 0 }, side) }
    when (choices.look) {
        PartsLook.Bracket -> Bracketed(part, heading, row)
        PartsLook.Panel -> Panelled(part, heading, row)
    }
}

/** The whole song's name, with the time it takes where that is wanted. */
@Composable
private fun Heading(
    name: String?,
    totalMs: Long?,
    side: Dp,
) {
    if (name == null) return
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(start = side, end = side, top = HeadingTop, bottom = HeadingBottom)) {
        Text(
            name,
            style = MaterialTheme.typography.titleSmall,
            color = quiet,
            modifier = Modifier.weight(1f).alignByBaseline(),
        )
        if (totalMs != null) {
            Text(
                formatTime(totalMs),
                style = MaterialTheme.typography.bodySmall,
                color = quiet,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

/** The parts set in from the other songs, with a bracket running down beside them. */
@Composable
private fun Bracketed(
    part: PartRow,
    heading: @Composable (Dp) -> Unit,
    row: @Composable (RowShape) -> Unit,
) {
    val colour = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = BRACKET_STRENGTH)
    val first = part.heading != null
    val bracket =
        Modifier.drawBehind {
            val x = BracketAt.toPx()
            val wide = BracketWidth.toPx()
            val arm = BracketArm.toPx()
            val top = if (first) BracketInset.toPx() else 0f
            val bottom = if (part.last) size.height - BracketInset.toPx() else size.height
            drawLine(colour, Offset(x, top), Offset(x, bottom), wide, StrokeCap.Butt)
            if (first) drawLine(colour, Offset(x, top), Offset(x + arm, top), wide)
            if (part.last) drawLine(colour, Offset(x, bottom), Offset(x + arm, bottom), wide)
        }
    Column(Modifier.fillMaxWidth()) {
        heading(RowShape().side)
        Column(Modifier.fillMaxWidth().then(bracket).padding(start = SetIn)) { row(RowShape()) }
    }
}

/**
 * The parts together on a faint card. Each row draws its own slice of it, with
 * the corners rounded only where the group begins and ends.
 */
@Composable
private fun Panelled(
    part: PartRow,
    heading: @Composable (Dp) -> Unit,
    row: @Composable (RowShape) -> Unit,
) {
    val first = part.heading != null
    val top = if (first) PanelCorner else 0.dp
    val bottom = if (part.last) PanelCorner else 0.dp
    Column(
        Modifier
            .fillMaxWidth()
            .padding(
                start = PanelSide,
                end = PanelSide,
                top = if (first) PanelGap else 0.dp,
                bottom = if (part.last) PanelGap else 0.dp,
            )
            .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = PANEL_STRENGTH)),
    ) {
        // The card's margin and the row's own make up the usual distance from the edge.
        heading(PanelSide)
        row(RowShape(side = PanelSide, vertical = PanelRowPadding))
    }
}

private const val BRACKET_STRENGTH = 0.3f
private const val PANEL_STRENGTH = 0.045f
private val HeadingTop = 10.dp
private val HeadingBottom = 2.dp
private val SetIn = 26.dp
private val BracketAt = 24.dp
private val BracketWidth = 1.5.dp
private val BracketArm = 8.dp
private val BracketInset = 10.dp
private val PanelSide = 8.dp
private val PanelGap = 6.dp
private val PanelCorner = 16.dp
private val PanelRowPadding = 7.dp
