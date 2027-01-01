@file:Suppress("MagicNumber") // colour values

package dev.nocturne.player.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import dev.nocturne.player.settings.places.accountSettings
import dev.nocturne.player.settings.places.carSettings
import dev.nocturne.player.settings.places.gestureSettings
import dev.nocturne.player.settings.places.librarySettings
import dev.nocturne.player.settings.places.listSettings
import dev.nocturne.player.settings.places.lookSettings
import dev.nocturne.player.settings.places.lyricSettings
import dev.nocturne.player.settings.places.nowPlayingSettings
import dev.nocturne.player.settings.places.pictureSettings
import dev.nocturne.player.settings.places.soundSettings
import dev.nocturne.player.ui.Glyphs

/** The short list the settings open on: each a place to look. */
enum class Place(val title: String, val detail: String, val icon: ImageVector, val tint: Color) {
    Library("Library and files", "Folder, scanning, tags, favourites", Glyphs.Folder, Color(0xFF9FB3FF)),
    Look("Look", "Colours, background, menus, widgets", Glyphs.Colour, Color(0xFFF2A7C3)),
    Lists("Lists and pages", "Tabs, sorting, artist and album pages", Glyphs.Queue, Color(0xFF8FD6B4)),
    Pictures("Pictures and band info", "Logos, icons, members", Glyphs.Picture, Color(0xFFE8C37A)),
    NowPlaying("Now Playing", "Buttons, stars, titles, marks", Glyphs.Album, Color(0xFFD7A8FF)),
    Lyrics("Lyrics", "Showing, timing, finding, saving", Glyphs.Lyrics, Color(0xFF7FD3E6)),
    Sound("Sound and playback", "ReplayGain, fades, sleep timer", Glyphs.Analysis, Color(0xFFF0A58A)),
    Gestures("Gestures", "Swiping, holding and scrolling", Glyphs.Swipe, Color(0xFFC0D67A)),
    Car("Car, Bluetooth and notification", "What happens when you connect or tap", Glyphs.Car, Color(0xFFA9B4C8)),
    Accounts("Accounts, backup and logs", "Last.fm, updates, export and import", Glyphs.Globe, Color(0xFFB7B9C4)),
}

/** One setting, known by its [title]: it is shown in its place, found by search and lent to Customise. */
class Entry(
    val title: String,
    /** What else it is found by, such as the note under it. */
    val words: String = "",
    /** Whether it has anything to change just now. */
    val shown: @Composable () -> Boolean = { true },
    /** The control itself; handed the title so that it is written once. */
    val row: @Composable (String) -> Unit,
)

/** A headed block of settings in a place. */
class SettingSection(val place: Place, val name: String, val entries: List<Entry>)

/** Every setting there is, in the order it is listed. */
val allSettings: List<SettingSection> by lazy {
    librarySettings() + lookSettings() + listSettings() + pictureSettings() + nowPlayingSettings() +
        lyricSettings() + soundSettings() + gestureSettings() + carSettings() + accountSettings()
}

class Found(val section: SettingSection, val entry: Entry)

/**
 * The settings with every word of [query] in their name, note, section or place;
 * those with it in their name come first.
 */
fun findSettings(
    query: String,
    sections: List<SettingSection> = allSettings,
): List<Found> {
    val wanted = query.lowercase().split(' ').filter { it.isNotBlank() }
    if (wanted.isEmpty()) return emptyList()
    val found =
        sections.flatMap { section ->
            section.entries.map { Found(section, it) }.filter { found ->
                val text = "${found.entry.title} ${found.entry.words} ${section.name} ${section.place.title}"
                wanted.all { text.lowercase().contains(it) }
            }
        }
    return found.sortedBy { match -> if (wanted.all { match.entry.title.lowercase().contains(it) }) 0 else 1 }
}
