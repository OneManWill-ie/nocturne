package dev.nocturne.player.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import dev.nocturne.player.DetailKind

/**
 * A screen whose settings can be changed without leaving it: those named in
 * [lines], and the way to the rest of them at [all].
 */
enum class Customise(
    val title: String,
    val lines: List<String>,
    val all: String,
) {
    ArtistPage(
        "Customise artist pages",
        listOf(
            "Cover picture at the top",
            "Logo size",
            "Swipe between logos",
            "Albums",
            "Albums in a row",
            "All songs",
        ),
        "Lists|Cover picture at the top",
    ),
    NowPlaying(
        "Customise this screen",
        listOf(
            "Lyrics over the cover",
            "Star ratings",
            "Buttons under the player",
            "Previous and next album buttons",
            "Black circles behind the buttons",
            "Translated titles",
            "Title marks",
            "Scroll names too long to fit",
            "Swipe the bottom line for the next song",
        ),
        "NowPlaying",
    ),
    ;

    /** The settings themselves, in the order named. */
    fun entries(sections: List<SettingSection> = allSettings): List<Entry> {
        val byTitle = sections.flatMap { it.entries }.associateBy { it.title }
        return lines.mapNotNull(byTitle::get)
    }
}

/**
 * [screen]'s settings in a sheet low enough, and over a shade light enough, to
 * watch them take effect behind it.
 */
@OptIn(ExperimentalMaterial3Api::class) // the sheet
@Composable
fun CustomiseSheet(
    screen: Customise,
    onDismiss: () -> Unit,
) {
    val host = LocalSettingsHost.current
    val entries = remember(screen) { screen.entries() }
    val tallest = (LocalConfiguration.current.screenHeightDp * TALLEST).dp
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        scrimColor = Color.Black.copy(alpha = SHADE),
    ) {
        Column(Modifier.heightIn(max = tallest).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Text(screen.title, Modifier.padding(horizontal = TitleSide), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(Gap))
            // Each asked for every time, so that they keep their places.
            val shown = entries.filter { key(it.title) { it.shown() } }
            SettingsCard("") { SettingRows(shown) }
            Box(Modifier.height(Gap))
            SettingsCard("") {
                if (screen == Customise.NowPlaying) {
                    SettingLink("Sound", "ReplayGain and fades") {
                        host.open(DetailKind.SettingsPlace, Place.Sound.name)
                    }
                    SettingDivider()
                }
                SettingLink("All these settings") { host.open(DetailKind.SettingsPlace, screen.all) }
            }
            Spacer(Modifier.height(Gap))
        }
    }
}

private val TitleSide = 20.dp
private val Gap = 12.dp
private const val TALLEST = 0.62f
private const val SHADE = 0.2f
