package dev.nocturne.player.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import dev.nocturne.player.art.loadCoverColour
import dev.nocturne.player.library.LocalMarks
import dev.nocturne.player.library.rememberMarkChoices

private val NocturneType =
    Typography().run {
        copy(
            headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold),
            titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold),
            bodyLarge = bodyLarge.copy(fontWeight = FontWeight.SemiBold),
        )
    }

/** Within [content] the accent follows the cover of the file at [path], if so chosen. */
@Composable
fun CoverAccent(
    path: String?,
    content: @Composable () -> Unit,
) {
    val appearance = LocalAppearance.current
    var found by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(path, appearance.fromCover) {
        if (appearance.fromCover) found = path?.let { loadCoverColour(it) }?.let(::Color)
    }
    val chosen = found.takeIf { appearance.fromCover } ?: appearance.accent.colour
    val accent by animateColorAsState(chosen, label = "accent")
    MaterialTheme(colorScheme = colorsFor(appearance, accent), typography = NocturneType, content = content)
}

@Composable
fun NocturneTheme(content: @Composable () -> Unit) {
    val appearance = rememberAppearance()
    CompositionLocalProvider(LocalAppearance provides appearance, LocalMarks provides rememberMarkChoices()) {
        MaterialTheme(colorScheme = colorsFor(appearance), typography = NocturneType, content = content)
    }
}
