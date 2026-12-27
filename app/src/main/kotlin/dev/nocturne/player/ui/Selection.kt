@file:Suppress("MatchingDeclarationName") // the selection and what rows do with it

package dev.nocturne.player.ui

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.nocturne.library.db.TrackEntity

/** One row that can be picked; [key] tells two entries of the same song apart. */
class Pick(val key: String, val track: TrackEntity)

fun picks(tracks: List<TrackEntity>): List<Pick> = tracks.map { Pick(it.id.toString(), it) }

/** Several songs picked out of one list. Empty means nobody is picking. */
class Selection {
    private var rows = emptyList<Pick>()
    private var anchor = ""

    var chosen by mutableStateOf(emptySet<String>())
        private set

    /** Set when the list is a playlist: takes the picked rows out of it. */
    var remove: ((Set<String>) -> Unit)? = null
        private set

    val isActive: Boolean get() = chosen.isNotEmpty()

    /** The picked songs, in the order the list had them. */
    val tracks: List<TrackEntity> get() = rows.filter { it.key in chosen }.map { it.track }

    fun start(
        list: List<Pick>,
        key: String,
        remove: ((Set<String>) -> Unit)? = null,
    ) {
        rows = list
        anchor = key
        this.remove = remove
        chosen = setOf(key)
    }

    fun toggle(key: String) {
        anchor = key
        chosen = if (key in chosen) chosen - key else chosen + key
    }

    /** Picks everything from the last row touched to [key]. */
    fun extendTo(key: String) {
        val from = rows.indexOfFirst { it.key == anchor }
        val to = rows.indexOfFirst { it.key == key }
        if (from < 0 || to < 0) return toggle(key)
        anchor = key
        chosen = chosen + rows.subList(minOf(from, to), maxOf(from, to) + 1).map { it.key }
    }

    fun selectAll() {
        chosen = rows.mapTo(LinkedHashSet()) { it.key }
    }

    fun clear() {
        chosen = emptySet()
    }
}

val LocalSelection = compositionLocalOf { Selection() }

/** What a song row does when touched, which depends on whether songs are being picked. */
class RowTaps(val selected: Boolean, val picking: Boolean, val onClick: () -> Unit, val onLongClick: () -> Unit)

@Composable
fun rowTaps(
    key: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
): RowTaps {
    val selection = LocalSelection.current
    if (!selection.isActive) return RowTaps(selected = false, picking = false, onClick, onLongClick)
    return RowTaps(
        selected = key in selection.chosen,
        picking = true,
        onClick = { selection.toggle(key) },
        onLongClick = { selection.extendTo(key) },
    )
}

/** The ground under a picked row. */
@Composable
fun Modifier.picked(selected: Boolean): Modifier =
    if (selected) background(MaterialTheme.colorScheme.primary.copy(alpha = PICKED_ALPHA)) else this

private const val PICKED_ALPHA = 0.2f
