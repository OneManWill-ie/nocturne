@file:Suppress("MagicNumber") // colour values

package dev.nocturne.player.ui.menu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.nocturne.player.art.LocalCover
import dev.nocturne.player.art.rememberBackdrop
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.LocalAppearance

/** A few things to do fan out as buttons in the large cover layout; choices stay a list. */
internal fun fansOut(
    shape: MenuShape,
    groups: List<List<PopItem>>,
): Boolean = shape == MenuShape.Art && groups.all { group -> group.all(::isAction) }

private fun isAction(item: PopItem): Boolean = item.ticked == null && !item.boxed && item.icon != null

/**
 * The small menu that hangs off a button, in the same look and layout as the big
 * ones. [groups] are parted by lines.
 */
@Composable
fun PopMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    groups: List<List<PopItem>>,
    /** The cover behind it in the glass look; the playing song's where null. */
    artPath: String? = null,
) {
    val look = LocalAppearance.current.menuLook
    val fanned = fansOut(LocalAppearance.current.menuShape, groups)
    val colours = menuColours()
    val edge = BorderStroke(1.dp, Color.White.copy(alpha = EDGE))
    val path = artPath ?: LocalCover.current
    val glass = if (look == MenuLook.Glass && !fanned) glassBehind(path) else Modifier
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = glass,
        shape = RoundedCornerShape(Corner),
        containerColor = if (fanned || look == MenuLook.Glass) Color.Transparent else popupFill(),
        tonalElevation = 0.dp,
        // A shadow shows through a see-through fill, as a box inside the menu.
        shadowElevation = if (fanned || look == MenuLook.Frost) 0.dp else Shadow,
        border = edge.takeUnless { fanned },
    ) {
        if (look == MenuLook.Frost) BlursBehind()
        if (fanned) Fan(groups.flatten(), onDismiss) else Listed(groups, onDismiss)
    }
}

/** The blurred cover, shaded, under the whole menu. */
@Composable
private fun glassBehind(path: String?): Modifier {
    val art = rememberBackdrop(path)?.asImageBitmap()
    val ground = MaterialTheme.colorScheme.surfaceContainer
    return Modifier.drawBehind {
        drawRect(ground)
        art?.let {
            // Cut to the menu's shape from the middle of the picture.
            val width = minOf(it.width, (it.height * size.width / size.height).toInt()).coerceAtLeast(1)
            val height = minOf(it.height, (it.width * size.height / size.width).toInt()).coerceAtLeast(1)
            drawImage(
                it,
                srcOffset = IntOffset((it.width - width) / 2, (it.height - height) / 2),
                srcSize = IntSize(width, height),
                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            )
            drawRect(Color.Black.copy(alpha = SHADE))
        }
    }
}

@Composable
private fun ColumnScope.Listed(
    groups: List<List<PopItem>>,
    onDismiss: () -> Unit,
) {
    groups.filter { it.isNotEmpty() }.forEachIndexed { index, group ->
        if (index > 0) HorizontalDivider(color = Color.White.copy(alpha = EDGE))
        val tint = groupTint(index)
        for (item in group) Line(item, tint, onDismiss)
    }
}

@Composable
private fun Line(
    item: PopItem,
    tint: Color,
    onDismiss: () -> Unit,
) {
    val leading: (@Composable () -> Unit)? =
        when {
            item.boxed -> {
                { Checkbox(item.ticked == true, onCheckedChange = null) }
            }
            item.ticked != null -> {
                {
                    Box(Modifier.size(IconSize)) {
                        if (item.ticked) Icon(Glyphs.Check, "Chosen", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            item.icon != null -> {
                { RowIcon(item.icon, tint) }
            }
            else -> null
        }
    DropdownMenuItem(
        text = { Text(item.label) },
        leadingIcon = leading,
        enabled = item.enabled,
        onClick = {
            if (!item.boxed) onDismiss()
            item.run()
        },
    )
}

/** Boxed in its group's colour in the tiles layout, bare otherwise. */
@Composable
private fun RowIcon(
    icon: ImageVector,
    tint: Color,
) {
    if (LocalAppearance.current.menuShape != MenuShape.Tiles) {
        Icon(icon, contentDescription = null, tint = tint)
        return
    }
    Box(
        Modifier.size(IconBox).clip(RoundedCornerShape(IconCorner)).background(tint.copy(alpha = ICON_FILL)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(IconInBox)) }
}

/** Each a button of its own: its name in a pill, its icon in a circle. */
@Composable
private fun Fan(
    items: List<PopItem>,
    onDismiss: () -> Unit,
) {
    val colours = menuColours()
    val ground = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = PILL)
    val pill = if (LocalAppearance.current.menuLook == MenuLook.Cards) colours.tile else ground
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        for (item in items) {
            val run = {
                onDismiss()
                item.run()
            }
            Row(
                modifier = Modifier.clip(CircleShape).clickable(enabled = item.enabled, onClick = run).padding(FanGap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FanGap * 2),
            ) {
                val scheme = MaterialTheme.colorScheme
                Text(
                    item.label,
                    Modifier.clip(CircleShape).background(pill).padding(PillSide, PillTall),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (item.enabled) scheme.onSurface else scheme.onSurfaceVariant,
                )
                Box(
                    Modifier.size(FanCircle).clip(CircleShape).background(scheme.primary),
                    contentAlignment = Alignment.Center,
                ) { item.icon?.let { Icon(it, contentDescription = null, tint = scheme.onPrimary) } }
            }
        }
    }
}

private val Corner = 18.dp
private val Shadow = 12.dp
private val IconSize = 24.dp
private val IconBox = 32.dp
private val IconInBox = 20.dp
private val IconCorner = 10.dp
private val FanGap = 5.dp
private val FanCircle = 46.dp
private val PillSide = 18.dp
private val PillTall = 10.dp
private const val ICON_FILL = 0.17f
private const val EDGE = 0.14f
private const val SHADE = 0.6f
private const val PILL = 0.96f
