package dev.nocturne.player

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Which parts an artist's page has, and how many albums sit side by side. */
data class ArtistLayout(
    val albums: Boolean = true,
    val songs: Boolean = true,
    val perRow: Int = 3,
) {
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
        )
    }

    fun save(layout: ArtistLayout) {
        preferences.edit()
            .putBoolean(ALBUMS, layout.albums)
            .putBoolean(SONGS, layout.songs)
            .putInt(PER_ROW, layout.perRow)
            .apply()
    }

    private companion object {
        const val ALBUMS = "artist_show_albums"
        const val SONGS = "artist_show_songs"
        const val PER_ROW = "artist_albums_per_row"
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
        SettingSwitch("Albums", layout.albums) { save(layout.copy(albums = it)) }
        SettingSwitch("All songs", layout.songs) { save(layout.copy(songs = it)) }
        SectionTitle("Albums in a row")
        PageChoices(RowSizes, layout.perRow, { "$it" }) { save(layout.copy(perRow = it)) }
    }
}
