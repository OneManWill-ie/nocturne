package dev.nocturne.player.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.nocturne.player.nowplaying.InfoPanelStore
import dev.nocturne.player.nowplaying.NowButtonChoices
import dev.nocturne.player.queue.reorderHandle
import dev.nocturne.player.ui.AppearanceStore
import dev.nocturne.player.ui.BackRow
import dev.nocturne.player.ui.LocalAppearance
import dev.nocturne.player.ui.SectionTitle
import dev.nocturne.player.ui.rememberReorder

/** Star ratings on or off, and which buttons the row under the player has. */
@Composable
fun ButtonRowPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val choices = remember(context) { NowButtonChoices(context) }
    val list = rememberLazyListState()
    val rows = remember(choices.all) { choices.all.toMutableStateList() }
    // The two rows above the buttons are not part of what is reordered.
    val swap = remember(rows) { { from: Int, to: Int -> rows.add(to - LEAD, rows.removeAt(from - LEAD)) } }
    val drop = remember(choices) { { from: Int, to: Int -> choices.move(from - LEAD, to - LEAD) } }
    val reorder = rememberReorder(list, swap, drop, fixed = LEAD)
    val lifted = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(Modifier.fillMaxSize()) {
        BackRow(onBack, "Stars and button row", "Tick to show, drag to reorder")
        LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
            item {
                StarsSwitch()
                UpNextSwitch()
            }
            item { SectionTitle("Buttons under the player") }
            itemsIndexed(rows, key = { _, placed -> placed.button.name }) { index, placed ->
                val at = index + LEAD
                val placement =
                    if (reorder.index == at) {
                        Modifier.zIndex(1f).graphicsLayer { translationY = reorder.offset }.background(lifted)
                    } else {
                        Modifier.animateItem()
                    }
                val handle = Modifier.reorderHandle(placed.button.name, at, reorder)
                TickRow(placed.button.title, placed.shown, placement, handle) {
                    choices.setShown(placed.button, !placed.shown)
                }
            }
        }
    }
}

@Composable
private fun StarsSwitch() {
    val context = LocalContext.current
    val store = remember(context) { AppearanceStore(context) }
    val appearance = LocalAppearance.current
    SettingSwitch("Star ratings", appearance.stars) { store.save(appearance.copy(stars = it)) }
    SettingNote(
        "Off also takes the stars out of menus, and hides the rated playlists and sorting by rating.",
        Modifier.padding(SettingSide, 0.dp),
    )
}

@Composable
private fun UpNextSwitch() {
    val context = LocalContext.current
    val store = remember(context) { InfoPanelStore(context) }
    var swipes by remember { mutableStateOf(store.swipes) }
    SettingSwitch("Swipe the bottom line for the next song", swipes) {
        swipes = it
        store.swipes = it
    }
    SettingNote("Off, it only ever shows the format.", Modifier.padding(SettingSide, 0.dp))
}

private const val LEAD = 2
