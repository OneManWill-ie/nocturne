package dev.nocturne.library.online

import java.io.File

/** Where logos go when an artist has no folder of their own, in the music folder. */
const val LOGO_FOLDER = "_logos"

private val logoNames = listOf("logo", "clearlogo")
internal val imageTypes = listOf("png", "webp", "jpg", "jpeg")

private const val ALBUM_MARK = " - "

private val unsafe = Regex("""[\\/:*?"<>|\x00-\x1f]""")

/** [name] as a file can be called, keeping it recognisable. */
fun safeFileName(name: String): String = name.replace(unsafe, "_").trim().trimStart('.').ifEmpty { "_" }

/**
 * The folders named for [artist] above any of their songs at [paths], below the
 * music folder: more than one where, say, lossless and lossy copies are filed
 * apart. Empty in a library that isn't filed by artist.
 */
fun artistFolders(
    paths: List<String>,
    artist: String,
    musicRoot: String,
): List<File> {
    val wanted = plain(artist)
    return foldersAbove(paths, musicRoot).filter { plain(it.name) == wanted }
}

/** The first of [artistFolders]. */
fun artistFolder(
    paths: List<String>,
    artist: String,
    musicRoot: String,
): File? = artistFolders(paths, artist, musicRoot).firstOrNull()

/** Every folder holding one of [paths], and those above it, short of the music folder. */
private fun foldersAbove(
    paths: List<String>,
    musicRoot: String,
): List<File> {
    val root = File(musicRoot)
    return paths.asSequence()
        .mapNotNull { File(it).parentFile }
        .distinct()
        .flatMap { folder -> generateSequence(folder) { it.parentFile }.takeWhile { it != root } }
        .distinct()
        .toList()
}

/**
 * Where an artist's own logo may lie, likeliest first: their folders, then the
 * album and disc folders inside those, then folders called "Artist - Album".
 * A folder that only holds a song they guest on is none of these.
 */
internal fun logoFolders(
    paths: List<String>,
    artist: String,
    musicRoot: String,
): List<File> {
    val wanted = plain(artist)
    val above = foldersAbove(paths, musicRoot)
    val own = above.filter { plain(it.name) == wanted }
    val inside = above.filter { folder -> own.any { folder != it && folder.startsWith(it) } }
    val albums = above.filter { ALBUM_MARK in it.name && plain(it.name.substringBefore(ALBUM_MARK)) == wanted }
    return (own + inside + albums).distinct()
}

/**
 * A logo kept with the music: logo or clearlogo in one of the artist's folders,
 * or one named for the artist in the music folder's [LOGO_FOLDER].
 */
fun libraryLogo(
    paths: List<String>,
    artist: String,
    musicRoot: String,
): File? {
    val own =
        logoFolders(paths, artist, musicRoot).asSequence()
            .flatMap { folder -> logoNames.flatMap { name -> imageTypes.map { File(folder, "$name.$it") } } }
    val shared = imageTypes.asSequence().map { File(File(musicRoot, LOGO_FOLDER), "${safeFileName(artist)}.$it") }
    return (own + shared).firstOrNull(File::isFile)
}

/** Where a fetched logo is saved among the music. */
fun logoTarget(
    paths: List<String>,
    artist: String,
    musicRoot: String,
    type: String,
): File =
    artistFolder(paths, artist, musicRoot)?.let { File(it, "logo.$type") }
        ?: File(File(musicRoot, LOGO_FOLDER), "${safeFileName(artist)}.$type")

/** The copy of [fetched] saved among the music, if the logo there is that very picture. */
fun savedCopy(
    paths: List<String>,
    artist: String,
    musicRoot: String,
    fetched: File,
): File? =
    libraryLogo(paths, artist, musicRoot)?.takeIf {
        fetched.isFile && it.length() == fetched.length() && it.readBytes().contentEquals(fetched.readBytes())
    }
