package dev.nocturne.player.artists

import android.content.Context
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.player.settings.PageChoices
import dev.nocturne.player.settings.SettingNote
import dev.nocturne.player.settings.SettingSide
import dev.nocturne.player.settings.SettingSwitch
import dev.nocturne.player.settings.SettingsColumn
import dev.nocturne.player.ui.SectionTitle

/** How tall a logo may be, in dp, on a page with no cover: upright, and on its side. */
@Suppress("MagicNumber") // the sizes themselves
enum class LogoSize(val upright: Float, val onItsSide: Float) {
    Normal(128f, 80f),
    Large(180f, 110f),
    Largest(240f, 140f),
}

/** Which parts an artist's page has, and how many albums sit side by side. */
data class ArtistLayout(
    val albums: Boolean = true,
    val songs: Boolean = true,
    val perRow: Int = 3,
    /** A cover behind the name; without it the logo or name stands alone. */
    val picture: Boolean = true,
    /** Keeps that cover for artists who have no logo to stand there. */
    val onlyWithoutLogo: Boolean = false,
    val logoSize: LogoSize = LogoSize.Normal,
) {
    /** Whether this artist's page has the cover. A logo still being read counts as one. */
    fun pictureShown(hasLogo: Boolean): Boolean = picture && !(onlyWithoutLogo && hasLogo)

    /** With no albums to show, the songs are the page whatever was chosen. */
    fun songsShown(albumCount: Int): Boolean = songs || albumCount == 0
}

class ArtistLayoutStore(context: Context) {
    private val preferences = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    fun load(): ArtistLayout {
        val usual = ArtistLayout()
        return ArtistLayout(
            albums = preferences.getBoolean(ALBUMS, usual.albums),
            songs = preferences.getBoolean(SONGS, usual.songs),
            perRow = preferences.getInt(PER_ROW, usual.perRow),
            picture = preferences.getBoolean(PICTURE, usual.picture),
            onlyWithoutLogo = preferences.getBoolean(WITHOUT_LOGO, usual.onlyWithoutLogo),
            logoSize =
                LogoSize.entries.find { it.name == preferences.getString(LOGO_SIZE, null) } ?: usual.logoSize,
        )
    }

    fun save(layout: ArtistLayout) {
        preferences.edit()
            .putBoolean(ALBUMS, layout.albums)
            .putBoolean(SONGS, layout.songs)
            .putInt(PER_ROW, layout.perRow)
            .putBoolean(PICTURE, layout.picture)
            .putBoolean(WITHOUT_LOGO, layout.onlyWithoutLogo)
            .putString(LOGO_SIZE, layout.logoSize.name)
            .apply()
    }

    private companion object {
        const val ALBUMS = "artist_show_albums"
        const val SONGS = "artist_show_songs"
        const val PER_ROW = "artist_albums_per_row"
        const val PICTURE = "artist_header_picture"
        const val WITHOUT_LOGO = "artist_header_picture_without_logo"
        const val LOGO_SIZE = "artist_logo_size"
    }
}

@Suppress("MagicNumber") // the choices themselves
private val RowSizes = listOf(2, 3, 4)

@Composable
fun ArtistLayoutPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { ArtistLayoutStore(context) }
    var layout by remember { mutableStateOf(store.load()) }
    val save = { next: ArtistLayout ->
        layout = next
        store.save(next)
    }
    SettingsColumn("Artist page", onBack) {
        SettingSwitch("Cover picture at the top", layout.picture) { save(layout.copy(picture = it)) }
        SettingNote(
            "Off, the band's logo, or their name, stands big and centred on its own.",
            Modifier.padding(SettingSide, 0.dp),
        )
        if (layout.picture) {
            SettingSwitch("Only for artists without a logo", layout.onlyWithoutLogo) {
                save(layout.copy(onlyWithoutLogo = it))
            }
        }
        // Only a logo with no cover behind it has the room to be sized.
        if (!layout.pictureShown(hasLogo = true)) {
            SectionTitle("Logo size")
            PageChoices(LogoSize.entries, layout.logoSize, { it.name }) { save(layout.copy(logoSize = it)) }
            SettingNote(
                "Large and Largest grow a squarer logo, stopping short of the back button. " +
                    "Wide ones already fill the width.",
                Modifier.padding(SettingSide, 0.dp),
            )
        }
        SettingSwitch("Albums", layout.albums) { save(layout.copy(albums = it)) }
        SettingSwitch("All songs", layout.songs) { save(layout.copy(songs = it)) }
        SectionTitle("Albums in a row")
        PageChoices(RowSizes, layout.perRow, { "$it" }) { save(layout.copy(perRow = it)) }
    }
}
