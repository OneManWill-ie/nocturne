package dev.nocturne.library.playlist

import dev.nocturne.library.browse.NameOrder
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

/** Reading the live playlist files under the music root. Nothing here writes. */
object PlaylistFiles {
    private val extensions = setOf("m3u", "m3u8")

    /**
     * The playlists under [root], by file name. They are looked for in [root]
     * itself and in its folders named like "_playlists"; only when that finds
     * nothing is the whole tree walked, which takes many seconds on a large
     * library on a phone. Hidden folders are skipped.
     */
    fun find(root: Path): List<Path> {
        val found = ArrayList<Path>()
        for (child in childrenOf(root)) {
            val name = child.fileName.toString()
            if (name.contains("playlist", ignoreCase = true) && !name.startsWith(".") && Files.isDirectory(child)) {
                walk(child, found)
            } else if (isPlaylist(child) && Files.isRegularFile(child)) {
                found.add(child)
            }
        }
        if (found.isEmpty()) walk(root, found)
        return found.sortedBy { NameOrder.filed(it.fileName.toString()).lowercase() }
    }

    private fun childrenOf(dir: Path): List<Path> =
        try {
            Files.newDirectoryStream(dir).use { it.toList() }
        } catch (ignored: IOException) {
            emptyList()
        }

    private fun isPlaylist(file: Path): Boolean = file.toString().substringAfterLast('.').lowercase() in extensions

    private fun walk(
        root: Path,
        found: MutableList<Path>,
    ) {
        Files.walkFileTree(
            root,
            object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(
                    dir: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult =
                    if (dir != root && dir.fileName.toString().startsWith(".")) {
                        FileVisitResult.SKIP_SUBTREE
                    } else {
                        FileVisitResult.CONTINUE
                    }

                override fun visitFile(
                    file: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult {
                    if (isPlaylist(file)) found.add(file)
                    return FileVisitResult.CONTINUE
                }

                // An unreadable folder or file is skipped, not fatal.
                override fun visitFileFailed(
                    file: Path,
                    exc: IOException,
                ): FileVisitResult = FileVisitResult.CONTINUE
            },
        )
    }

    /** UTF-8, falling back to the Western code page for old .m3u files. */
    fun read(file: Path): PlaylistDocument = M3u.parse(decode(Files.readAllBytes(file)))

    /** The file as text, for reading it as it is. */
    fun text(file: Path): String = decode(Files.readAllBytes(file)).removePrefix(M3u.UTF8_BOM)

    internal fun decode(bytes: ByteArray): String =
        try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        } catch (ignored: CharacterCodingException) {
            String(bytes, Charset.forName("windows-1252"))
        }
}
