package dev.nocturne.player.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.nocturne.player.ui.Accent
import dev.nocturne.player.ui.Glyphs

/** The accent colours, one circle each. */
@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
internal fun AccentSwatches(title: String) {
    val appearance = Stores.appearance.current()
    val context = LocalContext.current.applicationContext
    Column {
        SettingHeading(title)
        FlowRow(
            modifier = Modifier.padding(SettingSide, 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (accent in Accent.entries) {
                Swatch(accent, accent == appearance.accent) {
                    Stores.appearance.save(context, appearance.copy(accent = accent))
                }
            }
        }
    }
}

@Composable
private fun Swatch(
    accent: Accent,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Box(
        modifier =
            Modifier.size(SwatchSize)
                .clip(CircleShape)
                .background(accent.colour)
                .selectable(selected, role = Role.RadioButton, onClick = onSelect)
                .semantics { contentDescription = accent.name },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Glyphs.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
    }
}

private val SwatchSize = 40.dp
