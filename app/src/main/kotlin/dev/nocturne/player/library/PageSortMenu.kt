package dev.nocturne.player.library

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.nocturne.library.browse.SortKey
import dev.nocturne.player.DetailKind
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.LocalAppearance

/** The sort button on a page of one thing's songs. */
@Composable
fun PageSortButton(
    kind: DetailKind,
    sort: PageSort,
    onSort: (PageSort) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val stars = LocalAppearance.current.stars
    val pick: (PageSort) -> Unit = {
        open = false
        onSort(it)
    }
    Box {
        IconButton(onClick = { open = true }) { Icon(Glyphs.Sort, contentDescription = "Sort songs") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Choice(usualOrderName(kind), sort.key == null) { pick(PageSort()) }
            for (key in pageSortKeys(kind)) {
                if (key == SortKey.Rating && !stars && sort.key != key) continue
                Choice(keyName(key), sort.key == key) { pick(PageSort(key)) }
            }
            HorizontalDivider()
            Choice("Reversed", sort.reversed) { pick(sort.copy(reversed = !sort.reversed)) }
        }
    }
}

@Composable
private fun Choice(
    label: String,
    chosen: Boolean,
    onClick: () -> Unit,
) = DropdownMenuItem(
    text = { Text(label) },
    leadingIcon = { if (chosen) Icon(Glyphs.Check, contentDescription = "Chosen") },
    onClick = onClick,
)

private fun keyName(key: SortKey): String =
    when (key) {
        SortKey.Name -> "Title"
        SortKey.Added -> "Date added"
        else -> key.name
    }
