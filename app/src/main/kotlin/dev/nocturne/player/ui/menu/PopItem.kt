package dev.nocturne.player.ui.menu

import androidx.compose.ui.graphics.vector.ImageVector

/** One line of a small menu: something to do, something to choose, or a box to tick. */
class PopItem(
    val label: String,
    val icon: ImageVector? = null,
    /** Whether it is the one chosen, in a menu of choices; null for something to do. */
    val ticked: Boolean? = null,
    /** A box to tick, which leaves the menu up. */
    val boxed: Boolean = false,
    val enabled: Boolean = true,
    val run: () -> Unit,
)
