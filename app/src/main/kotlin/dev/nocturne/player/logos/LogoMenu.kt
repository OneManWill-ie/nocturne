package dev.nocturne.player.logos

import android.app.Activity
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import dev.nocturne.player.ui.Glyphs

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

/**
 * The three dots on an artist's page, there while they have logos to step through
 * or a members list to choose what is in.
 */
@Composable
fun LogoMenu(
    artist: TrackGroup,
    musicRoot: String,
    menus: Menus,
    memberList: Boolean = false,
) {
    val logos = hasMoreLogos(artist, musicRoot)
    if (!logos && !memberList) return
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    // Boxed, or the menu hangs off the whole row and opens at its far end.
    Box {
        val says = if (logos) "Logo choices" else "Member list choices"
        IconButton(onClick = { open = true }) { Icon(Glyphs.More, contentDescription = says) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (logos) {
                DropdownMenuItem(
                    text = { Text("Next logo") },
                    onClick = {
                        open = false
                        LogoSet.next(context, artist.name, artist.tracks.map { it.path }, musicRoot)
                    },
                )
                DropdownMenuItem(
                    text = { Text("All logos") },
                    onClick = {
                        open = false
                        menus.picture = artistRequest(artist, PictureKind.Logo)
                    },
                )
            }
            if (memberList) MemberChoices()
        }
    }
}

/** Which members the list under the logo holds; the menu stays up while they're ticked. */
@Composable
private fun MemberChoices() {
    val context = LocalContext.current
    val settings = BandChoices.settings
    DropdownMenuItem(
        text = { Text("Show current members") },
        leadingIcon = { Checkbox(settings.current, onCheckedChange = null) },
        onClick = { BandChoices.set(context, settings.copy(current = !settings.current)) },
    )
    DropdownMenuItem(
        text = { Text("Show former members") },
        leadingIcon = { Checkbox(settings.former, onCheckedChange = null) },
        onClick = { BandChoices.set(context, settings.copy(former = !settings.former)) },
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
