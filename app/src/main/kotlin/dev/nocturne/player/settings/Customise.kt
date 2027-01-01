package dev.nocturne.player.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import dev.nocturne.player.DetailKind
import dev.nocturne.player.art.LocalCover
import dev.nocturne.player.ui.menu.PopupBlock
import dev.nocturne.player.ui.menu.PopupSheet
import dev.nocturne.player.ui.menu.PopupTitle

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
 * [screen]'s settings in a popup low enough, and over a shade light enough, to
 * watch them take effect behind it.
 */
@Composable
fun CustomiseSheet(
    screen: Customise,
    onDismiss: () -> Unit,
) {
    val host = LocalSettingsHost.current
    val entries = remember(screen) { screen.entries() }
    val header: @Composable () -> Unit = { PopupTitle(screen.title) }
    PopupSheet(LocalCover.current, onDismiss, header, watch = true) {
        // Each asked for every time, so that they keep their places.
        val shown = entries.filter { key(it.title) { it.shown() } }
        PopupBlock(padded = false) { SettingRows(shown) }
        PopupBlock(padded = false) {
            if (screen == Customise.NowPlaying) {
                SettingLink("Sound", "ReplayGain and fades") {
                    host.open(DetailKind.SettingsPlace, Place.Sound.name)
                }
                SettingDivider()
            }
            SettingLink("All these settings") { host.open(DetailKind.SettingsPlace, screen.all) }
        }
    }
}
