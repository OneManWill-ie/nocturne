package dev.nocturne.player.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.nocturne.library.tags.FolderArt
import dev.nocturne.player.art.PageColours
import dev.nocturne.player.art.forgetCovers
import dev.nocturne.player.ui.Accent
import dev.nocturne.player.ui.Appearance
import dev.nocturne.player.ui.AppearanceStore
import dev.nocturne.player.ui.FlacLine
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.LocalAppearance
import dev.nocturne.player.ui.LossyLine
import dev.nocturne.player.ui.SectionTitle
import dev.nocturne.player.ui.menu.MenuLook
import dev.nocturne.player.ui.menu.MenuShape
import kotlin.math.roundToInt

/** Accent, background and how much of the cover shows behind it all. */
@Composable
fun AppearancePage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { AppearanceStore(context) }
    val appearance = LocalAppearance.current
    SettingsColumn("Appearance", onBack) {
        SectionTitle("Accent colour")
        Swatches(appearance.accent) { store.save(appearance.copy(accent = it)) }
        SettingSwitch("Match the playing song's cover", appearance.fromCover) {
            store.save(appearance.copy(fromCover = it))
        }
        SectionTitle("Background")
        PageChoices(listOf(false, true), appearance.black, ::backgroundLabel) {
            store.save(appearance.copy(black = it))
        }
        CoverArtSettings(appearance, store)
        SectionTitle("Artist and album pages take colour from")
        PageChoices(PageColours.entries, appearance.pageColours, PageColours::label) {
            store.save(appearance.copy(pageColours = it))
        }
        MenuSettings(appearance, store)
        PlayingRowSettings(appearance, store)
        SectionTitle("Now Playing")
        SettingSwitch("Scroll names too long to fit", appearance.scrollNames) {
            store.save(appearance.copy(scrollNames = it))
        }
        SettingNote("Under the player, a lossless file shows", Modifier.padding(SettingSide, 0.dp))
        PageChoices(FlacLine.entries, appearance.flacLine, FlacLine::label) {
            store.save(appearance.copy(flacLine = it))
        }
        SettingNote("A lossy file (Opus, MP3, AAC) shows", Modifier.padding(SettingSide, 0.dp))
        PageChoices(LossyLine.entries, appearance.lossyLine, LossyLine::label) {
            store.save(appearance.copy(lossyLine = it))
        }
    }
}

@Composable
private fun MenuSettings(
    appearance: Appearance,
    store: AppearanceStore,
) {
    SectionTitle("Menu look")
    PageChoices(MenuLook.entries, appearance.menuLook, MenuLook::label, MenuLook::detail) {
        store.save(appearance.copy(menuLook = it))
    }
    SectionTitle("Menu button layout")
    PageChoices(MenuShape.entries, appearance.menuShape, MenuShape::label, MenuShape::detail) {
        store.save(appearance.copy(menuShape = it))
    }
    SettingSwitch("Words under the buttons", appearance.menuWords) {
        store.save(appearance.copy(menuWords = it))
    }
}

@Composable
private fun CoverArtSettings(
    appearance: Appearance,
    store: AppearanceStore,
) {
    SectionTitle("Cover art")
    SettingSwitch("Use the folder's picture when a song has none", appearance.folderArt) {
        store.save(appearance.copy(folderArt = it))
        FolderArt.enabled = it
        forgetCovers()
    }
    SettingNote(
        "Files named cover, folder, front or AlbumArt. Android 11 and later needs All files access.",
        Modifier.padding(SettingSide, 0.dp),
    )
    val percent = (appearance.cover * PERCENT).roundToInt()
    val shown = if (percent == 0) "Off" else "$percent%"
    SettingSlider("Behind every screen: $shown", appearance.cover, 0f..MOST_COVER) {
        // Whole steps of five, so Off is easy to find.
        store.save(appearance.copy(cover = (it * STEPS).roundToInt() / STEPS))
    }
    SettingNote("For pure black, choose Black and turn this off.", Modifier.padding(SettingSide, 0.dp))
}

@Composable
private fun PlayingRowSettings(
    appearance: Appearance,
    store: AppearanceStore,
) {
    SectionTitle("The playing song in the queue")
    SettingSwitch("Pin it to the edge once scrolled past", appearance.queuePin) {
        store.save(appearance.copy(queuePin = it))
    }
    SettingSwitch("Moving bars on its cover", appearance.queueBars) {
        store.save(appearance.copy(queueBars = it))
    }
    SettingSwitch("Fill the row as it plays", appearance.queueFill) {
        store.save(appearance.copy(queueFill = it))
    }
    if (appearance.queueFill) {
        PageChoices(listOf(false, true), appearance.queueFillDown, ::fillLabel) {
            store.save(appearance.copy(queueFillDown = it))
        }
    }
}

private fun fillLabel(down: Boolean): String = if (down) "From top to bottom" else "From left to right"

private fun backgroundLabel(black: Boolean): String = if (black) "Black (AMOLED)" else "Dark"

@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun Swatches(
    selected: Accent,
    onSelect: (Accent) -> Unit,
) {
    FlowRow(
        modifier = Modifier.padding(SettingSide, 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for (accent in Accent.entries) {
            Box(
                modifier =
                    Modifier.size(SwatchSize)
                        .clip(CircleShape)
                        .background(accent.colour)
                        .selectable(accent == selected, role = Role.RadioButton) { onSelect(accent) }
                        .semantics { contentDescription = accent.name },
                contentAlignment = Alignment.Center,
            ) {
                if (accent == selected) {
                    Icon(Glyphs.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}

private const val PERCENT = 100
private const val MOST_COVER = 0.7f
private const val STEPS = 20f
private val SwatchSize = 48.dp
