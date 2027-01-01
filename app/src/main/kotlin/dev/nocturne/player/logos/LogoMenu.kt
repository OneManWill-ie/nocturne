package dev.nocturne.player.logos

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.player.library.BandChoices
import dev.nocturne.player.library.Menus
import dev.nocturne.player.pictures.PictureKind
import dev.nocturne.player.pictures.artistRequest
import dev.nocturne.player.settings.Customise
import dev.nocturne.player.settings.Stores
import dev.nocturne.player.settings.current
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.menu.PopItem
import dev.nocturne.player.ui.menu.PopMenu

/** Whether [artist] has a second logo to go to. */
@Composable
fun hasMoreLogos(
    artist: TrackGroup,
    musicRoot: String,
): Boolean {
    val context = LocalContext.current
    return remember(artist.key, LogoShelf.version, musicRoot) {
        val choices = LogoStore(context).load()
        val paths = artist.tracks.map { it.path }
        choices.show && choices.several && LogoSet.all(context, artist.name, paths, musicRoot).size > 1
    }
}

/** What an artist's page has for its menu to offer: a members list, and songs that can be hidden. */
class MenuHolds(val members: Boolean, val songsChoice: Boolean)

/**
 * The three dots on an artist's page: logos to step through, what the page lists,
 * and the way to its other settings.
 */
@Composable
fun LogoMenu(
    artist: TrackGroup,
    musicRoot: String,
    menus: Menus,
    held: MenuHolds,
) {
    val logos = hasMoreLogos(artist, musicRoot)
    val context = LocalContext.current
    val layout = Stores.artistPage.current()
    var open by remember { mutableStateOf(false) }
    // Boxed, or the menu hangs off the whole row and opens at its far end.
    Box {
        IconButton(onClick = { open = true }) { Icon(Glyphs.More, contentDescription = "Artist page choices") }
        val logoItems =
            listOf(
                PopItem("Next logo", Glyphs.Shuffle) {
                    LogoSet.next(context, artist.name, artist.tracks.map { it.path }, musicRoot)
                },
                PopItem("All logos", Glyphs.Picture) { menus.picture = artistRequest(artist, PictureKind.Logo) },
            ).takeIf { logos }.orEmpty()
        // Ticked and unticked with the menu still up, to watch the page change.
        val songs =
            PopItem("Show all songs", ticked = layout.songs, boxed = true) {
                Stores.artistPage.save(context.applicationContext, layout.copy(songs = !layout.songs))
            }
        val listed =
            listOf(songs).takeIf { held.songsChoice }.orEmpty() +
                if (held.members) memberItems(context) else emptyList()
        val cover = artist.tracks.firstOrNull()?.path
        val page = listOf(PopItem("Customise", Glyphs.Settings) { menus.customising = Customise.ArtistPage })
        PopMenu(open, { open = false }, listOf(logoItems, listed, page), cover)
    }
}

/** Which members the list under the logo holds; the menu stays up while they're ticked. */
private fun memberItems(context: Context): List<PopItem> {
    val settings = BandChoices.settings
    return listOf(
        PopItem("Show current members", ticked = settings.current, boxed = true) {
            BandChoices.set(context, settings.copy(current = !settings.current))
        },
        PopItem("Show former members", ticked = settings.former, boxed = true) {
            BandChoices.set(context, settings.copy(former = !settings.former))
        },
    )
}

/**
 * Picks another logo as the artist's page is left, so the next visit opens on it
 * with nothing changing under the eye. Turning the phone isn't leaving.
 */
@Composable
fun ShufflesLogo(
    artist: TrackGroup,
    musicRoot: String,
) {
    val context = LocalContext.current
    DisposableEffect(artist.key) {
        onDispose {
            val turning = (context as? Activity)?.isChangingConfigurations == true
            if (!turning) LogoSet.shuffle(context, artist.name, artist.tracks.map { it.path }, musicRoot)
        }
    }
}
