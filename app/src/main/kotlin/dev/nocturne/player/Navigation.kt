@file:Suppress("MatchingDeclarationName") // the pages that open over the library

package dev.nocturne.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList

enum class DetailKind {
    CarStart,
    SongParts,
    AlbumVersions,
    ArtistLayout,
    Artist,
    AlbumArtist,
    Album,
    Genre,
    Folder,
    Playlist,
    Search,
    Settings,
    Tabs,
    Favorites,
    ReplayGain,
    Lyrics,
    LastFm,
    Artists,
    Widgets,
    NowPlayingButtons,
    ButtonRow,
    SleepFade,
    Playback,
    Opening,
    Backup,
    Titles,
    Marks,
    Logos,
    Appearance,
    History,
    Year,
    Decade,
    BandMembers,
}

/** A page of its own, held by key so it follows rescans. */
data class Destination(val kind: DetailKind, val key: String)

data class LineFocus(val key: String, val line: Int)

/** The pages opened over the library, the last one showing. */
class Navigator(opened: List<Destination> = emptyList()) {
    val stack = opened.toMutableStateList()

    /** A line a playlist's page should scroll to as soon as it can. */
    var focus by mutableStateOf<LineFocus?>(null)

    fun openPlaylist(
        key: String,
        line: Int,
    ) {
        focus = LineFocus(key, line)
        open(DetailKind.Playlist, key)
    }

    fun open(
        kind: DetailKind,
        key: String,
    ) {
        val destination = Destination(kind, key)
        if (stack.lastOrNull() != destination) stack.add(destination)
    }

    fun back() {
        stack.removeLastOrNull()
    }

    /** Another page in place of this one, so that Back doesn't return to it. */
    fun replace(
        kind: DetailKind,
        key: String,
    ) {
        stack.removeLastOrNull()
        open(kind, key)
    }

    /** Back to the library itself, with every page closed. */
    fun home() {
        stack.clear()
    }
}

@Composable
fun rememberNavigator(): Navigator = rememberSaveable(saver = navigatorSaver) { Navigator() }

private val navigatorSaver =
    listSaver<Navigator, String>(
        save = { navigator -> navigator.stack.map { "${it.kind.name}:${it.key}" } },
        restore = { saved ->
            Navigator(
                saved.map {
                    Destination(DetailKind.valueOf(it.substringBefore(':')), it.substringAfter(':'))
                },
            )
        },
    )
