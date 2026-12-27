package dev.nocturne.player.ui

import androidx.compose.ui.window.DialogProperties

/**
 * A dialog over the whole screen that is told where the system bars are, so
 * that its content can keep clear of them.
 */
val FullScreenDialog = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
