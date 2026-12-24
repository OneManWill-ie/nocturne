package dev.nocturne.playback.lastfm

import android.content.Context
import java.io.File

/** The Last.fm account as saved, shared by the settings page and the player. */
data class LastFmAccount(
    val apiKey: String = "",
    val secret: String = "",
    /** A token waiting for the user's approval. */
    val token: String? = null,
    val sessionKey: String? = null,
    val user: String? = null,
    val enabled: Boolean = true,
    /** Say what is playing as it starts, besides scrobbling it. */
    val nowPlaying: Boolean = true,
    val formats: TagFormats = TagFormats(),
    val firstArtistOnly: Boolean = true,
) {
    val api: ApiAccount get() = ApiAccount(apiKey, secret)
    val isConnected: Boolean get() = sessionKey != null
}

class LastFmStore(context: Context) {
    private val preferences = context.getSharedPreferences("lastfm", Context.MODE_PRIVATE)
    val queue = ScrobbleQueue(File(context.filesDir, "scrobbles"))

    fun load(): LastFmAccount =
        LastFmAccount(
            apiKey = preferences.getString(KEY, null).orEmpty(),
            secret = preferences.getString(SECRET, null).orEmpty(),
            token = preferences.getString(TOKEN, null),
            sessionKey = preferences.getString(SESSION, null),
            user = preferences.getString(USER, null),
            enabled = preferences.getBoolean(ENABLED, true),
            nowPlaying = preferences.getBoolean(NOW_PLAYING, true),
            formats = loadFormats(),
            firstArtistOnly = preferences.getBoolean(FIRST_ARTIST, true),
        )

    fun save(account: LastFmAccount) {
        preferences.edit()
            .putString(KEY, account.apiKey)
            .putString(SECRET, account.secret)
            .putString(TOKEN, account.token)
            .putString(SESSION, account.sessionKey)
            .putString(USER, account.user)
            .putBoolean(ENABLED, account.enabled)
            .putBoolean(NOW_PLAYING, account.nowPlaying)
            .putBoolean(FIRST_ARTIST, account.firstArtistOnly)
            .putString(ARTIST_FORMAT, account.formats.artist)
            .putString(ALBUM_ARTIST_FORMAT, account.formats.albumArtist)
            .putString(ALBUM_FORMAT, account.formats.album)
            .putString(TITLE_FORMAT, account.formats.title)
            .putString(MBID_FORMAT, account.formats.mbid)
            .putString(SKIP_FORMAT, account.formats.skip)
            .apply()
    }

    private fun loadFormats(): TagFormats {
        val usual = TagFormats()

        fun saved(
            key: String,
            otherwise: String,
        ) = preferences.getString(key, null) ?: otherwise
        return TagFormats(
            artist = saved(ARTIST_FORMAT, chosenBefore(OLD_ARTIST) ?: usual.artist),
            albumArtist = saved(ALBUM_ARTIST_FORMAT, usual.albumArtist),
            album = saved(ALBUM_FORMAT, chosenBefore(OLD_ALBUM) ?: usual.album),
            title = saved(TITLE_FORMAT, chosenBefore(OLD_TITLE) ?: usual.title),
            mbid = saved(MBID_FORMAT, usual.mbid),
            skip = saved(SKIP_FORMAT, usual.skip),
        )
    }

    /** The tag picked from the list that version 0.1 offered, written as a format. */
    private fun chosenBefore(key: String): String? =
        when (preferences.getString(key, null)) {
            "Title" -> "%title%"
            "Artist" -> "%artist%"
            "AlbumArtist" -> "%albumartist%"
            "Album" -> "%album%"
            "none" -> ""
            else -> null
        }

    private companion object {
        const val KEY = "api_key"
        const val SECRET = "secret"
        const val TOKEN = "token"
        const val SESSION = "session_key"
        const val USER = "user"
        const val ENABLED = "enabled"
        const val NOW_PLAYING = "now_playing"
        const val FIRST_ARTIST = "first_artist"
        const val ARTIST_FORMAT = "format_artist"
        const val ALBUM_ARTIST_FORMAT = "format_album_artist"
        const val ALBUM_FORMAT = "format_album"
        const val TITLE_FORMAT = "format_title"
        const val MBID_FORMAT = "format_mbid"
        const val SKIP_FORMAT = "format_skip"
        const val OLD_ARTIST = "tag_artist"
        const val OLD_TITLE = "tag_title"
        const val OLD_ALBUM = "tag_album"
    }
}
