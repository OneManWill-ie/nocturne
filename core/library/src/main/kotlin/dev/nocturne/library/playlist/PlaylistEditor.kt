package dev.nocturne.library.playlist

import dev.nocturne.library.tags.FileDates
import java.io.IOException
import java.nio.charset.Charset
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/** A file as it was before and after an edit, which is enough to take it back. */
class PlaylistEdit(val file: Path, val before: ByteArray, val after: ByteArray)

/** Changes to the live playlist files (spec-playlists §2 and §4). */
object PlaylistEditor {
    private const val TEMP_SUFFIX = ".nocturne-tmp"
    private val legacy: Charset = Charset.forName("windows-1252")
    private val illegalInNames = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")

    /**
     * Applies [change] to [file], if its path lines are still [expected]: a
     * file changed by someone else wins. Returns null, with nothing written,
     * when it has or when the file can't be written.
     */
    fun edit(
        file: Path,
        expected: List<String>,
        change: (PlaylistDocument) -> PlaylistDocument,
    ): PlaylistEdit? =
        try {
            val before = Files.readAllBytes(file)
            val text = PlaylistFiles.decode(before)
            val document = M3u.parse(text)
            if (document.entries.map { it.path } != expected) {
                null
            } else {
                val after = encode(M3u.write(change(document)), wasLegacy = !isUtf8(before, text))
                replace(file, after)
                PlaylistEdit(file, before, after)
            }
        } catch (ignored: IOException) {
            null
        }

    /** Puts the file back as it was, unless it has changed again since [edit]. */
    fun undo(edit: PlaylistEdit): Boolean =
        try {
            val unchanged = Files.readAllBytes(edit.file).contentEquals(edit.after)
            if (unchanged) replace(edit.file, edit.before)
            unchanged
        } catch (ignored: IOException) {
            false
        }

    /** A new playlist in [folder]; null if one of that name exists or it can't be written. */
    fun create(
        folder: Path,
        name: String,
        paths: List<String>,
    ): Path? {
        val clean = fileName(name) ?: return null
        val file = folder.resolve("$clean.m3u8")
        val text = (listOf(M3u.HEADER) + paths).joinToString("\n", postfix = "\n")
        return try {
            Files.createDirectories(folder)
            Files.createFile(file)
            replace(file, text.toByteArray(Charsets.UTF_8))
            file
        } catch (ignored: FileAlreadyExistsException) {
            null
        } catch (ignored: IOException) {
            null
        }
    }

    /**
     * The same file under [name], keeping its extension. Null if the name is
     * unusable or another file has it, or it can't be moved.
     */
    fun rename(
        file: Path,
        name: String,
    ): Path? {
        val clean = fileName(name) ?: return null
        val target = file.resolveSibling("$clean.${file.fileName.toString().substringAfterLast('.')}")
        // Phone storage ignores case, so a change of case goes by way of a third name.
        val onlyCase = target.toString().equals(file.toString(), ignoreCase = true)
        return try {
            when {
                // As text: some systems call paths equal that differ in case.
                target.toString() == file.toString() -> file
                onlyCase -> {
                    val between = file.resolveSibling(file.fileName.toString() + TEMP_SUFFIX)
                    Files.move(Files.move(file, between), target)
                }
                Files.exists(target) -> null
                else -> Files.move(file, target)
            }
        } catch (ignored: IOException) {
            null
        }
    }

    /** Removes the file itself; the songs it lists are not touched. */
    fun delete(file: Path): Boolean =
        try {
            Files.deleteIfExists(file)
        } catch (ignored: IOException) {
            false
        }

    /** [name] as a file can be called, or null if nothing is left of it. */
    private fun fileName(name: String): String? {
        val clean = name.replace(illegalInNames, "").trim().trimStart('.')
        return clean.ifEmpty { null }
    }

    private fun isUtf8(
        bytes: ByteArray,
        text: String,
    ): Boolean = text.toByteArray(Charsets.UTF_8).contentEquals(bytes)

    /** An old code-page file stays in its code page, unless a new name doesn't fit in it. */
    private fun encode(
        text: String,
        wasLegacy: Boolean,
    ): ByteArray {
        val keep = wasLegacy && legacy.newEncoder().canEncode(text)
        return text.toByteArray(if (keep) legacy else Charsets.UTF_8)
    }

    private fun replace(
        file: Path,
        bytes: ByteArray,
    ) {
        val temp = file.resolveSibling(file.fileName.toString() + TEMP_SUFFIX)
        try {
            Files.write(temp, bytes)
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            FileDates.stamp(file)
        } finally {
            Files.deleteIfExists(temp)
        }
    }
}

/** The entry at [from], comments and all, moved to [to]. */
fun PlaylistDocument.moved(
    from: Int,
    to: Int,
): PlaylistDocument {
    val changed = entries.toMutableList()
    changed.add(to, changed.removeAt(from))
    return copy(entries = changed)
}

fun PlaylistDocument.removed(index: Int): PlaylistDocument {
    return copy(entries = entries.filterIndexed { i, _ -> i != index })
}

/** New entries go last, as bare path lines. */
fun PlaylistDocument.appended(paths: List<String>): PlaylistDocument {
    // A file with nothing in it parses as one blank line; don't keep it under the new entries.
    val tail = if (entries.isEmpty()) epilogue.filter { it.isNotBlank() } else epilogue
    val added = paths.map { PlaylistEntry(emptyList(), it) }
    return copy(entries = entries + added, epilogue = tail, terminated = terminated || entries.isEmpty())
}
