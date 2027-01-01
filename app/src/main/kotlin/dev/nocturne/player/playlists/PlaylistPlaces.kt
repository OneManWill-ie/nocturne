package dev.nocturne.player.playlists

import android.content.Context
import dev.nocturne.library.playlist.PlaylistSources
import java.nio.file.Paths

/** The folders chosen for playlists, and the playlist files the last look saw. */
class PlaylistPlaces(context: Context) {
    private val kept = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private val seen = context.getSharedPreferences("playlist_files", Context.MODE_PRIVATE)

    /** Where new playlists go; null to save them where the others are. */
    var saveIn: String?
        get() = kept.getString(SAVE_KEY, null)
        set(value) = kept.edit().putString(SAVE_KEY, value).apply()

    /** The only folders read for playlists; none means anywhere in the music folder. */
    var readOnly: Set<String>
        get() = kept.getStringSet(READ_KEY, null).orEmpty().toSet()
        set(value) = kept.edit().putStringSet(READ_KEY, value).apply()

    fun remember(files: List<String>) = seen.edit().putStringSet(FILES_KEY, files.toSet()).apply()

    fun sources(): PlaylistSources =
        PlaylistSources(
            only = readOnly.map { Paths.get(it) },
            known = seen.getStringSet(FILES_KEY, null).orEmpty().map { Paths.get(it) },
            // A playlist just saved has to show, wherever it was put.
            also = listOfNotNull(saveIn?.let { Paths.get(it) }),
        )

    companion object {
        const val SAVE_KEY = "playlist_save_folder"
        const val READ_KEY = "playlist_read_folders"
        private const val FILES_KEY = "seen"
    }
}
