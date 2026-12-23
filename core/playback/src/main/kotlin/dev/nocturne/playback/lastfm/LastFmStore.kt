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
    val tags: TagChoice = TagChoice(),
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
            tags = loadTags(),
        )

    fun save(account: LastFmAccount) {
        preferences.edit()
            .putString(KEY, account.apiKey)
            .putString(SECRET, account.secret)
            .putString(TOKEN, account.token)
            .putString(SESSION, account.sessionKey)
            .putString(USER, account.user)
            .putBoolean(ENABLED, account.enabled)
            .putString(ARTIST_TAG, account.tags.artist.name)
            .putString(TITLE_TAG, account.tags.title.name)
            .putString(ALBUM_TAG, account.tags.album?.name ?: NO_TAG)
            .apply()
    }

    private fun loadTags(): TagChoice {
        val usual = TagChoice()
        val album = preferences.getString(ALBUM_TAG, null)
        return TagChoice(
            artist = tag(preferences.getString(ARTIST_TAG, null)) ?: usual.artist,
            title = tag(preferences.getString(TITLE_TAG, null)) ?: usual.title,
            album = if (album == NO_TAG) null else tag(album) ?: usual.album,
        )
    }

    private fun tag(name: String?): SongTag? = SongTag.entries.firstOrNull { it.name == name }

    private companion object {
        const val KEY = "api_key"
        const val SECRET = "secret"
        const val TOKEN = "token"
        const val SESSION = "session_key"
        const val USER = "user"
        const val ENABLED = "enabled"
        const val ARTIST_TAG = "tag_artist"
        const val TITLE_TAG = "tag_title"
        const val ALBUM_TAG = "tag_album"
        const val NO_TAG = "none"
    }
}
