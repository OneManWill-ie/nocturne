package dev.nocturne.library.playlist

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

    /** Every playlist under [root], by file name; hidden folders are skipped. */
    fun find(root: Path): List<Path> {
        val found = ArrayList<Path>()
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
                    if (file.toString().substringAfterLast('.').lowercase() in extensions) found.add(file)
                    return FileVisitResult.CONTINUE
                }

                // An unreadable folder or file is skipped, not fatal.
                override fun visitFileFailed(
                    file: Path,
                    exc: IOException,
                ): FileVisitResult = FileVisitResult.CONTINUE
            },
        )
        return found.sortedBy { it.fileName.toString().lowercase() }
    }

    /** UTF-8, falling back to the Western code page for old .m3u files. */
    fun read(file: Path): PlaylistDocument = M3u.parse(decode(Files.readAllBytes(file)))

    internal fun decode(bytes: ByteArray): String =
        try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        } catch (ignored: CharacterCodingException) {
            String(bytes, Charset.forName("windows-1252"))
        }
}
