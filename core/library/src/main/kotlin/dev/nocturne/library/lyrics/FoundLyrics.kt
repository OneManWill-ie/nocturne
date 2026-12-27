@file:Suppress("MatchingDeclarationName") // where lyrics that were looked up are put

package dev.nocturne.library.lyrics

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest

/** Lyrics Nocturne looked up and keeps to itself, rather than among the music. */
class KeptLyrics(private val folder: File) {
    fun file(
        track: Path,
        wordByWord: Boolean,
    ): Path {
        val digest = MessageDigest.getInstance("SHA-1").digest(track.toString().toByteArray())
        val name = digest.joinToString("") { "%02x".format(it) }
        return File(folder, "$name.${extension(wordByWord)}").toPath()
    }

    /** Those kept for [track], readable or not. */
    fun files(track: Path): List<Path> = listOf(true, false).map { file(track, it) }.filter(Files::exists)
}

private fun extension(wordByWord: Boolean): String = if (wordByWord) "elrc" else "lrc"

/**
 * Writes looked-up lyrics for [track]: beside it when [beside] and that is
 * allowed, else into [kept]. Nothing is ever replaced: null when the song has
 * lyrics already, or nothing could be written.
 */
fun saveFoundLyrics(
    track: Path,
    text: String,
    wordByWord: Boolean,
    beside: Boolean,
    kept: KeptLyrics,
): Path? {
    if (readLyrics(track, LyricPreference.MostDetailed, kept) != null) return null
    val name = track.fileName.toString().substringBeforeLast('.')
    val besides = track.resolveSibling("$name.${extension(wordByWord)}").takeIf { beside }
    return besides?.let { writeNew(it, text) } ?: writeNew(kept.file(track, wordByWord), text)
}

/** Null if there is a file there already, or it can't be written. */
private fun writeNew(
    file: Path,
    text: String,
): Path? =
    try {
        file.parent?.let(Files::createDirectories)
        Files.write(file, text.toByteArray(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }
