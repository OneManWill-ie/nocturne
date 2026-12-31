package dev.nocturne.player.settings.places

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.tags.FolderArt
import dev.nocturne.player.DetailKind
import dev.nocturne.player.art.PageColours
import dev.nocturne.player.art.forgetCovers
import dev.nocturne.player.settings.AccentSwatches
import dev.nocturne.player.settings.Entry
import dev.nocturne.player.settings.Field
import dev.nocturne.player.settings.Place
import dev.nocturne.player.settings.SettingSection
import dev.nocturne.player.settings.SettingSlider
import dev.nocturne.player.settings.Stores
import dev.nocturne.player.settings.choose
import dev.nocturne.player.settings.current
import dev.nocturne.player.settings.link
import dev.nocturne.player.settings.pick
import dev.nocturne.player.settings.preference
import dev.nocturne.player.settings.switch
import dev.nocturne.player.settings.whole
import dev.nocturne.player.ui.FullRate
import dev.nocturne.player.ui.menu.MenuLook
import dev.nocturne.player.ui.menu.MenuShape
import kotlin.math.roundToInt

internal fun lookSettings(): List<SettingSection> = listOf(colours(), coverArt(), menus(), screen())

private val look = Stores.appearance

private fun colours() =
    SettingSection(
        Place.Look,
        "Colours",
        listOf(
            Entry("Accent colour", "color theme") { name -> AccentSwatches(name) },
            look.switch("Match the playing song's cover", Field({ it.fromCover }) { s, v -> s.copy(fromCover = v) }),
            look.pick(
                "Background",
                Field({ it.black }) { s, v -> s.copy(black = v) },
                listOf(false to "Dark", true to "Black (AMOLED)"),
            ),
            look.choose(
                "Artist and album pages take colour from",
                Field({ it.pageColours }) { s, v -> s.copy(pageColours = v) },
                PageColours.entries.map { it to it.label },
            ),
        ),
    )

private fun coverArt() =
    SettingSection(
        Place.Look,
        "Cover art",
        listOf(
            look.switch(
                "Use the folder's picture when a song has none",
                Field({ it.folderArt }) { s, v ->
                    FolderArt.enabled = v
                    forgetCovers()
                    s.copy(folderArt = v)
                },
                "Files named cover, folder, front or AlbumArt. Android 11 and later needs All files access.",
            ),
            Entry("Cover behind every screen", "background blur wallpaper black") { name -> CoverSlider(name) },
        ),
    )

private fun menus() =
    SettingSection(
        Place.Look,
        "Menus",
        listOf(
            look.choose(
                "Menu look",
                Field({ it.menuLook }) { s, v -> s.copy(menuLook = v) },
                MenuLook.entries.map { it to it.label },
                MenuLook::detail,
            ),
            look.choose(
                "Menu button layout",
                Field({ it.menuShape }) { s, v -> s.copy(menuShape = v) },
                MenuShape.entries.map { it to it.label },
                MenuShape::detail,
            ),
            look.switch("Words under the buttons", Field({ it.menuWords }) { s, v -> s.copy(menuWords = v) }),
        ),
    )

private fun screen() =
    SettingSection(
        Place.Look,
        "Screen and home screen",
        listOf(
            preference(FullRate.KEY, usual = true).switch(
                "Full refresh rate for moving lyrics and song changes",
                whole(),
                "Some phones slow the screen down when it isn't being touched, which makes these look less smooth.",
            ),
            link("Widgets", DetailKind.Widgets, "How the home-screen cover widget looks"),
        ),
    )

@Composable
private fun CoverSlider(name: String) {
    val appearance = look.current()
    val context = LocalContext.current.applicationContext
    val percent = (appearance.cover * PERCENT).roundToInt()
    val shown = if (percent == 0) "Off" else "$percent%"
    Column {
        SettingSlider(
            "$name: $shown",
            appearance.cover,
            0f..MOST_COVER,
            note = "For pure black, choose Black and turn this off.",
        ) {
            // Whole steps of five, so Off is easy to find.
            look.save(context, appearance.copy(cover = (it * STEPS).roundToInt() / STEPS))
        }
    }
}

private const val PERCENT = 100
private const val MOST_COVER = 0.7f
private const val STEPS = 20f
