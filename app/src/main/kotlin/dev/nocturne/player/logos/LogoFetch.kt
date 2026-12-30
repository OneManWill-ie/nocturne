package dev.nocturne.player.logos

import android.content.Context
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.online.FoundLogo
import dev.nocturne.library.online.HttpWeb
import dev.nocturne.library.online.LogoLookup
import dev.nocturne.library.online.libraryLogo
import dev.nocturne.library.online.logoTarget
import dev.nocturne.library.online.putPicture
import dev.nocturne.library.online.taggedArtistId
import dev.nocturne.playback.lastfm.SongTagReader
import dev.nocturne.player.files.FileAccess
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// One at a time: a page and the menu over it want the same logo.
private val fetching = Mutex()

/** Looks [artist]'s logo up and keeps it; true if there is now one. */
suspend fun fetchLogo(
    context: Context,
    artist: TrackGroup,
    choices: LogoChoices,
): Boolean =
    fetching.withLock {
        val kept = LogoShelf.fetched(context, artist.name)
        val misses = LogoMisses(context)
        if (!kept.isFile && !misses.missed(artist.name)) {
            // A band member may be on no song at all.
            val song = artist.tracks.firstOrNull()
            val tags = song?.let { SongTagReader(context).read(it.path, emptyMap()) }.orEmpty()
            val albums = artist.tracks.mapNotNull { it.album }.distinct()
            val id = taggedArtistId(artist.name, tags)
            val lookup = LogoLookup(HttpWeb)
            when (val found = lookup.find(artist.name, id, albums, choices.audioDbKey, choices.fanartKey)) {
                is FoundLogo.Image -> putPicture(kept, found.bytes)
                FoundLogo.None -> misses.miss(artist.name)
                FoundLogo.Unreachable -> Unit
            }
        }
        kept.isFile
    }

/**
 * Copies a fetched logo in among the music: into the artist's folder, or the
 * shared logo folder when they have none. Nothing already there is replaced.
 */
fun keepWithMusic(
    context: Context,
    artist: TrackGroup,
    musicRoot: String,
) {
    val fetched = LogoShelf.fetched(context, artist.name)
    val paths = artist.tracks.map { it.path }
    if (!fetched.isFile || !FileAccess.canWrite(context)) return
    if (libraryLogo(paths, artist.name, musicRoot) != null) return
    val bytes = fetched.readBytes()
    val type = if (bytes.firstOrNull() == PNG_START) "png" else "jpg"
    putPicture(logoTarget(paths, artist.name, musicRoot, type), bytes)
}

private const val PNG_START = 0x89.toByte()
