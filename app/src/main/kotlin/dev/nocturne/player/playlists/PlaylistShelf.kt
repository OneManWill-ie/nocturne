package dev.nocturne.player.playlists

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.online.dropPlaylistPicture
import dev.nocturne.library.online.movePlaylistPicture
import dev.nocturne.library.playlist.M3u
import dev.nocturne.library.playlist.PlaylistChange
import dev.nocturne.library.playlist.PlaylistEdit
import dev.nocturne.library.playlist.PlaylistEditor
import dev.nocturne.library.playlist.PlaylistLine
import dev.nocturne.library.playlist.changed
import dev.nocturne.library.playlist.loadPlaylists
import dev.nocturne.player.files.WriteGate
import dev.nocturne.player.pictures.PictureShelf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Path
import java.nio.file.Paths

/**
 * The playlist files as the screens see them. A change shows at once and is
 * then saved into the file; if it can't be, the file is read again.
 */
class PlaylistShelf(
    private val context: Context,
    private val writeGate: WriteGate,
    val musicRoot: () -> Path,
) {
    /** Null until first read. */
    var playlists by mutableStateOf<List<TrackGroup>?>(null)
        private set

    /** Steps on whenever a screen's own copy of a playlist should be thrown away. */
    var revision by mutableIntStateOf(0)
        private set

    /** The library the playlist lines are matched against. */
    var tracks: List<TrackEntity> = emptyList()

    private val preferences get() = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    // Read on first use: the context isn't ready while this is being built.
    private val chosen by lazy { mutableStateOf(preferences.getString(FAVORITES_KEY, null)) }

    /** The playlist file Favorites shows and changes; null for Nocturne's own list. */
    var favoritesKey: String?
        get() = chosen.value
        set(value) {
            chosen.value = value
            preferences.edit().putString(FAVORITES_KEY, value).apply()
        }

    /** That playlist, once read. */
    val favoritesList: TrackGroup? get() = playlists?.firstOrNull { it.key == favoritesKey }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // One file operation at a time, in the order asked for.
    private val files = Dispatchers.IO.limitedParallelism(1)
    private var unsaved = 0

    fun reload() {
        scope.launch {
            val library = tracks
            val loaded = withContext(files) { loadPlaylists(musicRoot(), library) }
            // A change made meanwhile is newer than what was read.
            if (unsaved == 0) {
                playlists = loaded
                revision++
            }
        }
    }

    /** The library has moved: what was read belongs to the old folder. */
    fun forget() {
        playlists = null
    }

    /** [onSaved] gets what [undo] needs. */
    fun change(
        playlist: TrackGroup,
        change: PlaylistChange,
        onSaved: (PlaylistEdit) -> Unit = {},
    ) {
        allowed {
            // The screen may be a step behind; change what is current.
            val current = playlists?.firstOrNull { it.key == playlist.key } ?: return@allowed
            val expected = current.lines.orEmpty().map { it.path }
            playlists = playlists?.map { if (it.key == current.key) current.changed(change) else it }
            revision++
            save(
                work = { PlaylistEditor.edit(Paths.get(current.key), expected) { it.changed(change) } },
                failed = "Couldn't save the playlist. It may have changed on disk, so it was read again.",
                onSaved = onSaved,
            )
        }
    }

    fun add(
        playlist: TrackGroup,
        added: List<TrackEntity>,
    ) {
        val folder = Paths.get(playlist.key).parent ?: return
        val lines = added.map { PlaylistLine(pathFrom(folder, it, musicRoot()), it) }
        change(playlist, PlaylistChange.Append(lines)) { context.toast("Added ${added.size} to ${playlist.name}") }
    }

    /** A new file beside the other playlists, or in _playlists if there are none. */
    fun create(
        name: String,
        added: List<TrackEntity>,
    ) {
        allowed {
            val folder =
                playlists.orEmpty()
                    .mapNotNull { Paths.get(it.key).parent }
                    .groupingBy { it }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key
                    ?: musicRoot().resolve("_playlists")
            val paths = added.map { pathFrom(folder, it, musicRoot()) }
            save(
                work = { PlaylistEditor.create(folder, name, paths) },
                failed = "Couldn't create it. There may already be a playlist of that name.",
                onSaved = { context.toast("Saved ${it.fileName}") },
            )
        }
    }

    /** [onRenamed] gets the playlist's new key, with the list already showing it. */
    fun rename(
        playlist: TrackGroup,
        name: String,
        onRenamed: (String) -> Unit,
    ) {
        allowed {
            save(
                work = {
                    PlaylistEditor.rename(Paths.get(playlist.key), name)
                        ?.also { movePlaylistPicture(File(playlist.key), it.toFile()) }
                },
                failed = "Couldn't rename it. There may already be a playlist of that name.",
                onSaved = { file ->
                    val key = file.toString()
                    val shown = file.fileName.toString().substringBeforeLast('.')
                    playlists = playlists?.map { if (it.key == playlist.key) it.copy(key = key, name = shown) else it }
                    if (favoritesKey == playlist.key) favoritesKey = key
                    PictureShelf.renamed(context, File(playlist.key), File(key))
                    onRenamed(key)
                },
            )
        }
    }

    fun delete(
        playlist: TrackGroup,
        onDeleted: () -> Unit,
    ) {
        allowed {
            save(
                work = {
                    playlist.takeIf { PlaylistEditor.delete(Paths.get(playlist.key)) }
                        ?.also { dropPlaylistPicture(File(playlist.key)) }
                },
                failed = "Couldn't delete it.",
                onSaved = {
                    playlists = playlists?.filterNot { it.key == playlist.key }
                    if (favoritesKey == playlist.key) favoritesKey = null
                    onDeleted()
                },
            )
        }
    }

    fun undo(edit: PlaylistEdit) {
        save(
            work = { if (PlaylistEditor.undo(edit)) edit else null },
            failed = "Couldn't undo: the playlist has changed since.",
            onSaved = {},
        )
    }

    private fun <T : Any> save(
        work: () -> T?,
        failed: String,
        onSaved: (T) -> Unit,
    ) {
        unsaved++
        scope.launch {
            val result = withContext(files) { work() }
            unsaved--
            if (result == null) context.toast(failed) else onSaved(result)
            if (unsaved == 0) reload()
        }
    }

    private fun allowed(proceed: () -> Unit) {
        writeGate.run(reason = "To change your playlist files,", declineLabel = "Not now") { granted ->
            // Refused: put back whatever the screen already moved.
            if (granted) proceed() else revision++
        }
    }
}

private fun pathFrom(
    folder: Path,
    track: TrackEntity,
    root: Path,
): String = M3u.entryPathFor(Paths.get(track.path), folder, root)

private fun Context.toast(message: String) {
    Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
}

internal const val FAVORITES_KEY = "favorites_playlist"
