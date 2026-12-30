package dev.nocturne.library.tags

import kotlin.math.min
import kotlin.math.pow

/**
 * Vorbis-comment key/value reading shared by FLAC (metadata block type 4)
 * and Ogg (comment-header packet). Values are UTF-8 "KEY=value".
 */
@Suppress("MagicNumber", "TooManyFunctions", "ReturnCount") // byte-level format code: bounds checks return early
object VorbisComments {
    /** [opusHeaderDb] is an Opus file's OpusHead output gain; null for everything else. */
    fun parse(
        packet: ByteArray,
        opusHeaderDb: Double? = null,
    ): ParsedTags {
        val builder = Builder()
        forEachEntry(packet) { key, value -> builder.apply(key, value) }
        val tags = builder.build()
        return if (opusHeaderDb == null) tags else builder.withOpusHeader(tags, opusHeaderDb)
    }

    /** Visits every "KEY=value" entry; stops quietly at the first truncated one. */
    internal fun forEachEntry(
        packet: ByteArray,
        visit: (key: String, value: String) -> Unit,
    ) {
        var pos = 0

        val vendorLen = u32Le(packet, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen > packet.size) return
        pos += vendorLen.toInt()

        if (pos + 4 > packet.size) return
        val count = u32Le(packet, pos)
        pos += 4

        val repeats = if (count in 0..MAX_COMMENTS) count.toInt() else 0
        repeat(repeats) {
            if (pos + 4 > packet.size) return
            val len = u32Le(packet, pos)
            pos += 4
            if (len < 0 || pos + len > packet.size) return
            val entry = String(packet, pos, len.toInt(), Charsets.UTF_8)
            pos += len.toInt()
            visit(entry.substringBefore('='), entry.substringAfter('=', ""))
        }
    }

    private const val MAX_COMMENTS = 1_000L

    private fun u32Le(
        b: ByteArray,
        at: Int,
    ): Long {
        if (at + 4 > b.size) return -1L
        return (b[at].toLong() and 0xFF) or
            ((b[at + 1].toLong() and 0xFF) shl 8) or
            ((b[at + 2].toLong() and 0xFF) shl 16) or
            ((b[at + 3].toLong() and 0xFF) shl 24)
    }

    internal const val BAND_MEMBERS = "BANDMEMBERS"
    private val YEAR = Regex("""\d{4}""")
    private val SEVERAL = setOf("ARTIST", "ALBUMARTIST", "ALBUM ARTIST", "GENRE")
    private const val R128_STEPS_PER_DB = 256.0
    private const val R128_TO_REPLAYGAIN_DB = 5.0
    private const val DB_BASE = 10.0
    private const val DB_PER_DECADE = 20.0

    /** Maps one KEY/value pair onto the tag builder. */
    internal class Builder {
        private val fields = mutableMapOf<String, String>()

        fun apply(
            key: String,
            value: String?,
        ) {
            if (key.isEmpty() || value.isNullOrEmpty()) return
            val name = key.uppercase()
            // One field of many lines: the first one given counts, not the last.
            if (name == BAND_MEMBERS) {
                fields.putIfAbsent(name, value.substringBefore('\u0000'))
                return
            }
            // Several names come as repeated fields or NUL-separated; they are kept joined with ';'.
            fields[name] =
                if (name in SEVERAL) joined(fields[name], value) else value.substringBefore('\u0000')
        }

        private fun joined(
            before: String?,
            added: String,
        ): String {
            val more = added.replace("\uFEFF", "").replace("&amp;", "&").split('\u0000', ';')
            return (before?.split(';').orEmpty() + more)
                .map(String::trim)
                .filter(String::isNotEmpty)
                .distinctBy(String::lowercase)
                .joinToString(";")
        }

        /**
         * The decoder applies the header gain itself. Turning a file down that way
         * leaves headroom, which stands in for the peak Opus doesn't tag; and in a
         * file with R128 tags a set header gain is the album's level (RFC 7845).
         */
        fun withOpusHeader(
            tags: ParsedTags,
            headerDb: Double,
        ): ParsedTags {
            val peak = DB_BASE.pow(min(headerDb, 0.0) / DB_PER_DECADE)
            val headerIsAlbum = headerDb != 0.0 && "R128_TRACK_GAIN" in fields
            return tags.copy(
                rgTrackPeak = tags.rgTrackPeak ?: peak,
                rgAlbumGain = tags.rgAlbumGain ?: R128_TO_REPLAYGAIN_DB.takeIf { headerIsAlbum },
                rgAlbumPeak = tags.rgAlbumPeak ?: peak,
            )
        }

        // Some taggers pad numbers with a space.
        private fun int(k: String): Int? =
            fields[k]?.trim()?.let { v ->
                v.substringBefore('/').trim().toIntOrNull() ?: v.take(4).filter { c -> c.isDigit() }.toIntOrNull()
            }

        // A date can be written many ways round; the year is its four-digit part.
        private fun year(k: String): Int? = fields[k]?.let { YEAR.find(it)?.value?.toInt() }

        fun build(): ParsedTags {
            fun db(k: String) = GainParse.parseDb(fields[k])

            fun text(k: String): String? = fields[k]

            // Opus files carry R128 gain (RFC 7845): 1/256 dB steps towards -23 LUFS,
            // where ReplayGain aims 5 dB louder. ReplayGain tags win when both exist.
            fun r128(k: String): Double? {
                val steps = fields[k]?.trim()?.toIntOrNull() ?: return null
                return steps / R128_STEPS_PER_DB + R128_TO_REPLAYGAIN_DB
            }

            val rating = fields["RATING"]?.trim()?.toIntOrNull()?.let(Ratings::vorbisToStars) ?: 0
            return ParsedTags(
                title = text("TITLE"),
                artist = text("ARTIST"),
                albumArtist = text("ALBUMARTIST") ?: text("ALBUM ARTIST"),
                album = text("ALBUM"),
                trackNumber = int("TRACKNUMBER"),
                discNumber = int("DISCNUMBER"),
                discName = text("DISCNAME")?.trim() ?: text("DISCSUBTITLE")?.trim(),
                year = year("DATE") ?: year("YEAR"),
                genre = text("GENRE"),
                rgTrackGain = db("REPLAYGAIN_TRACK_GAIN") ?: r128("R128_TRACK_GAIN"),
                rgTrackPeak = db("REPLAYGAIN_TRACK_PEAK"),
                rgAlbumGain = db("REPLAYGAIN_ALBUM_GAIN") ?: r128("R128_ALBUM_GAIN"),
                rgAlbumPeak = db("REPLAYGAIN_ALBUM_PEAK"),
                rgReferenceLoudness = db("REPLAYGAIN_REFERENCE_LOUDNESS"),
                ratingStars = rating,
                bandMembers = text(BAND_MEMBERS),
            )
        }
    }
}
