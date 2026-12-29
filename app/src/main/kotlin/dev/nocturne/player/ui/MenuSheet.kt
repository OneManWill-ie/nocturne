@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.nocturne.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nocturne.player.library.MenuChoice
import dev.nocturne.player.library.MenuSection
import dev.nocturne.player.pictures.GroupArt
import dev.nocturne.player.pictures.Subject
import kotlinx.coroutines.launch

/**
 * A menu that rises from the bottom: what it is about, the common actions as a row
 * of icons, then the rest by name.
 */
@Composable
fun MenuSheet(
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
    buttons: List<MenuChoice>,
    rows: List<MenuChoice>,
    /** More rows under a heading of their own. */
    section: MenuSection? = null,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf(false) }
    val pick: (MenuChoice) -> Unit = { choice ->
        if (!picked) {
            picked = true
            choice.run()
            scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = SheetGap)) {
            header()
            if (buttons.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = SheetGap)) {
                    for (choice in buttons) SheetButton(choice, Modifier.weight(1f)) { pick(choice) }
                }
            }
            if (rows.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = SheetGap))
            for (choice in rows) SheetRow(choice) { pick(choice) }
            if (section != null && section.rows.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = SheetGap))
                SectionTitle(section.title)
                for (choice in section.rows) SheetRow(choice) { pick(choice) }
            }
        }
    }
}

@Composable
private fun SheetButton(
    choice: MenuChoice,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val words = LocalAppearance.current.menuWords
    Column(
        modifier = modifier.clickable(role = Role.Button, onClick = onClick).padding(vertical = ButtonPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            choice.icon,
            // With the word showing, a screen reader would say it twice.
            contentDescription = choice.label.takeUnless { words },
            tint = if (choice.lit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(ButtonIcon),
        )
        if (words) {
            val style = MaterialTheme.typography.labelMedium
            Text(choice.word, Modifier.padding(top = WordGap), style = style, maxLines = 1)
        }
    }
}

@Composable
private fun SheetRow(
    choice: MenuChoice,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(HeaderSide, RowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HeaderSide),
    ) {
        Icon(choice.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            val name = MaterialTheme.typography.bodyLarge
            Text(choice.label, style = name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (choice.detail.isNotEmpty()) {
                Text(
                    choice.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The cover and name of what the menu is for, with anything [extra] under the
 * name, all centred in the space beside the cover.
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
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = HeaderSide, end = HeaderSide, bottom = SheetGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HeaderSide),
    ) {
        GroupArt(
            subject = subject,
            artPath = artPath,
            sizePx = with(LocalDensity.current) { HeaderArt.roundToPx() },
            corner = HeaderCorner,
            modifier = Modifier.size(HeaderArt),
        )
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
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
    }
}

private val HeaderSide = 16.dp
private val HeaderArt = 64.dp
private val HeaderCorner = 8.dp
private val SheetGap = 8.dp
private val ButtonPadding = 14.dp
private val ButtonIcon = 28.dp
private val WordGap = 6.dp
private val RowPadding = 14.dp
