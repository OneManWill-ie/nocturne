package dev.nocturne.library.tags

/**
 * Flat tag view extracted by every container parser (spec-replaygain §1,
 * spec-ratings §2). Rating is normalized to 0-5 stars (0 = unrated).
 * All fields nullable: parsers fill what the container provides.
 */
@Suppress("LongParameterList") // flat tag data — a record, not a design smell
data class ParsedTags(
    val title: String? = null,
    val artist: String? = null,
    val albumArtist: String? = null,
    val album: String? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    /** The disc's own title, as "Part One: Departure". */
    val discName: String? = null,
    val year: Int? = null,
    val genre: String? = null,
    val rgTrackGain: Double? = null,
    val rgTrackPeak: Double? = null,
    val rgAlbumGain: Double? = null,
    val rgAlbumPeak: Double? = null,
    val rgReferenceLoudness: Double? = null,
    val ratingStars: Int = 0,
    /** The raw BANDMEMBERS field, lines and all; see [dev.nocturne.library.browse.parseBandMembers]. */
    val bandMembers: String? = null,
)

/** ReplayGain gain/peak string parsing ("−6.51 dB", "0.978151", etc.). */
object GainParse {
    private val DB_SUFFIX = Regex("""\s*dB\s*$""", RegexOption.IGNORE_CASE)

    fun parseDb(raw: String?): Double? {
        val text = raw?.trim() ?: return null
        val withoutUnit = DB_SUFFIX.replace(text, "").trim()
        return withoutUnit.toDoubleOrNull()
    }

    fun parsePeak(raw: String?): Double? = raw?.trim()?.toDoubleOrNull()
}
