package dev.nocturne.player

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.font.FontWeight

private val NocturneType =
    Typography().run {
        copy(
            headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold),
            titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold),
            bodyLarge = bodyLarge.copy(fontWeight = FontWeight.SemiBold),
        )
    }

@Composable
fun NocturneTheme(content: @Composable () -> Unit) {
    val appearance = rememberAppearance()
    CompositionLocalProvider(LocalAppearance provides appearance) {
        MaterialTheme(colorScheme = colorsFor(appearance), typography = NocturneType, content = content)
    }
}
