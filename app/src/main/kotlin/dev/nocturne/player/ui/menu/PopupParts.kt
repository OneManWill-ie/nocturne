package dev.nocturne.player.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.nocturne.player.ui.LocalAppearance

/** Whether buttons with these names are too wordy to sit in one row. */
internal fun stacks(labels: List<String>): Boolean = labels.sumOf { it.length } > ONE_ROW

/** The corners of a popup's buttons and choices: squarer with tiles, round otherwise. */
@Composable
internal fun popupCorner(): Shape =
    if (LocalAppearance.current.menuShape == MenuShape.Tiles) RoundedCornerShape(TileCorner) else CircleShape

/** What a popup is about, in the middle at its top. */
@Composable
fun PopupTitle(
    title: String,
    detail: String = "",
    icon: ImageVector? = null,
) {
    Column(Modifier.fillMaxWidth().padding(Side, 0.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap)) {
            icon?.let { Icon(it, contentDescription = null) }
            if (title.isNotEmpty()) {
                Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            }
        }
        if (detail.isNotEmpty()) {
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Things that belong together: a block of their own, or with the large cover
 * layout a plain stretch closed off by a line.
 */
@Composable
fun PopupBlock(
    title: String = "",
    /** False for rows that bring their own room. */
    padded: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = LocalAppearance.current.menuShape
    val plain = shape == MenuShape.Art
    val corner = if (shape == MenuShape.Round) RoundBlock else TileBlock
    val block =
        if (plain) {
            Modifier.fillMaxWidth()
        } else {
            Modifier.fillMaxWidth()
                .padding(horizontal = Side, vertical = BlockGap)
                .clip(RoundedCornerShape(corner))
                .background(menuColours().block)
        }
    Column(block) {
        if (plain) HorizontalDivider(Modifier.padding(horizontal = Side), color = Color.White.copy(alpha = LINE))
        Column(if (padded) Modifier.padding(Side, Gap) else Modifier) {
            if (title.isNotEmpty()) {
                val style = MaterialTheme.typography.labelLarge
                Text(title, Modifier.padding(vertical = BlockGap), MaterialTheme.colorScheme.primary, style = style)
            }
            content()
        }
    }
}

/** A popup's buttons, the last of them the main one, laid out as the menus' are. */
@Composable
fun PopupButtons(answers: List<PopAnswer>) {
    val row = Modifier.fillMaxWidth().padding(Side, Gap)
    if (stacks(answers.map { it.label })) {
        Column(row, verticalArrangement = Arrangement.spacedBy(Gap)) {
            answers.asReversed().forEachIndexed { index, answer ->
                AnswerButton(answer, main = index == 0, bare = false, Modifier.fillMaxWidth())
            }
        }
        return
    }
    val bar = LocalAppearance.current.menuShape == MenuShape.Art
    val held = if (bar) Modifier.clip(CircleShape).background(menuColours().tile) else Modifier
    Row(row.then(held), horizontalArrangement = Arrangement.spacedBy(if (bar) 0.dp else Gap)) {
        answers.forEachIndexed { index, answer ->
            AnswerButton(answer, main = index == answers.lastIndex, bare = bar, Modifier.weight(1f))
        }
    }
}

@Composable
private fun AnswerButton(
    answer: PopAnswer,
    main: Boolean,
    /** In the bar, which is the others' fill already. */
    bare: Boolean,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val fill =
        when {
            main -> scheme.primary
            bare -> Color.Transparent
            else -> menuColours().tile
        }
    Box(
        modifier =
            modifier.alpha(if (answer.enabled) 1f else OFF)
                .clip(popupCorner())
                .background(fill)
                .clickable(enabled = answer.enabled, role = Role.Button, onClick = answer.run)
                .heightIn(min = ButtonHeight)
                .padding(Gap),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            answer.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (main) scheme.onPrimary else scheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** A choice to tap: filled once chosen, or in a warning colour once ruled out. */
@Composable
fun PopChip(
    label: String,
    selected: Boolean,
    ruledOut: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val outlined = LocalAppearance.current.menuShape == MenuShape.Art
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = popupCorner(),
        colors =
            FilterChipDefaults.filterChipColors(
                containerColor = if (outlined) Color.Transparent else menuColours().tile,
                labelColor = scheme.onSurface,
                // The default is too close to the background's own colour to read as chosen.
                selectedContainerColor = if (ruledOut) scheme.errorContainer else scheme.primary,
                selectedLabelColor = if (ruledOut) scheme.onErrorContainer else scheme.onPrimary,
            ),
        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected).takeIf { outlined },
    )
}

private val Side = 14.dp
private val Gap = 8.dp
private val BlockGap = 5.dp
private val TileBlock = 18.dp
private val RoundBlock = 26.dp
private val TileCorner = 14.dp
private val ButtonHeight = 48.dp
private const val ONE_ROW = 30
private const val LINE = 0.09f
private const val OFF = 0.4f
