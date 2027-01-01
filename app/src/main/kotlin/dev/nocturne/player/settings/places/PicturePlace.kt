package dev.nocturne.player.settings.places

import android.os.Build
import dev.nocturne.library.online.MORE_LOGOS
import dev.nocturne.player.DetailKind
import dev.nocturne.player.logos.LogoBacking
import dev.nocturne.player.logos.LogoChoices
import dev.nocturne.player.pictures.PictureShelf
import dev.nocturne.player.settings.AllFilesRow
import dev.nocturne.player.settings.Entry
import dev.nocturne.player.settings.Field
import dev.nocturne.player.settings.Place
import dev.nocturne.player.settings.SearchSites
import dev.nocturne.player.settings.SettingSection
import dev.nocturne.player.settings.Stores
import dev.nocturne.player.settings.WriteAccess
import dev.nocturne.player.settings.choose
import dev.nocturne.player.settings.current
import dev.nocturne.player.settings.link
import dev.nocturne.player.settings.switch

internal fun pictureSettings(): List<SettingSection> =
    listOf(
        logos(),
        severalLogos(),
        icons(),
        pictureSaving(),
        online(),
        searching(),
        bands(),
    )

private val logo = Stores.logos
private val picture = Stores.pictures

private fun named(choices: LogoChoices): Boolean = choices.show

private fun several(choices: LogoChoices): Boolean = choices.show && choices.several

private fun logos() =
    SettingSection(
        Place.Pictures,
        "Band logos",
        listOf(
            // From Android 11, pictures among the music are kept from an app without this.
            Entry("Let Nocturne see picture files", "all files access permission", { onNewAndroid }) {
                AllFilesRow("Not allowed, so Android hides picture files from Nocturne. Tap to allow it")
            },
            logo.switch(
                "Show logos in place of artists' names",
                Field({ it.show }) { s, v -> s.copy(show = v) },
                "On an artist's page and in their hold menu. Put logo.png or clearlogo.png in the artist's " +
                    "folder, or hold the artist and choose a logo.",
            ),
            logo.switch(
                "Logos in the lists of artists",
                Field({ it.inList }) { s, v -> s.copy(inList = v) },
                "A logo stands in for the name, and for the cover picture unless they have an icon.",
                only = ::named,
            ),
            logo.choose(
                "Behind the logo",
                Field({ it.backing }) { s, v -> s.copy(backing = v) },
                LogoBacking.entries.map { it to it.label },
                LogoBacking::detail,
                only = ::named,
            ),
            logo.switch(
                "Move narrow logos up beside the back arrow",
                Field({ it.raise }) { s, v -> s.copy(raise = v) },
                "On an artist's page, for a logo that wouldn't run into the arrow there.",
                only = ::named,
            ),
            logo.switch(
                "Draw black logos and icons in white",
                Field({ it.lighten }) { s, v -> s.copy(lighten = v) },
            ),
        ),
    )

private fun severalLogos() =
    SettingSection(
        Place.Pictures,
        "Several logos",
        listOf(
            logo.switch(
                "More than one logo for a band",
                Field({ it.several }) { s, v -> s.copy(several = v) },
                "Choosing adds another. Step through them with Next logo, under the three dots.",
                only = ::named,
            ),
            logo.text(
                "File names for extra logos",
                Field({ it.more }) { s, v -> s.copy(more = v) },
                "{n} counts from 2: $MORE_LOGOS finds logo2.png, logo3.png beside logo.png.",
                only = ::several,
            ),
            logo.switch(
                "Swipe between logos",
                Field({ it.swipe }) { s, v -> s.copy(swipe = v) },
                "Swipe the logo left or right on an artist's page. The one left showing stays.",
                only = ::several,
            ),
            logo.switch(
                "A different logo each time",
                Field({ it.random }) { s, v -> s.copy(random = v) },
                "Another one is picked each time you leave the artist's page.",
                only = ::several,
            ),
        ),
    )

private fun icons() =
    SettingSection(
        Place.Pictures,
        "Icons",
        listOf(
            picture.switch(
                "Use an artist's icon at the top of their page",
                Field({ it.onArtistPage }) { s, v -> s.copy(onArtistPage = v) },
                "Hold an artist or playlist to choose an icon.",
            ),
            picture.switch(
                "No grey behind see-through icons",
                Field({ it.clearIcons }) { s, v ->
                    PictureShelf.changed()
                    s.copy(clearIcons = v)
                },
                "They are sized by what is drawn, so a round one matches the round covers.",
            ),
        ),
    )

private fun pictureSaving() =
    SettingSection(
        Place.Pictures,
        "Saving pictures",
        listOf(
            picture.switch(
                "Save artists' pictures in their folders",
                Field({ it.artistsBeside }) { s, v -> s.copy(artistsBeside = v) },
                "As icon.png or logo.png, so they travel with a sync. Off, only Nocturne has them.",
            ),
            picture.switch(
                "Save playlists' pictures beside them",
                Field({ it.playlistsBeside }) { s, v -> s.copy(playlistsBeside = v) },
                "Named as the playlist file is. Off, only Nocturne has them.",
            ),
            picture.switch(
                "Ask before replacing a picture file",
                Field({ it.askToReplace }) { s, v -> s.copy(askToReplace = v) },
                "Off, the file is left alone and the new picture is kept in Nocturne.",
            ),
        ),
    )

private fun online() =
    SettingSection(
        Place.Pictures,
        "Fetching logos",
        listOf(
            logo.switch(
                "Fetch missing logos",
                Field({ it.fetch }) { s, v -> s.copy(fetch = v) },
                "Sends an artist's name and an album of theirs to musicbrainz.org to tell which band it is, " +
                    "then asks fanart.tv (with your key), Wikimedia and TheAudioDB (with your key).",
                only = ::named,
            ),
            logo.switch(
                "Save fetched logos into the music folder",
                Field({ it.save }) { s, v -> s.copy(save = v) },
                "In the artist's folder, or in _logos when they have none.",
                only = { it.show && it.fetch },
            ),
            Entry(
                "Allow saving fetched logos",
                "write files permission",
                shown = { logo.current().let { it.show && it.fetch && it.save } },
            ) {
                WriteAccess()
            },
        ),
    )

private fun searching() =
    SettingSection(
        Place.Pictures,
        "Finding pictures online",
        listOf(
            Entry("Picture search sites and keys", "fanart.tv TheAudioDB Wikimedia api key find online") {
                SearchSites()
            },
            picture.text(
                "Search the web with",
                Field({ it.searchAddress }) { s, v -> s.copy(searchAddress = v) },
                "An https address with {q} where the search words go. Leave it empty to use Google Images.",
            ),
        ),
    )

private fun bands() =
    SettingSection(
        Place.Pictures,
        "Band info",
        listOf(link("Band members", DetailKind.BandMembers, "Who is in a group, from BANDMEMBERS tags")),
    )

private val onNewAndroid = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
