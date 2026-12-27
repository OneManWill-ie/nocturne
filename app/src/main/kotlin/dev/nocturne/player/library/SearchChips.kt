package dev.nocturne.player.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.SearchKind

/**
 * One row of small chips that scrolls sideways: every kind of result, all on to
 * start with, then [modes], how to search. A tap switches a kind on or off and
 * holding one leaves only that; [onLeftOut] gets the names of those switched off.
 */
@Composable
internal fun SearchChips(
    leftOut: List<String>,
    onLeftOut: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    modes: @Composable () -> Unit,
) {
    Row(
        modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = RowSide, vertical = RowPadding),
        horizontalArrangement = Arrangement.spacedBy(Between),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallChip("All", selected = leftOut.isEmpty(), onClick = { onLeftOut(emptyList()) })
        for (kind in SearchKind.entries) {
            val on = kind.name !in leftOut
            SmallChip(
                label = label(kind),
                selected = on,
                onClick = { onLeftOut(if (on) leftOut + kind.name else leftOut - kind.name) },
                onHold = { onLeftOut(SearchKind.entries.filter { it != kind }.map { it.name }) },
            )
        }
        // What to look for, then how.
        Box(Modifier.width(1.dp).height(DividerHeight).background(MaterialTheme.colorScheme.outlineVariant))
        modes()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SmallChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onHold: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(Corner)
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
        maxLines = 1,
        modifier =
            Modifier
                .clip(shape)
                .background(if (selected) colors.secondaryContainer else Color.Transparent)
                .border(1.dp, if (selected) Color.Transparent else colors.outlineVariant, shape)
                .combinedClickable(onClick = onClick, onLongClick = onHold, role = Role.Checkbox)
                .semantics { this.selected = selected }
                .padding(horizontal = ChipSide, vertical = ChipPadding),
    )
}

private fun label(kind: SearchKind): String = if (kind == SearchKind.AlbumArtists) "Album artists" else kind.name

private val RowSide = 16.dp
private val RowPadding = 4.dp
private val Between = 6.dp
private val DividerHeight = 20.dp
private val Corner = 8.dp
private val ChipSide = 12.dp
private val ChipPadding = 6.dp
