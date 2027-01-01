package dev.nocturne.player.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

/*
 * A lazy list holds on to the row that is first on screen, so what arrives above
 * it (a song just synced, at the head of Recently added) lands out of sight. A
 * list showing its very top is held at the top instead; one scrolled any way
 * down is left where it is.
 */

/** Keeps a list at its top when [first], the row that heads it, changes. */
@Composable
fun StayAtTop(
    state: LazyListState,
    first: Any?,
) {
    // Runs before the list is measured again, while the position is still the old one.
    DisposableEffect(state, first) {
        if (state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0) state.requestScrollToItem(0)
        onDispose {}
    }
}

/** As above, for a grid. */
@Composable
fun StayAtTop(
    state: LazyGridState,
    first: Any?,
) {
    DisposableEffect(state, first) {
        if (state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0) state.requestScrollToItem(0)
        onDispose {}
    }
}
