package dev.nocturne.player.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nocturne.player.library.MenuChoice
import dev.nocturne.player.library.MenuSection
import dev.nocturne.player.pictures.GroupArt
import dev.nocturne.player.pictures.Subject
import dev.nocturne.player.ui.LocalAppearance
import dev.nocturne.player.ui.SectionTitle

/**
 * A menu for one thing: what it is, the common actions as buttons, then the rest
 * by name, in [groups] that belong together. How it looks and how it is laid out
 * are both settings.
 */
@Composable
fun MenuSheet(
    artPath: String?,
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
    buttons: List<MenuChoice>,
    groups: List<MenuSection>,
) {
    var picked by remember { mutableStateOf(false) }
    PopupSheet(artPath, onDismiss, header) { close ->
        val pick: (MenuChoice) -> Unit = { choice ->
            if (!picked) {
                picked = true
                choice.run()
                close()
            }
        }
        if (buttons.isNotEmpty()) MenuButtons(buttons, pick)
        groups.filter { it.rows.isNotEmpty() }.forEachIndexed { index, group ->
            if (group.title.isNotEmpty()) SectionTitle(group.title)
            MenuBlock(group.rows, index, pick)
        }
    }
}

/**
 * The cover and name of what the menu is for, with anything [extra] under the
 * name: side by side, or with a large cover in the middle.
 */
@Composable
fun SheetHeader(
    artPath: String?,
    title: String,
    detail: String,
    /** Whose icon goes in place of the cover, where they have one. */
    subject: Subject? = null,
    /** Kept last, so that a block written after the call is this one. */
    extra: @Composable () -> Unit = {},
) {
    val art: @Composable (Dp, Dp) -> Unit = { size, corner ->
        val pixels = with(LocalDensity.current) { size.roundToPx() }
        GroupArt(subject, artPath, pixels, corner, Modifier.size(size))
    }
    val words: @Composable () -> Unit = {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (detail.isNotEmpty()) {
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        extra()
    }
    if (LocalAppearance.current.menuShape == MenuShape.Art) {
        Column(Modifier.fillMaxWidth().padding(HeaderSide, 0.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            art(LargeArt, LargeCorner)
            Column(Modifier.padding(top = LargeGap), horizontalAlignment = Alignment.CenterHorizontally) { words() }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(HeaderSide, 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HeaderSide),
        ) {
            art(HeaderArt, HeaderCorner)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { words() }
        }
    }
}

private val HeaderSide = 16.dp
private val HeaderArt = 72.dp
private val HeaderCorner = 12.dp
private val LargeArt = 132.dp
private val LargeCorner = 18.dp
private val LargeGap = 12.dp
