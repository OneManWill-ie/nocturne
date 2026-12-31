package dev.nocturne.player.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * One place of the settings, its sections as cards. [at] is the place's name,
 * and after a bar the setting to scroll to and mark out.
 */
@Composable
fun PlacePage(
    at: String,
    onBack: () -> Unit,
) {
    val place = Place.valueOf(at.substringBefore('|'))
    val line = at.substringAfter('|', "")
    SettingsColumn(place.title, onBack) {
        for (section in allSettings) {
            if (section.place == place) key(section.name) { Section(section, line) }
        }
        Spacer(Modifier.height(EndGap))
    }
}

/** A section's card, left out while it has nothing to show. */
@Composable
private fun Section(
    section: SettingSection,
    line: String,
) {
    // Each asked for every time, so that they keep their places.
    val shown = section.entries.filter { key(it.title) { it.shown() } }
    if (shown.isEmpty()) return
    SettingsCard(section.name) { SettingRows(shown, line) }
}

/** Settings one under another, with a line between. */
@Composable
fun SettingRows(
    entries: List<Entry>,
    line: String = "",
) {
    entries.forEachIndexed { index, entry ->
        key(entry.title) {
            if (index > 0) SettingDivider()
            if (entry.title == line) Marked(entry) else entry.row(entry.title)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class) // bringIntoView
@Composable
private fun Marked(entry: Entry) {
    val requester = remember { BringIntoViewRequester() }
    // Once only: coming back from a page of its own stays where it was left.
    var brought by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (brought) return@LaunchedEffect
        // Laid out by the next frame.
        withFrameNanos {}
        requester.bringIntoView()
        brought = true
    }
    val tint = MaterialTheme.colorScheme.primary.copy(alpha = MARK)
    Column(Modifier.bringIntoViewRequester(requester).background(tint)) { entry.row(entry.title) }
}

private val EndGap = 24.dp
private const val MARK = 0.18f
