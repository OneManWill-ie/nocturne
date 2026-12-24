package dev.nocturne.library.online

import java.io.File

/** Where logos go when an artist has no folder of their own, in the music folder. */
const val LOGO_FOLDER = "_logos"

private val logoNames = listOf("logo", "clearlogo")
private val imageTypes = listOf("png", "webp", "jpg", "jpeg")

private val unsafe = Regex("""[\\/:*?"<>|\x00-\x1f]""")

/** [name] as a file can be called, keeping it recognisable. */
fun safeFileName(name: String): String = name.replace(unsafe, "_").trim().trimStart('.').ifEmpty { "_" }

/**
 * The folder named for [artist] above any of their songs at [paths], below the
 * music folder. Null in a library that isn't filed by artist.
 */
fun artistFolder(
    paths: List<String>,
    artist: String,
    musicRoot: String,
): File? {
    val root = File(musicRoot)
    val wanted = plain(artist)
    return paths.asSequence()
        .mapNotNull { File(it).parentFile }
        .distinct()
        .flatMap { folder -> generateSequence(folder) { it.parentFile }.takeWhile { it != root } }
        .firstOrNull { plain(it.name) == wanted }
}

/**
 * A logo kept with the music: logo or clearlogo in the artist's folder, or one
 * named for the artist in the music folder's [LOGO_FOLDER].
 */
fun libraryLogo(
    paths: List<String>,
    artist: String,
    musicRoot: String,
): File? {
    val own = artistFolder(paths, artist, musicRoot)
    val inOwn = own?.let { folder -> logoNames.flatMap { name -> imageTypes.map { File(folder, "$name.$it") } } }
    val shared = imageTypes.map { File(File(musicRoot, LOGO_FOLDER), "${safeFileName(artist)}.$it") }
    return (inOwn.orEmpty() + shared).firstOrNull(File::isFile)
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
