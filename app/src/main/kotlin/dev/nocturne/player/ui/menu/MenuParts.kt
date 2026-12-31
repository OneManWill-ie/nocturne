@file:Suppress("MagicNumber") // colour values

package dev.nocturne.player.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nocturne.player.library.MenuChoice
import dev.nocturne.player.ui.LocalAppearance

/** The menu's common actions: tiles, circles, or one bar, as the layout setting has it. */
@Composable
internal fun MenuButtons(
    buttons: List<MenuChoice>,
    pick: (MenuChoice) -> Unit,
) {
    val shape = LocalAppearance.current.menuShape
    val colours = menuColours()
    val row = Modifier.fillMaxWidth().padding(horizontal = Side, vertical = Gap)
    val bar = if (shape == MenuShape.Art) Modifier.clip(CircleShape).background(colours.tile) else Modifier
    val apart = if (shape == MenuShape.Tiles) Gap else 0.dp
    Row(row.then(bar), horizontalArrangement = Arrangement.spacedBy(apart)) {
        buttons.forEachIndexed { index, choice ->
            val one = Modifier.weight(1f)
            when (shape) {
                MenuShape.Tiles -> Tile(choice, main = index == 0, one) { pick(choice) }
                MenuShape.Round -> Round(choice, one) { pick(choice) }
                MenuShape.Art -> Plain(choice, one) { pick(choice) }
            }
        }
    }
}

/** A square button; the first of them is filled, as the thing most likely wanted. */
@Composable
private fun Tile(
    choice: MenuChoice,
    main: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val fill = if (main) scheme.primary else menuColours().tile
    val ink = if (main) scheme.onPrimary else scheme.onSurface
    Column(
        modifier =
            modifier.height(TileHeight)
                .clip(RoundedCornerShape(TileCorner))
                .background(fill)
                .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val tint = if (choice.lit && !main) scheme.primary else ink
        ButtonInside(choice, tint, ink)
    }
}

@Composable
private fun Round(
    choice: MenuChoice,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier =
                Modifier.size(Circle)
                    .clip(CircleShape)
                    .background(menuColours().tile)
                    .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            val words = LocalAppearance.current.menuWords
            Icon(
                choice.icon,
                contentDescription = choice.label.takeUnless { words },
                tint = if (choice.lit) scheme.primary else scheme.onSurface,
                modifier = Modifier.size(ButtonIcon),
            )
        }
        Word(choice, scheme.onSurface)
    }
}

/** One stretch of the bar under a large cover. */
@Composable
private fun Plain(
    choice: MenuChoice,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.clickable(role = Role.Button, onClick = onClick).padding(vertical = BarPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ButtonInside(choice, if (choice.lit) scheme.primary else scheme.onSurface, scheme.onSurface)
    }
}

@Composable
private fun ButtonInside(
    choice: MenuChoice,
    tint: Color,
    ink: Color,
) {
    val words = LocalAppearance.current.menuWords
    Icon(
        choice.icon,
        // With the word showing, a screen reader would say it twice.
        contentDescription = choice.label.takeUnless { words },
        tint = tint,
        modifier = Modifier.size(ButtonIcon),
    )
    Word(choice, ink)
}

@Composable
private fun Word(
    choice: MenuChoice,
    ink: Color,
) {
    if (!LocalAppearance.current.menuWords) return
    val style = MaterialTheme.typography.labelMedium
    Text(choice.word, Modifier.padding(top = WordGap), color = ink, style = style, maxLines = 1)
}

/**
 * Rows that belong together: a block of their own, or with the large cover
 * layout a plain list closed off by a line.
 */
@Composable
internal fun MenuBlock(
    rows: List<MenuChoice>,
    index: Int,
    pick: (MenuChoice) -> Unit,
) {
    val plain = LocalAppearance.current.menuShape == MenuShape.Art
    val tint = groupTint(index)
    val line = Color.White.copy(alpha = LINE)
    val block =
        if (plain) {
            Modifier.fillMaxWidth()
        } else {
            Modifier.fillMaxWidth()
                .padding(horizontal = Side, vertical = BlockGap)
                .clip(RoundedCornerShape(BlockCorner))
                .background(menuColours().block)
        }
    Column(block) {
        if (plain) HorizontalDivider(Modifier.padding(horizontal = Side), color = line)
        rows.forEachIndexed { place, choice ->
            if (place > 0 && !plain) HorizontalDivider(Modifier.padding(horizontal = Side), color = line)
            MenuRow(choice.icon, tint, choice.label, choice.detail) { pick(choice) }
        }
    }
}

/** Each group has a colour of its own in the cards look. */
@Composable
internal fun groupTint(index: Int): Color =
    if (LocalAppearance.current.menuLook == MenuLook.Cards) {
        GroupTints[index % GroupTints.size]
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

@Composable
private fun MenuRow(
    icon: ImageVector,
    tint: Color,
    label: String,
    detail: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(Side, RowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Side),
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Column {
            Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotEmpty()) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val GroupTints = listOf(Color(0xFF9FB3FF), Color(0xFFD7A8FF), Color(0xFF8FD6B4))
private val Side = 14.dp
private val Gap = 8.dp
private val BlockGap = 5.dp
private val BlockCorner = 18.dp
private val TileHeight = 70.dp
private val TileCorner = 16.dp
private val Circle = 58.dp
private val ButtonIcon = 26.dp
private val BarPadding = 12.dp
private val WordGap = 5.dp
private val RowPadding = 14.dp
private const val LINE = 0.09f
