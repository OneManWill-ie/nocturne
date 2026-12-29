package dev.nocturne.library.online

import java.io.File
import java.io.IOException

/** Where icons go when an artist has no folder of their own, in the music folder. */
const val ICON_FOLDER = "_icons"

private val iconNames = listOf("icon", "artist")

/** What the logo scripts call a squarer logo: offered as an icon, never used unasked. */
private const val SPARE_ICON = "logo-icon"

private val playlistTypes = setOf("m3u", "m3u8")

/**
 * An artist's icon kept with the music: icon or artist in one of their own
 * folders, or one named for them in the music folder's [ICON_FOLDER].
 */
fun libraryIcon(
    paths: List<String>,
    artist: String,
    musicRoot: String,
): File? {
    val own =
        artistFolders(paths, artist, musicRoot).asSequence()
            .flatMap { folder -> iconNames.flatMap { name -> imageTypes.map { File(folder, "$name.$it") } } }
    val shared = imageTypes.asSequence().map { File(File(musicRoot, ICON_FOLDER), "${safeFileName(artist)}.$it") }
    return (own + shared).firstOrNull(File::isFile)
}

/** Where a chosen icon of [type] is saved among the music. */
fun iconTarget(
    paths: List<String>,
    artist: String,
    musicRoot: String,
    type: String,
): File =
    artistFolder(paths, artist, musicRoot)?.let { File(it, "icon.$type") }
        ?: File(File(musicRoot, ICON_FOLDER), "${safeFileName(artist)}.$type")

/** A `logo-icon` picture in one of the artist's folders. */
fun spareIcon(
    paths: List<String>,
    artist: String,
    musicRoot: String,
): File? =
    artistFolders(paths, artist, musicRoot)
        .flatMap { folder -> imageTypes.map { File(folder, "$SPARE_ICON.$it") } }
        .firstOrNull(File::isFile)

/** The picture beside the playlist file, named as it is. */
fun playlistPicture(playlist: File): File? {
    val named = imageTypes.map { playlistPictureTarget(playlist, it) }
    return named.firstOrNull(File::isFile)
}

fun playlistPictureTarget(
    playlist: File,
    type: String,
): File = File(playlist.parentFile, "${playlist.nameWithoutExtension}.$type")

/** Whether another playlist file goes by the same name, so shares the picture. */
private fun sharesPicture(playlist: File): Boolean =
    playlistTypes.any { type ->
        val other = File(playlist.parentFile, "${playlist.nameWithoutExtension}.$type")
        other.name != playlist.name && other.isFile
    }

/**
 * Takes a playlist's picture along after its file was renamed [from] one name
 * [to] another. Another playlist still going by the old name keeps its own.
 */
fun movePlaylistPicture(
    from: File,
    to: File,
) {
    val picture = playlistPicture(from) ?: return
    val target = playlistPictureTarget(to, picture.extension)
    if (target.exists()) return
    if (sharesPicture(from)) picture.copyTo(target) else picture.renameTo(target)
}

/** Removes a playlist's picture, its file having gone, unless another still uses it. */
fun dropPlaylistPicture(playlist: File) {
    if (!sharesPicture(playlist)) playlistPicture(playlist)?.delete()
}

/**
 * Writes [bytes] as [target], aside first so a half-written picture is never
 * found. [old], the picture it takes over from, goes once the new one is in.
 */
fun putPicture(
    target: File,
    bytes: ByteArray,
    old: File? = null,
): Boolean =
    try {
        target.parentFile?.mkdirs()
        val part = File(target.parentFile, "${target.name}.part")
        part.writeBytes(bytes)
        val kept = part.renameTo(target)
        if (!kept) part.delete()
        if (kept && old != null && old.name != target.name) old.delete()
        kept
    } catch (ignored: IOException) {
        false
    }
