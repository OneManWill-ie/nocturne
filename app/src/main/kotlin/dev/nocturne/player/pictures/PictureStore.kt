package dev.nocturne.player.pictures

import android.content.Context
import android.content.SharedPreferences

/** Where chosen pictures are saved, and how they are used. */
data class PictureChoices(
    /** As icon.png or logo.png in the artist's folder, so a sync carries it; else inside the app. */
    val artistsBeside: Boolean = true,
    /** Beside the playlist file, named as it is; else inside the app. */
    val playlistsBeside: Boolean = true,
    /** Ask before writing over a picture file; off, the new one is kept in the app instead. */
    val askToReplace: Boolean = true,
    /** The artist's icon as the picture at the top of their page. */
    val onArtistPage: Boolean = false,
    /** The page Search the web opens, {q} standing for what is looked for. */
    val searchAddress: String = WEB_SEARCH,
    /** Nothing behind a see-through icon, which is then sized by what is drawn in it. */
    val clearIcons: Boolean = false,
)

class PictureStore(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("pictures", Context.MODE_PRIVATE))

    fun load(): PictureChoices {
        val usual = PictureChoices()
        return PictureChoices(
            artistsBeside = preferences.getBoolean(ARTISTS, usual.artistsBeside),
            playlistsBeside = preferences.getBoolean(PLAYLISTS, usual.playlistsBeside),
            askToReplace = preferences.getBoolean(ASK, usual.askToReplace),
            onArtistPage = preferences.getBoolean(ON_PAGE, usual.onArtistPage),
            searchAddress = preferences.getString(SEARCH, null) ?: usual.searchAddress,
            clearIcons = preferences.getBoolean(CLEAR, usual.clearIcons),
        )
    }

    fun save(choices: PictureChoices) {
        preferences.edit()
            .putBoolean(ARTISTS, choices.artistsBeside)
            .putBoolean(PLAYLISTS, choices.playlistsBeside)
            .putBoolean(ASK, choices.askToReplace)
            .putBoolean(ON_PAGE, choices.onArtistPage)
            .putString(SEARCH, choices.searchAddress)
            .putBoolean(CLEAR, choices.clearIcons)
            .apply()
    }

    private companion object {
        const val ARTISTS = "artists_beside"
        const val PLAYLISTS = "playlists_beside"
        const val ASK = "ask_to_replace"
        const val ON_PAGE = "icon_on_artist_page"
        const val SEARCH = "web_search"
        const val CLEAR = "clear_icons"
    }
}
