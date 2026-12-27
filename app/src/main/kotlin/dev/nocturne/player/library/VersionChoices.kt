@file:Suppress("MatchingDeclarationName") // how album versions are grouped, as chosen

package dev.nocturne.player.library

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.browse.ORIGINAL_VERSION
import dev.nocturne.library.browse.VersionGrouping
import dev.nocturne.library.browse.VersionRules

/** The settings for album versions; what a pattern or a bracket matches is in the library's rules. */
data class VersionSettings(
    val onArtistPages: Boolean = false,
    val inAlbumsTab: Boolean = false,
    val hideSongs: Boolean = true,
    val brackets: String = VersionRules().brackets,
    val byPattern: Boolean = false,
    val pattern: String = USUAL_PATTERN,
    /** In order of preference, [ORIGINAL_VERSION] always among them. */
    val words: List<String> = VersionRules().words,
) {
    val isOn: Boolean get() = onArtistPages || inAlbumsTab

    /** Null while versions aren't grouped anywhere. */
    fun grouping(): VersionGrouping? {
        val rules = VersionRules(brackets, pattern.takeIf { byPattern }, words)
        return VersionGrouping(rules, onArtistPages, inAlbumsTab, hideSongs).takeIf { isOn }
    }

    /** With [word] added last, unless it is blank or there already. */
    fun adding(word: String): VersionSettings {
        val fresh = word.trim().replace('\n', ' ')
        val known = words.any { it.equals(fresh, ignoreCase = true) }
        return if (fresh.isEmpty() || known) this else copy(words = words + fresh)
    }

    fun removing(word: String): VersionSettings = if (word == ORIGINAL_VERSION) this else copy(words = words - word)

    companion object {
        const val USUAL_PATTERN = "\\((.*?)\\)"
    }
}

object AlbumVersions {
    var settings by mutableStateOf(VersionSettings())
        private set

    fun load(context: Context) {
        val kept = preferences(context)
        val usual = VersionSettings()
        val words = kept.getString(WORDS, null)?.split('\n')?.filter { it.isNotBlank() }
        settings =
            VersionSettings(
                onArtistPages = kept.getBoolean(ARTISTS, usual.onArtistPages),
                inAlbumsTab = kept.getBoolean(ALBUMS, usual.inAlbumsTab),
                hideSongs = kept.getBoolean(HIDE_SONGS, usual.hideSongs),
                brackets = kept.getString(BRACKETS, null) ?: usual.brackets,
                byPattern = kept.getBoolean(BY_PATTERN, usual.byPattern),
                pattern = kept.getString(PATTERN, null) ?: usual.pattern,
                words = words?.let(::withOriginal) ?: usual.words,
            )
    }

    fun set(
        context: Context,
        next: VersionSettings,
    ) {
        preferences(context).edit()
            .putBoolean(ARTISTS, next.onArtistPages)
            .putBoolean(ALBUMS, next.inAlbumsTab)
            .putBoolean(HIDE_SONGS, next.hideSongs)
            .putString(BRACKETS, next.brackets)
            .putBoolean(BY_PATTERN, next.byPattern)
            .putString(PATTERN, next.pattern)
            .putString(WORDS, next.words.joinToString("\n"))
            .apply()
        settings = next
    }

    private fun withOriginal(words: List<String>): List<String> {
        val missing = ORIGINAL_VERSION !in words
        return if (missing) listOf(ORIGINAL_VERSION) + words else words
    }

    private fun preferences(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    private const val ARTISTS = "versions_artists"
    private const val ALBUMS = "versions_albums"
    private const val HIDE_SONGS = "versions_hide_songs"
    private const val BRACKETS = "versions_brackets"
    private const val BY_PATTERN = "versions_by_pattern"
    private const val PATTERN = "versions_pattern"
    private const val WORDS = "versions_words"
}
