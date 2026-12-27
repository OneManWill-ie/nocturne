package dev.nocturne.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/** Whether the screen is on its side, so pages set things beside each other. */
@Composable
fun isWide(): Boolean {
    val screen = LocalConfiguration.current
    return screen.screenWidthDp > screen.screenHeightDp
}
