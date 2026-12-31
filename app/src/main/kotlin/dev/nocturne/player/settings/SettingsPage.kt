package dev.nocturne.player.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import dev.nocturne.player.DetailKind
import dev.nocturne.player.ui.BackRow
import dev.nocturne.player.ui.Glyphs

/** The settings: a search over everything, and the places to look. */
@Composable
fun SettingsPage(onBack: () -> Unit) {
    // Saved, so coming back from a page finds the search as it was left.
    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        BackRow(onBack, "Settings")
        SearchPill(query) { query = it }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = EndGap)) {
            if (query.isBlank()) Places() else Results(query)
        }
    }
}

@Composable
private fun SearchPill(
    query: String,
    onChange: (String) -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(PillSide, PillGap)
                .heightIn(min = PillHeight)
                .clip(CircleShape)
                .background(colours.surfaceContainerHigh)
                .padding(start = PillSide),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PillGap),
    ) {
        Icon(Glyphs.Search, contentDescription = null, tint = colours.onSurfaceVariant)
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Search settings", color = colours.onSurfaceVariant)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colours.onSurface),
                cursorBrush = SolidColor(colours.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onChange("") }) { Icon(Glyphs.Close, "Clear the search") }
        }
    }
}

@Composable
private fun Places() {
    val host = LocalSettingsHost.current
    for (place in Place.entries) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .clickable { host.open(DetailKind.SettingsPlace, place.name) }
                    .padding(PillSide, PlaceGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PillSide),
        ) {
            Box(
                Modifier.size(IconRound).clip(CircleShape).background(place.tint.copy(alpha = TINT)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(place.icon, contentDescription = null, tint = place.tint, modifier = Modifier.size(IconSize))
            }
            Column(Modifier.weight(1f)) {
                Text(place.title, style = MaterialTheme.typography.bodyLarge)
                SettingNote(place.detail)
            }
            Icon(
                Glyphs.Down,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Chevron).rotate(ONWARDS),
            )
        }
    }
}

/** What the search found, each usable as it stands, under the way to where it lives. */
@Composable
private fun Results(query: String) {
    val host = LocalSettingsHost.current
    // Each asked for every time, so that they keep their places.
    val found = findSettings(query).filter { key(it.entry.title) { it.entry.shown() } }
    if (found.isEmpty()) {
        SettingNote("Nothing by that name.", Modifier.padding(SettingSide))
        return
    }
    SettingsCard("${found.size} ${if (found.size == 1) "result" else "results"}") {
        found.forEachIndexed { index, match ->
            key(match.entry.title) {
                if (index > 0) SettingDivider()
                val place = match.section.place
                Text(
                    "${place.title} › ${match.section.name}",
                    style = MaterialTheme.typography.labelMedium,
                    color = place.tint,
                    modifier =
                        Modifier.fillMaxWidth()
                            .clickable { host.open(DetailKind.SettingsPlace, "${place.name}|${match.entry.title}") }
                            .padding(SettingSide, PillGap),
                )
                match.entry.row(match.entry.title)
            }
        }
    }
}

private val PillSide = 14.dp
private val PillGap = 8.dp
private val PillHeight = 48.dp
private val PlaceGap = 9.dp
private val IconRound = 40.dp
private val IconSize = 21.dp
private val Chevron = 18.dp
private val EndGap = 24.dp
private const val TINT = 0.16f
private const val ONWARDS = -90f
