@file:Suppress("MagicNumber", "ReturnCount") // fixed offsets

package dev.nocturne.library.tags

/** The 128-byte tag at the very end of old MP3s: only read when there is nothing better. */
internal object Id3v1 {
    private const val SIZE = 128

    fun items(src: TagSource): List<Pair<String, String>> {
        if (src.length < SIZE) return emptyList()
        val tag = src.read(src.length - SIZE, SIZE)
        if (String(tag, 0, 3, Charsets.ISO_8859_1) != "TAG") return emptyList()

        fun field(
            at: Int,
            size: Int,
        ): String = String(tag, at, size, Charsets.ISO_8859_1).substringBefore('\u0000').trim()

        // v1.1 keeps the track number in the last byte of the comment, after a zero.
        val track = if (tag[125].toInt() == 0) tag[126].toInt() and 0xFF else 0
        return listOf(
            "TITLE" to field(3, 30),
            "ARTIST" to field(33, 30),
            "ALBUM" to field(63, 30),
            "DATE" to field(93, 4),
            "TRACKNUMBER" to if (track > 0) track.toString() else "",
            "GENRE" to Genres.byNumber(tag[127].toInt() and 0xFF).orEmpty(),
        ).filter { it.second.isNotEmpty() }
    }

    fun parse(src: TagSource): ParsedTags {
        val builder = VorbisComments.Builder()
        items(src).forEach { (key, value) -> builder.apply(key, value) }
        return builder.build()
    }
}
