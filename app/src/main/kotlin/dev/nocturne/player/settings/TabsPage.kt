package dev.nocturne.player.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.nocturne.player.library.TabChoices
import dev.nocturne.player.queue.reorderHandle
import dev.nocturne.player.ui.BackRow
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.rememberReorder

/** Tick the library's tabs on or off, and drag them into order. */
@Composable
fun TabsPage(
    tabs: TabChoices,
    onBack: () -> Unit,
) {
    val list = rememberLazyListState()
    val rows = remember(tabs.all) { tabs.all.toMutableStateList() }
    val swap = remember(rows) { { from: Int, to: Int -> rows.add(to, rows.removeAt(from)) } }
    val drop = remember(tabs) { { from: Int, to: Int -> tabs.move(from, to) } }
    val reorder = rememberReorder(list, swap, drop)
    val lifted = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(Modifier.fillMaxSize()) {
        BackRow(onBack, "Library tabs", "Tick to show, drag to reorder")
        SettingSwitch("Keep filters after closing the app", tabs.filters.remember) { tabs.filters.keep(it) }
        LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
            itemsIndexed(rows, key = { _, tab -> tab.page.name }) { index, tab ->
                val placement =
                    if (reorder.index == index) {
                        Modifier.zIndex(1f).graphicsLayer { translationY = reorder.offset }.background(lifted)
                    } else {
                        Modifier.animateItem()
                    }
                val handle = Modifier.reorderHandle(tab.page.name, index, reorder)
                TickRow(tab.page.title, tab.shown, placement, handle) {
                    tabs.setShown(tab.page, !tab.shown)
                }
            }
        }
    }
}

/** A thing to tick on or off, with a handle to drag it by. */
@Composable
fun TickRow(
    title: String,
    ticked: Boolean,
    modifier: Modifier,
    handle: Modifier,
    onToggle: () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onToggle).padding(start = Side),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = ticked, onCheckedChange = null)
        Text(title, modifier = Modifier.weight(1f).padding(start = Side))
        Box(handle.size(HandleTarget), contentAlignment = Alignment.Center) {
            Icon(Glyphs.Handle, contentDescription = "Reorder", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val Side = 16.dp
private val HandleTarget = 56.dp
