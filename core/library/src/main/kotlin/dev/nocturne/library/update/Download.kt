package dev.nocturne.library.update

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

private const val BUFFER = 64 * 1024

/**
 * Writes [source] to [into] and says whether it is, to the byte, the file
 * [release] lists. One that isn't is removed.
 */
fun receive(
    source: InputStream,
    into: File,
    release: Release,
    onProgress: (Float) -> Unit = {},
): Boolean {
    var whole = false
    try {
        val digest = MessageDigest.getInstance("SHA-256")
        var count = 0L
        into.outputStream().use { out ->
            val buffer = ByteArray(BUFFER)
            var read = source.read(buffer)
            // Anything past the listed size is already wrong, so it is read no further.
            while (read >= 0 && count <= release.apkSize) {
                out.write(buffer, 0, read)
                digest.update(buffer, 0, read)
                count += read
                onProgress((count.toFloat() / release.apkSize).coerceAtMost(1f))
                read = source.read(buffer)
            }
        }
        val sum = digest.digest().joinToString("") { "%02x".format(it) }
        whole = count == release.apkSize && (release.sha256 == null || sum.equals(release.sha256, ignoreCase = true))
    } finally {
        if (!whole) into.delete()
    }
    return whole
}
