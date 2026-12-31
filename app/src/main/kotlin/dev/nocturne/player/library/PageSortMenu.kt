package dev.nocturne.player.library

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.nocturne.library.browse.SortKey
import dev.nocturne.player.DetailKind
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.LocalAppearance
import dev.nocturne.player.ui.menu.PopItem
import dev.nocturne.player.ui.menu.PopMenu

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
        val keys = pageSortKeys(kind).filter { it != SortKey.Rating || stars || sort.key == it }
        val orders =
            listOf(PopItem(usualOrderName(kind), ticked = sort.key == null) { pick(PageSort()) }) +
                keys.map { key -> PopItem(keyName(key), ticked = sort.key == key) { pick(PageSort(key)) } }
        val reversed =
            PopItem("Reversed", ticked = sort.reversed) { pick(sort.copy(reversed = !sort.reversed)) }
        PopMenu(open, { open = false }, listOf(orders, listOf(reversed)))
    }
}

private fun keyName(key: SortKey): String =
    when (key) {
        SortKey.Name -> "Title"
        SortKey.Added -> "Date added"
        else -> key.name
    }
