package dev.nocturne.playback.lastfm

/** A song as Last.fm is told about it. [startedAt] is in seconds since 1970. */
data class Listen(
    val artist: String,
    val title: String,
    val album: String?,
    val durationMs: Long,
    val startedAt: Long,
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

/** A tag of the song's file that can be sent to Last.fm. */
enum class SongTag(val namesPeople: Boolean = false) {
    Title,
    Artist(namesPeople = true),
    AlbumArtist(namesPeople = true),
    Album,
}

/** What the queue knows of a song's tags. */
data class SongTags(
    val title: String? = null,
    val artist: String? = null,
    val albumArtist: String? = null,
    val album: String? = null,
) {
    operator fun get(tag: SongTag): String? =
        when (tag) {
            SongTag.Title -> title
            SongTag.Artist -> artist
            SongTag.AlbumArtist -> albumArtist
            SongTag.Album -> album
        }?.takeIf { it.isNotBlank() }
}

/** Which tag goes to Last.fm as what. With no [album] tag, no album is sent. */
data class TagChoice(
    val artist: SongTag = SongTag.Artist,
    val title: SongTag = SongTag.Title,
    val album: SongTag? = SongTag.Album,
)

/**
 * A listen made from [tags] as [choice] says, or null when there isn't enough.
 * A song without the chosen artist or title tag falls back to the usual one.
 * Of several artists ("One;Two") the artist is the first; elsewhere all are kept.
 */
fun listenOf(
    tags: SongTags,
    choice: TagChoice = TagChoice(),
): Listen? {
    val artistTag = choice.artist.takeIf { tags[it] != null } ?: SongTag.Artist
    val whole = tags[artistTag]
    val artist = if (artistTag.namesPeople) whole?.substringBefore(';') else whole
    val title = tags.listed(choice.title) ?: tags.listed(SongTag.Title)
    val album = choice.album?.let(tags::listed)
    return if (artist.isNullOrBlank() || title == null) null else Listen(artist.trim(), title, album, 0, 0)
}

private fun SongTags.listed(tag: SongTag): String? {
    val value = get(tag) ?: return null
    return if (tag.namesPeople) value.replace(";", ", ") else value
}

/**
 * Whether a change to the queue has left the song that is on still playing.
 * The same song back at its start has been chosen again.
 */
fun carriesOn(
    sameSong: Boolean,
    queueEdited: Boolean,
    positionMs: Long,
): Boolean = sameSong && queueEdited && positionMs > 0
