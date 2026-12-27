@file:Suppress("MagicNumber") // units

package dev.nocturne.player.info

import java.util.Locale

/** The words and figures of the info and analysis pages. */
object InfoText {
    private const val BYTES_PER_MB = 1_000_000.0
    private const val SECONDS_PER_MINUTE = 60

    fun channels(count: Int): String =
        when (count) {
            1 -> "Mono"
            2 -> "Stereo"
            else -> "$count channels"
        }

    fun megabytes(bytes: Long): String = String.format(Locale.getDefault(), "%.1f MB", bytes / BYTES_PER_MB)

    /** "500 × 500 JPEG, in the file (45 KB)". */
    fun picture(
        width: Int,
        height: Int,
        mimeType: String?,
        bytes: Int,
        where: String,
    ): String {
        val kind = mimeType?.substringAfter('/')?.uppercase()?.let { " $it" }.orEmpty()
        val size = if (width > 0 && height > 0) "$width × $height$kind" else "Unreadable picture"
        return "$size, $where (${(bytes + 1023) / 1024} KB)"
    }

    /** "3:58.4". */
    fun moment(seconds: Double): String {
        val tenths = Math.round(seconds * 10)
        val whole = tenths / 10
        val rest = String.format(Locale.US, "%02d.%d", whole % SECONDS_PER_MINUTE, tenths % 10)
        return "${whole / SECONDS_PER_MINUTE}:$rest"
    }

    fun level(
        db: Double,
        unit: String,
        decimals: Int = 1,
    ): String = String.format(Locale.getDefault(), "%.${decimals}f %s", db, unit).trimEnd()

    /** With its sign, as gains are written. */
    fun gain(db: Double): String = String.format(Locale.getDefault(), "%+.2f dB", db)

    fun pitch(hz: Double): String =
        if (hz < 1000) {
            "${Math.round(hz)} Hz"
        } else {
            String.format(Locale.getDefault(), "%.1f kHz", hz / 1000).replace(".0 ", " ")
        }

    /** Which tag holds the comment: some taggers write DESCRIPTION instead. */
    fun commentTag(tags: Map<String, List<String>>): String = if ("COMMENT" in tags) "COMMENT" else "DESCRIPTION"

    /** The tags not already on the page, ready to list. */
    fun otherTags(tags: Map<String, List<String>>): List<Pair<String, String>> =
        tags.filterKeys { it !in SHOWN && it != commentTag(tags) }
            .map { (name, values) -> name to values.joinToString("; ") }
            .sortedBy { it.first }

    private val SHOWN =
        setOf(
            "TITLE",
            "ARTIST",
            "ALBUM",
            "ALBUMARTIST",
            "TRACKNUMBER",
            "DISCNUMBER",
            "DATE",
            "YEAR",
            "GENRE",
            "COMPOSER",
            "COMMENT",
            "METADATA_BLOCK_PICTURE",
        )
}
