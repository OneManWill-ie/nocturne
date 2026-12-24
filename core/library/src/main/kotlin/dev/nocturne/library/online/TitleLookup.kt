package dev.nocturne.library.online

import java.text.Normalizer
import kotlin.math.abs

/** What is known of a song when asking after its title. */
data class SongQuery(
    val title: String,
    val artist: String,
    val durationMs: Long? = null,
    /** MusicBrainz's id for the recording, when the file carries it. */
    val recordingId: String? = null,
)

/** A title in English, and one spelt out in Latin letters; either may not exist. */
data class Translations(
    val translated: String? = null,
    val romanized: String? = null,
)

/**
 * Finds a song's translated title on MusicBrainz. Translated and romanised track
 * lists are kept there as "pseudo-releases" of the same recordings, so one search
 * finds them and each is then asked what language it is in.
 */
class TitleLookup(private val web: Web) {
    /** Null when MusicBrainz couldn't be asked; empty when it has nothing. */
    fun find(song: SongQuery): Translations? {
        val search = ask("recording?query=${encoded(queryFor(song))}&limit=$SEARCHED")
        return search?.let { byLanguage(otherTitles(it, song).take(LOOKED_AT)) }
    }

    /** Asks each release what language it is in, until one is in English. */
    private fun byLanguage(titles: List<Pair<String, String>>): Translations? {
        var found = Translations()
        for ((release, title) in titles) {
            val text = ask("release/$release?")?.get("text-representation") ?: return null
            when {
                text["language"].string == "eng" -> found = found.copy(translated = title)
                text["script"].string == "Latn" && found.romanized == null ->
                    found = found.copy(romanized = title)
            }
            if (found.translated != null) break
        }
        return found
    }

    private fun ask(path: String): Json? = web.get("$API$path&fmt=json")?.let { Json.parse(it.decodeToString()) }

    private fun queryFor(song: SongQuery): String =
        song.recordingId?.let { "rid:${quoted(it)}" }
            ?: "recording:${quoted(song.title)} AND artist:${quoted(song.artist)}"

    /**
     * The other titles the song has been listed under, with the release listing
     * each: from the recordings that are closest to it in length first.
     */
    private fun otherTitles(
        search: Json,
        song: SongQuery,
    ): List<Pair<String, String>> {
        val own = plain(song.title)
        val same =
            search["recordings"].list.filter {
                // A file that names its recording needs no more proof.
                song.recordingId != null ||
                    ((it["score"].number ?: 0) >= SURE && plain(it["title"].string.orEmpty()) == own)
            }
        val length = song.durationMs
        val nearest =
            if (length == null) {
                same
            } else {
                same.sortedBy { it["length"].number?.let { theirs -> abs(theirs - length) } ?: Long.MAX_VALUE }
            }
        return nearest
            .flatMap { it["releases"].list }
            .filter { it["status"].string == "Pseudo-Release" }
            .mapNotNull { release ->
                val id = release["id"].string
                val title = release["media"].list.firstOrNull()?.get("track")?.list?.firstOrNull()?.get("title")?.string
                if (id == null || title == null || plain(title) == own) null else id to title
            }.distinctBy { plain(it.second) }
    }

    private companion object {
        const val API = "https://musicbrainz.org/ws/2/"
        const val SEARCHED = 25
        const val LOOKED_AT = 4
        const val SURE = 90
    }
}

/** A value as MusicBrainz's search syntax takes it. */
internal fun quoted(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

/** A name with the differences taggers make ironed out: case, width, punctuation and spacing. */
internal fun plain(text: String): String {
    val folded = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase()
    return folded.filter(Char::isLetterOrDigit).ifEmpty { folded.trim() }
}
