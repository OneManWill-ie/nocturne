package dev.nocturne.library.tags

import java.io.RandomAccessFile
import java.nio.file.Path

/**
 * Random-access byte source for tag parsing: parsers read only headers and
 * tag blocks, never whole audio files. Pure JVM (no Android imports) so
 * the parser suite runs as plain unit tests.
 */
interface TagSource {
    val length: Long

    /** Reads [size] bytes at [offset]; throws IndexOutOfBounds-style errors on bad ranges. */
    fun read(
        offset: Long,
        size: Int,
    ): ByteArray
}

/** In-memory source for tests and small blobs. */
class ByteArrayTagSource(private val bytes: ByteArray) : TagSource {
    override val length: Long get() = bytes.size.toLong()

    override fun read(
        offset: Long,
        size: Int,
    ): ByteArray {
        val from = offset.toInt()
        require(from >= 0 && size >= 0 && from + size <= bytes.size) {
            "read [$offset,${offset + size}) outside ${bytes.size}"
        }
        return bytes.copyOfRange(from, from + size)
    }
}

/** File-backed source reading through [RandomAccessFile]. */
class FileTagSource(path: Path) : TagSource, AutoCloseable {
    private val file = RandomAccessFile(path.toFile(), "r")
    override val length: Long get() = file.length()

    override fun read(
        offset: Long,
        size: Int,
    ): ByteArray {
        file.seek(offset)
        val out = ByteArray(size)
        file.readFully(out)
        return out
    }

    override fun close() = file.close()
}
