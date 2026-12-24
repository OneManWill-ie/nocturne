package dev.nocturne.playback.lastfm

/** A song as Last.fm is told about it. [startedAt] is in seconds since 1970. */
data class Listen(
    val artist: String,
    val title: String,
    val album: String?,
    val durationMs: Long,
    val startedAt: Long,
    val albumArtist: String? = null,
    /** MusicBrainz's id for the recording. */
    val mbid: String? = null,
)

private const val SHORTEST_MS = 30_000L
private const val ENOUGH_MS = 240_000L

/**
 * Last.fm's rule for what counts: longer than 30 seconds, and heard for half of
 * it or for four minutes.
 */
fun countsAsListen(
    durationMs: Long,
    playedMs: Long,
): Boolean = durationMs > SHORTEST_MS && playedMs >= minOf(durationMs / 2, ENOUGH_MS)

/** How each thing Last.fm is told is written from a song's tags; see [formatTags]. */
data class TagFormats(
    val artist: String = ARTIST,
    val albumArtist: String = "%albumartist%",
    val album: String = "%album%",
    val title: String = TITLE,
    val mbid: String = "%musicbrainz_trackid%",
    /** A song for which this writes anything is not sent. */
    val skip: String = "",
) {
    companion object {
        const val ARTIST = "%artist%"
        const val TITLE = "%title%"
    }
}

/**
 * A listen made from [tags] as [formats] say, or null when the song is to be
 * skipped or has no artist or title. An artist or title format that writes
 * nothing for a song falls back to the usual one. With [firstArtistOnly], the
 * artist and album artist of a song with several are the first of them.
 */
fun listenOf(
    tags: Map<String, List<String>>,
    formats: TagFormats = TagFormats(),
    firstArtistOnly: Boolean = true,
): Listen? {
    fun write(format: String) = formatTags(format) { tags[it].orEmpty() }

    fun people(format: String) =
        formatTags(format) { name ->
            val all = tags[name].orEmpty()
            if (firstArtistOnly && name in PEOPLE) all.take(1) else all
        }
    val artist = people(formats.artist).ifEmpty { people(TagFormats.ARTIST) }
    val title = write(formats.title).ifEmpty { write(TagFormats.TITLE) }
    val skipped = write(formats.skip).isNotEmpty()
    if (skipped || artist.isEmpty() || title.isEmpty()) return null
    return Listen(
        artist = artist,
        title = title,
        album = write(formats.album).ifEmpty { null },
        durationMs = 0,
        startedAt = 0,
        albumArtist = people(formats.albumArtist).ifEmpty { null },
        mbid = write(formats.mbid).substringBefore(", ").ifEmpty { null },
    )
}

private val PEOPLE = setOf("ARTIST", "ALBUMARTIST")

/**
 * Whether a change to the queue has left the song that is on still playing.
 * The same song back at its start has been chosen again.
 */
fun carriesOn(
    sameSong: Boolean,
    queueEdited: Boolean,
    positionMs: Long,
): Boolean = sameSong && queueEdited && positionMs > 0
