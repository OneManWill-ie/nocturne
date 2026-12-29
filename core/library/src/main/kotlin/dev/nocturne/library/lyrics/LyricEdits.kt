@file:Suppress("MatchingDeclarationName") // changing lyrics a song already has

package dev.nocturne.library.lyrics

import dev.nocturne.library.tags.FileDates
import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.library.tags.LyricsExtractor
import dev.nocturne.library.tags.LyricsTagWriter
import dev.nocturne.library.tags.TaggedLyrics
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/** Where some lyrics of a song are. */
sealed interface LyricPlace {
    data class InFile(val file: Path) : LyricPlace

    data class InTag(val name: String) : LyricPlace
}

/** Lyrics as written, and where. */
data class HeldLyrics(val place: LyricPlace, val text: String)

private const val TEMP_SUFFIX = ".nocturne-tmp"

/** What the song's tags hold under any lyric name; empty when they can't be read. */
internal fun taggedLyrics(track: Path): List<TaggedLyrics> =
    try {
        FileTagSource(track).use { LyricsExtractor.named(it) }
    } catch (_: IOException) {
        emptyList()
    } catch (_: RuntimeException) {
        // A damaged tag only means this file has no readable lyrics.
        emptyList()
    }

/** Everywhere the song has lyrics: its files first, then its tags. */
fun lyricPlaces(track: Path): List<LyricPlace> =
    lyricFiles(track).map { LyricPlace.InFile(it) } +
        taggedLyrics(track).map { LyricPlace.InTag(it.name) }.distinct()

/** Writes [text] over what is at [place]; false, with it as it was, if it can't be. */
fun rewriteLyrics(
    track: Path,
    place: LyricPlace,
    text: String,
): Boolean =
    when (place) {
        is LyricPlace.InFile -> overwrite(place.file, text)
        is LyricPlace.InTag -> LyricsTagWriter.replace(track, place.name, text)
    }

/** Where new lyrics went, and what of the old ones couldn't be taken away. */
data class Replaced(val place: LyricPlace, val stayed: List<LyricPlace>)

/**
 * Makes [text] the song's only lyrics: under [tag] when one is given and the
 * tags can take it, else in a .lrc or .elrc beside the song. The old ones go
 * only once the new are written. Null if they couldn't be, with nothing changed.
 */
fun replaceLyrics(
    track: Path,
    text: String,
    wordByWord: Boolean,
    tag: String?,
): Replaced? {
    val place =
        tag?.takeIf { LyricsTagWriter.replace(track, it, text) }?.let { LyricPlace.InTag(it) }
            ?: lyricFile(track, wordByWord).takeIf { overwrite(it, text) }?.let { LyricPlace.InFile(it) }
    return place?.let { Replaced(it, removeLyrics(track, keeping = it, words = text.trim())) }
}

/** Takes away every lyric the song has; returns those that couldn't be. */
fun removeLyrics(track: Path): List<LyricPlace> = removeLyrics(track, keeping = null, words = null)

private fun removeLyrics(
    track: Path,
    keeping: LyricPlace?,
    words: String?,
): List<LyricPlace> {
    val files = lyricFiles(track).filter { LyricPlace.InFile(it) != keeping && !delete(it) }
    // A tag saying what was just written under another of its names is that writing.
    val tagged = keeping is LyricPlace.InTag
    val old = taggedLyrics(track).filterNot { tagged && it.text.trim() == words }.map { it.name }.distinct()
    for (name in old) LyricsTagWriter.clear(track, name, words.takeIf { tagged })
    val left = taggedLyrics(track).filterNot { tagged && it.text.trim() == words }
    return files.map { LyricPlace.InFile(it) } + left.map { LyricPlace.InTag(it.name) }.distinct()
}

private fun lyricFile(
    track: Path,
    wordByWord: Boolean,
): Path {
    val name = track.fileName.toString().substringBeforeLast('.')
    return track.resolveSibling("$name.${if (wordByWord) "elrc" else "lrc"}")
}

private fun delete(file: Path): Boolean =
    try {
        Files.deleteIfExists(file)
        true
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

/** By way of a new file beside it, so a failure leaves the old one whole. */
private fun overwrite(
    file: Path,
    text: String,
): Boolean {
    val temp = file.resolveSibling(file.fileName.toString() + TEMP_SUFFIX)
    return try {
        Files.write(temp, text.toByteArray())
        Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        FileDates.stamp(file)
        true
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    } finally {
        runCatching { Files.deleteIfExists(temp) }
    }
}
