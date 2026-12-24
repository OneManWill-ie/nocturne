package dev.nocturne.library.tags

import java.io.OutputStream
import java.security.MessageDigest

/** Makes a [TagEdit] in one kind of container, into a new copy of the file. */
internal interface TagRewriter {
    /** Writes the whole new file to [out]; false if this file's layout isn't one we dare edit. */
    fun rewrite(
        source: TagSource,
        out: OutputStream,
        edit: TagEdit,
    ): Boolean

    /** A digest of everything that is audio, which a rewrite must not change. */
    fun audioDigest(source: TagSource): ByteArray?
}

private const val CHUNK = 64 * 1024

internal fun TagSource.copyTo(
    out: OutputStream,
    from: Long,
) {
    var at = from
    while (at < length) {
        val size = minOf(CHUNK.toLong(), length - at).toInt()
        out.write(read(at, size))
        at += size
    }
}

internal fun TagSource.digestFrom(from: Long): ByteArray {
    val digest = MessageDigest.getInstance("SHA-256")
    var at = from
    while (at < length) {
        val size = minOf(CHUNK.toLong(), length - at).toInt()
        digest.update(read(at, size))
        at += size
    }
    return digest.digest()
}
