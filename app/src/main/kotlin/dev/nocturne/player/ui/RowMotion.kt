package dev.nocturne.player.ui

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.ui.Modifier

/**
 * For a row that slides to its new place when the list is rearranged, and
 * never fades: faded in, rows stayed unseen for as long as the grip kept
 * jumping the list on to more of them.
 */
fun LazyItemScope.slidingRow(): Modifier {
    return Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
}
