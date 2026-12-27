@file:Suppress("MatchingDeclarationName") // where lyrics come from and which win

package dev.nocturne.library.lyrics

import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.library.tags.LyricsExtractor
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.file.Files
import java.nio.file.Path

/** Which to show when a song has lyrics both in its tags and in a file beside it. */
enum class LyricPreference { MostDetailed, EmbeddedFirst, FileFirst }

/** Words to sing count for more than a mark saying there are none, then the finer timing. */
private val byDetail = compareBy<Lyrics>({ !it.instrumental }, { it.sync })

/** [MostDetailed] is word by word over line by line over plain, the file winning a tie. */
fun chooseLyrics(
    embedded: Lyrics?,
    file: Lyrics?,
    preference: LyricPreference,
): Lyrics? =
    when {
        // Whichever is preferred, one with words beats one saying there are none.
        embedded?.instrumental == true && file != null -> file
        file?.instrumental == true && embedded != null -> embedded
        preference == LyricPreference.EmbeddedFirst -> embedded ?: file
        preference == LyricPreference.FileFirst -> file ?: embedded
        else -> listOfNotNull(file, embedded).maxWithOrNull(byDetail)
    }

/** The .elrc and .lrc files named like [track] in its folder, readable or not. */
fun lyricFiles(track: Path): List<Path> {
    val name = track.fileName?.toString()?.substringBeforeLast('.') ?: return emptyList()
    return listOf("elrc", "lrc").map { track.resolveSibling("$name.$it") }.filter(Files::exists)
}

/** Looked-up lyrics in [kept] count only for a song with none of its own. */
fun readLyrics(
    track: Path,
    preference: LyricPreference,
    kept: KeptLyrics? = null,
): Lyrics? {
    // Of two files the more detailed counts, the .elrc on a tie.
    fun best(files: List<Path>) = files.mapNotNull(::readFile).maxWithOrNull(byDetail)
    return chooseLyrics(readEmbedded(track), best(lyricFiles(track)), preference)
        ?: kept?.let { best(it.files(track)) }
}

/**
 * Every line of every version of [track]'s lyrics, each said once: searching
 * goes by all of them, not just the one that would be shown.
 */
fun allLyricLines(
    track: Path,
    kept: KeptLyrics? = null,
): List<String> {
    val files = lyricFiles(track) + kept?.files(track).orEmpty()
    val versions = files.mapNotNull(::readFile) + listOfNotNull(readEmbedded(track))
    return versions.flatMap { lyrics -> lyrics.lines.map { it.text } }.filter { it.isNotBlank() }.distinct()
}

private fun readFile(path: Path): Lyrics? =
    try {
        parseLyrics(decode(Files.readAllBytes(path)))
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

private fun readEmbedded(track: Path): Lyrics? =
    try {
        FileTagSource(track).use(LyricsExtractor::extract).mapNotNull(::parseLyrics).maxWithOrNull(byDetail)
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        // A damaged tag only means this file has no readable lyrics.
        null
    }

/** UTF-8 or UTF-16 by their marks, else UTF-8 if it holds up, else Windows-1252. */
private fun decode(bytes: ByteArray): String {
    val first = bytes.firstOrNull()?.toInt()?.and(BYTE)
    if (first == BOM_LE || first == BOM_BE) return String(bytes, Charsets.UTF_16)
    return try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        String(bytes, Charset.forName("windows-1252"))
    }
}

private const val BYTE = 0xFF
private const val BOM_LE = 0xFF
private const val BOM_BE = 0xFE
