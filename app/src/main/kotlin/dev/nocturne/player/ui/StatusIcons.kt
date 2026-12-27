package dev.nocturne.player.ui

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** While [dark], the clock and battery are drawn dark, to be seen on something pale. */
@Composable
fun DarkStatusIcons(dark: Boolean) {
    val view = LocalView.current
    DisposableEffect(dark) {
        val window = (view.context as? Activity)?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.isAppearanceLightStatusBars = dark
        onDispose { bars?.isAppearanceLightStatusBars = false }
    }
}
