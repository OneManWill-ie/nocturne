package dev.nocturne.player.car

import android.content.Context
import android.os.Environment
import android.os.SystemClock
import dev.nocturne.library.browse.ArtistSeparators
import dev.nocturne.library.browse.buildCatalog
import dev.nocturne.library.browse.markFavorites
import dev.nocturne.library.browse.withSplitArtists
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.playlist.loadPlaylists
import dev.nocturne.playback.car.CarEntry
import dev.nocturne.playback.car.CarLibraries
import dev.nocturne.playback.car.CarLibrary
import dev.nocturne.playback.car.CarQueue
import dev.nocturne.playback.history.PlayHistoryStore
import dev.nocturne.player.files.LibraryKeeper
import dev.nocturne.player.library.PlayHistory
import dev.nocturne.player.library.SortChoices
import dev.nocturne.player.library.TabChoices
import dev.nocturne.player.library.withPlays
import dev.nocturne.player.playlists.FAVORITES_KEY
import dev.nocturne.player.playlists.PlaylistPlaces
import dev.nocturne.player.ui.AppearanceStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** The library for a car, read as the phone's screens would show it. */
class AppCarLibrary(private val context: Context) : CarLibrary {
    private val reading = Mutex()
    private var tree: CarTree? = null
    private var readAt = 0L

    override suspend fun children(parentId: String): List<CarEntry> {
        val found = tree().children(parentId)
        if (found.isNotEmpty() || parentId != CarLibraries.ROOT) return found
        return listOf(CarEntry("empty", "Open Nocturne on your phone to scan your music"))
    }

    override suspend fun queue(id: String): CarQueue? = tree().queue(id)

    override suspend fun search(query: String): List<CarEntry> = tree().search(query)

    override suspend fun spoken(query: String): CarQueue? = tree().spoken(query)

    /** Kept a little while: a car asks for one screen after another. */
    private suspend fun tree(): CarTree =
        reading.withLock {
            val now = SystemClock.elapsedRealtime()
            tree?.takeIf { now - readAt < KEPT_MS }
                ?: withContext(Dispatchers.IO) { read() }.also {
                    tree = it
                    readAt = now
                }
        }

    private suspend fun read(): CarTree {
        val preferences = context.getSharedPreferences("library", Context.MODE_PRIVATE)
        val dao = LibraryDatabase.getInstance(context).dao()
        val tracks = withSplitArtists(dao.allByTitle(), ArtistSeparators(context).load())
        val root =
            preferences.getString(LibraryKeeper.FOLDER_KEY, null)
                ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC).path
        val places = PlaylistPlaces(context).sources()
        val playlists = runCatching { loadPlaylists(File(root).toPath(), tracks, places) }.getOrDefault(emptyList())
        val favorites = preferences.getString(FAVORITES_KEY, null)
        val listed = playlists.firstOrNull { it.key == favorites }?.tracks
        val marked = if (favorites == null) tracks else markFavorites(tracks, listed.orEmpty())
        val catalog = buildCatalog(marked, root, listed.takeIf { favorites != null })
        val plays = LibraryDatabase.getInstance(context).plays().observeAll().first()
        val history = PlayHistory(plays, PlayHistoryStore(context).load())
        val stars = AppearanceStore(context).load().stars
        val shownSmart = catalog.smart.filter { stars || !it.key.startsWith("rated:") }
        val sorts = SortChoices(preferences)
        return CarTree(
            catalog.copy(smart = shownSmart).withPlays(history),
            playlists,
            TabChoices(preferences).shown,
            sorts::of,
        )
    }

    private companion object {
        const val KEPT_MS = 15_000L
    }
}
