package dev.nocturne.player.pictures

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.online.libraryIcon
import dev.nocturne.library.online.libraryLogo
import dev.nocturne.library.online.playlistPicture
import dev.nocturne.library.online.safeFileName
import dev.nocturne.player.logos.LogoShelf
import java.io.File

/** Where each picture is: chosen and kept in the app, or a file among the music. */
object PictureShelf {
    /** Counts changes to icons, so that whatever shows one looks again. */
    var version by mutableIntStateOf(0)
        private set

    fun changed() {
        version++
    }

    /** Nocturne's own copy of one chosen by hand. */
    fun own(
        context: Context,
        subject: Subject,
        kind: PictureKind,
    ): File =
        when {
            kind == PictureKind.Logo -> LogoShelf.chosen(context, subject.name)
            subject.playlist != null -> File(context.filesDir, "icons/playlists/${key(subject.playlist)}")
            else -> File(context.filesDir, "icons/artists/${safeFileName(subject.name.lowercase())}")
        }

    /** The picture file among the music, if there is one. */
    fun beside(
        subject: Subject,
        kind: PictureKind,
        musicRoot: String,
    ): File? =
        when {
            kind == PictureKind.Logo -> libraryLogo(subject.paths, subject.name, musicRoot)
            subject.playlist != null -> playlistPicture(subject.playlist)
            else -> libraryIcon(subject.paths, subject.name, musicRoot)
        }

    /** The icon to show, one kept in the app before one among the music. */
    fun icon(
        context: Context,
        subject: Subject,
        musicRoot: String,
    ): File? =
        own(context, subject, PictureKind.Icon).takeIf(File::isFile)
            ?: beside(subject, PictureKind.Icon, musicRoot)

    /** A playlist was renamed: a picture kept in the app goes with it. */
    fun renamed(
        context: Context,
        from: File,
        to: File,
    ) {
        val kept = File(context.filesDir, "icons/playlists/${key(from)}")
        if (kept.isFile) kept.renameTo(File(kept.parentFile, key(to)))
        changed()
    }

    // The name alone could be two playlists in two folders.
    private fun key(playlist: File): String {
        val name = safeFileName(playlist.name.lowercase())
        return "$name-${playlist.path.lowercase().hashCode()}"
    }
}
