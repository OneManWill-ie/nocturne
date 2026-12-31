package dev.nocturne.player.settings.places

import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.browse.NameOrder
import dev.nocturne.player.DetailKind
import dev.nocturne.player.artists.ArtistLayout
import dev.nocturne.player.artists.LogoSize
import dev.nocturne.player.library.AlbumArtistLine
import dev.nocturne.player.library.BrowseFolders
import dev.nocturne.player.library.DiscTitles
import dev.nocturne.player.library.SearchFilters
import dev.nocturne.player.library.SortWords
import dev.nocturne.player.settings.Entry
import dev.nocturne.player.settings.Field
import dev.nocturne.player.settings.LocalSettingsHost
import dev.nocturne.player.settings.Place
import dev.nocturne.player.settings.SettingSection
import dev.nocturne.player.settings.SettingSwitch
import dev.nocturne.player.settings.Stores
import dev.nocturne.player.settings.link
import dev.nocturne.player.settings.live
import dev.nocturne.player.settings.pick
import dev.nocturne.player.settings.switch

internal fun listSettings(): List<SettingSection> = listOf(tabsAndSorting(), artistPage(), albumPage())

/** Whether an artist's page has a cover at the top, as one choice of three. */
enum class CoverAtTop(val label: String) {
    Never("Never"),
    NoLogo("No logo"),
    Always("Always"),
    ;

    fun applied(to: ArtistLayout): ArtistLayout = to.copy(picture = this != Never, onlyWithoutLogo = this == NoLogo)

    companion object {
        fun of(layout: ArtistLayout): CoverAtTop =
            when {
                !layout.picture -> Never
                layout.onlyWithoutLogo -> NoLogo
                else -> Always
            }
    }
}

private fun tabsAndSorting() =
    SettingSection(
        Place.Lists,
        "Library",
        listOf(link("Library tabs", DetailKind.Tabs, "Which show, and in what order")) +
            NameOrder.words.map(::ignoredWord) +
            listOf(
                live("Open folders one level at a time", { BrowseFolders.levels }, BrowseFolders::set),
                live(
                    "Keep search's switched-off kinds for next time",
                    { SearchFilters.remembered },
                    SearchFilters::set,
                ),
            ),
    )

private fun ignoredWord(word: String) =
    Entry("Ignore \"$word\" when sorting by name", "alphabetical order article") { name ->
        val context = LocalContext.current.applicationContext
        val host = LocalSettingsHost.current
        SettingSwitch(name, word in SortWords.ignored) {
            SortWords.set(context, word, it)
            // The playlists are listed in the order they were read in.
            host.actions.playlists.reload()
        }
    }

private val page = Stores.artistPage

private fun artistPage() =
    SettingSection(
        Place.Lists,
        "Artist page",
        listOf(
            page.pick(
                "Cover picture at the top",
                Field(CoverAtTop::of) { layout, choice -> choice.applied(layout) },
                CoverAtTop.entries.map { it to it.label },
            ),
            // Only a logo with no cover behind it has the room to be sized.
            page.pick(
                "Logo size",
                Field({ it.logoSize }) { s, v -> s.copy(logoSize = v) },
                LogoSize.entries.map { it to it.name },
                only = { !it.pictureShown(hasLogo = true) },
            ),
            page.switch("Albums", Field({ it.albums }) { s, v -> s.copy(albums = v) }),
            page.pick(
                "Albums in a row",
                Field({ it.perRow }) { s, v -> s.copy(perRow = v) },
                ROW_SIZES.map { it to "$it" },
                only = { it.albums },
            ),
            page.switch("All songs", Field({ it.songs }) { s, v -> s.copy(songs = v) }),
        ),
    )

private fun albumPage() =
    SettingSection(
        Place.Lists,
        "Album page",
        listOf(
            live("Head an album's discs with their names, where tagged", { DiscTitles.shown }, DiscTitles::set),
            link("Songs in parts", DetailKind.SongParts, "Group a long song's parts on album pages"),
            live(
                "Don't repeat the album artist under songs on an album page",
                { AlbumArtistLine.hidden },
                AlbumArtistLine::set,
            ),
        ),
    )

@Suppress("MagicNumber") // the choices themselves
private val ROW_SIZES = listOf(2, 3, 4)
