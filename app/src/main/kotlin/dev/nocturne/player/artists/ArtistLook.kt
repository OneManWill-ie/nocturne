package dev.nocturne.player.artists

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.player.library.Menus
import dev.nocturne.player.logos.Logo
import dev.nocturne.player.logos.LogoBacking
import dev.nocturne.player.logos.LogoLook
import dev.nocturne.player.logos.LogoStore
import dev.nocturne.player.logos.colourFrom
import dev.nocturne.player.logos.logoHeight
import dev.nocturne.player.logos.lookForLogo
import dev.nocturne.player.settings.PageChoices
import dev.nocturne.player.ui.isWide

/** The logo background the user chose for one artist, over the one in settings. */
object ArtistBackings {
    /** Goes up with each change, so what is on screen reads again. */
    var version by mutableIntStateOf(0)
        private set

    fun get(
        context: Context,
        artist: String,
    ): LogoBacking? {
        val kept = preferences(context).getString(artist, null)
        return LogoBacking.entries.firstOrNull { it.name == kept }
    }

    fun set(
        context: Context,
        artist: String,
        backing: LogoBacking?,
    ) {
        val edit = preferences(context).edit()
        if (backing == null) edit.remove(artist) else edit.putString(artist, backing.name)
        edit.apply()
        version++
    }

    /** What goes behind this artist's logo: their own choice, else the usual one. */
    fun inUse(
        context: Context,
        artist: String,
    ): LogoBacking = get(context, artist) ?: LogoStore(context).load().backing

    private fun preferences(context: Context) = context.getSharedPreferences("artist_backings", Context.MODE_PRIVATE)
}

/** How an artist's page is dressed: the search for their logo, what goes behind it and the page's colour. */
class ArtistLook(
    val logo: LogoLook,
    val backing: LogoBacking,
    val colour: Color?,
    /** The colour the user picked for the page, which no logo changes. */
    val chosen: Color?,
    val picture: Boolean,
    /** As tall as the logo, or the name, gets without a cover, in dp. */
    val tall: Float,
)

/** How one artist's page looks. Only without a cover behind the name does the logo give it its colour. */
@Composable
fun rememberArtistLook(
    artist: TrackGroup,
    musicRoot: String,
    layout: ArtistLayout,
): ArtistLook {
    val context = LocalContext.current
    val chosen = remember(artist.name, ArtistColours.version) { ArtistColours.get(context, artist.name) }
    val backing = remember(artist.name, ArtistBackings.version) { ArtistBackings.inUse(context, artist.name) }
    val logo = lookForLogo(artist, musicRoot)
    val picture = layout.pictureShown(hasLogo = logo.logo != null || logo.coming)
    val ink = logo.logo?.ink?.takeIf { !picture && backing == LogoBacking.Tinted }
    val colour = chosen ?: ink?.let(::colourFrom)?.let(::Color)
    return ArtistLook(logo, backing, colour, chosen, picture, logoTall(layout.logoSize, logo.logo))
}

@Composable
internal fun logoTall(
    size: LogoSize,
    logo: Logo?,
): Float {
    val wide = isWide()
    val usual = if (wide) LogoSize.Normal.onItsSide else LogoSize.Normal.upright
    if (logo == null) return usual
    val width = LocalConfiguration.current.screenWidthDp.toFloat()
    return logoHeight(width, usual, if (wide) size.onItsSide else size.upright, logo.aspect)
}

/** Asks what should go behind one artist's logo, while a menu wants to know. */
@Composable
fun ArtistBackingPicker(menus: Menus) {
    val artist = menus.backingFor ?: return
    val context = LocalContext.current
    val current = remember(artist) { ArtistBackings.get(context, artist) }
    val usual = remember(context) { LogoStore(context).load().backing }
    AlertDialog(
        onDismissRequest = { menus.backingFor = null },
        title = { Text("Behind the logo of $artist") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PageChoices(
                    options = listOf(null) + LogoBacking.entries,
                    selected = current,
                    label = { it?.label ?: "As in settings" },
                    detail = { if (it == null) usual.label else null },
                ) {
                    ArtistBackings.set(context, artist, it)
                    menus.backingFor = null
                }
            }
        },
        confirmButton = { TextButton(onClick = { menus.backingFor = null }) { Text("Cancel") } },
    )
}
