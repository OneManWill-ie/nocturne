package dev.nocturne.library.playlist

import java.nio.file.Path

/**
 * Where playlists are looked for. With [only] given, in those folders and
 * nowhere else; otherwise anywhere under the music folder, [known] being the
 * files a scan has seen there, so the whole tree needn't be walked to show
 * them. The folders in [also] are read either way.
 */
data class PlaylistSources(
    val only: List<Path> = emptyList(),
    val known: List<Path> = emptyList(),
    val also: List<Path> = emptyList(),
)

/**
 * Where a new playlist is saved: the folder chosen; or else the one the others
 * are in (the one with most of them, if they are spread about); or else a
 * "_playlists" folder in the music folder.
 */
fun newPlaylistFolder(
    chosen: Path?,
    playlists: List<Path>,
    root: Path,
): Path =
    chosen
        ?: playlists.mapNotNull { it.parent }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        ?: root.resolve("_playlists")
