@file:Suppress("MagicNumber") // colour values

package dev.nocturne.player

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

/** Dark-first palette (spec-ui §5): near-black surfaces, one warm accent. */
private val NocturneColors =
    darkColorScheme(
        primary = Color(0xFFFFB454),
        onPrimary = Color(0xFF231500),
        // Chosen chips, tonal buttons and unfilled slider tracks: clear of the dialogs' grey.
        secondaryContainer = Color(0xFF5A4322),
        onSecondaryContainer = Color(0xFFFFDDB0),
        background = Color(0xFF0E0E11),
        onBackground = Color(0xFFF2F2F5),
        surface = Color(0xFF0E0E11),
        onSurface = Color(0xFFF2F2F5),
        surfaceVariant = Color(0xFF1B1B20),
        onSurfaceVariant = Color(0xFFA3A3AE),
        surfaceContainer = Color(0xFF18181D),
    )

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
    MaterialTheme(colorScheme = NocturneColors, typography = NocturneType, content = content)
}
