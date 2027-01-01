package dev.nocturne.player.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.nocturne.library.browse.ORIGINAL_VERSION
import dev.nocturne.player.library.VersionSettings
import dev.nocturne.player.queue.reorderHandle
import dev.nocturne.player.ui.BackRow
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.rememberReorder

/** The words that mark a version, dragged into the order they are preferred in. */
@Composable
internal fun VersionWordsPage(
    settings: VersionSettings,
    save: (VersionSettings) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        BackRow(onBack, "Version words", "An album shows its version highest in this list")
        AddWord { save(settings.adding(it)) }
        SettingNote(
            "\"Original\" is the album with no version in its name.",
            Modifier.padding(SettingSide, 4.dp),
        )
        Words(settings, save)
    }
}

@Composable
private fun Words(
    settings: VersionSettings,
    save: (VersionSettings) -> Unit,
) {
    val list = rememberLazyListState()
    val rows = remember(settings.words) { settings.words.toMutableStateList() }
    val swap = remember(rows) { { from: Int, to: Int -> rows.add(to, rows.removeAt(from)) } }
    val drop = remember(rows) { { _: Int, _: Int -> save(settings.copy(words = rows.toList())) } }
    val reorder = rememberReorder(list, swap, drop)
    val lifted = MaterialTheme.colorScheme.surfaceContainerHigh
    LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
        itemsIndexed(rows, key = { _, word -> word }) { index, word ->
            val placement =
                if (reorder.index == index) {
                    Modifier.zIndex(1f).graphicsLayer { translationY = reorder.offset }.background(lifted)
                } else {
                    Modifier.animateItem()
                }
            val handle = Modifier.reorderHandle(word, index, reorder)
            WordRow(word, placement, handle) { save(settings.removing(word)) }
        }
    }
}

@Composable
private fun WordRow(
    word: String,
    modifier: Modifier,
    handle: Modifier,
    onRemove: () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = SettingSide),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(word, modifier = Modifier.weight(1f))
        if (word != ORIGINAL_VERSION) {
            IconButton(onClick = onRemove) { Icon(Glyphs.Close, contentDescription = "Remove $word") }
        }
        Box(handle.size(HandleTarget), contentAlignment = Alignment.Center) {
            Icon(Glyphs.Handle, contentDescription = "Reorder", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AddWord(onAdd: (String) -> Unit) {
    var word by remember { mutableStateOf("") }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = SettingSide),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = word,
            onValueChange = { word = it },
            label = { Text("Another word") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            enabled = word.isNotBlank(),
            onClick = {
                onAdd(word)
                word = ""
            },
        ) { Text("Add") }
    }
}

private val HandleTarget = 56.dp
