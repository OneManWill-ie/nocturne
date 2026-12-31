package dev.nocturne.player.artists

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class SongSortTest {
    private fun song(
        name: String,
        year: Int? = null,
        length: Long? = null,
        added: Long = 0,
    ) = TrackEntity(
        path = name,
        folder = "",
        title = name,
        year = year,
        durationMs = length,
        sizeBytes = 1,
        lastModifiedMs = added,
        dateScannedMs = 0,
    )

    // As the albums above have them.
    private val songs =
        listOf(
            song("a", year = 2001, length = 300, added = 1),
            song("b", year = 1999, length = 100, added = 3),
            song("c", year = 2005, length = 200, added = 2),
        )

    private fun names(
        order: SongOrder,
        reversed: Boolean = false,
        plays: Map<String, Int> = emptyMap(),
    ) = orderSongs(songs, order, reversed, plays).joinToString("") { it.title }

    @Test
    fun albumOrderIsLeftAlone() {
        assertEquals("abc", names(SongOrder.Albums))
        assertEquals("abc", names(SongOrder.Albums, reversed = true))
    }

    @Test
    fun mostPlayedComesFirstAndLevelSongsKeepAlbumOrder() {
        assertEquals("cab", names(SongOrder.Plays, plays = mapOf("c" to 4)))
        assertEquals("abc", names(SongOrder.Plays))
        assertEquals("abc", names(SongOrder.Plays, reversed = true, plays = mapOf("c" to 4)))
    }

    @Test
    fun byDateAddedYearAndLength() {
        assertEquals("bca", names(SongOrder.Added))
        assertEquals("bac", names(SongOrder.Year))
        assertEquals("cab", names(SongOrder.Year, reversed = true))
        assertEquals("bca", names(SongOrder.Length))
        assertEquals("acb", names(SongOrder.Length, reversed = true))
    }
}
