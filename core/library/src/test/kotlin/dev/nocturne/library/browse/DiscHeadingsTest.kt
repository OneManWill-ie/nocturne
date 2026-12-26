package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class DiscHeadingsTest {
    private fun song(
        id: Int,
        disc: Int?,
        name: String? = null,
    ) = TrackEntity(
        id = id.toLong(),
        path = "/m/$id.flac",
        folder = "/m",
        title = "$id",
        discNumber = disc,
        discName = name,
        sizeBytes = 1,
        lastModifiedMs = 1,
        dateScannedMs = 1,
    )

    private val album =
        listOf(song(1, 1, "Alpha"), song(2, 1, "Alpha"), song(3, 2, "Omega"), song(4, 2, "Omega"))

    @Test
    fun namesEachDiscWhereItStarts() {
        assertEquals(mapOf(0 to "Alpha", 2 to "Omega"), discHeadings(album, named = true))
    }

    @Test
    fun numbersThemWhenNamesAreSwitchedOffOrMissing() {
        assertEquals(mapOf(0 to "Disc 1", 2 to "Disc 2"), discHeadings(album, named = false))
        assertEquals(mapOf(0 to "Disc 1", 1 to "Disc 2"), discHeadings(listOf(song(1, null), song(2, 2, " ")), true))
    }

    @Test
    fun aNameOnlySomeOfADiscHasIsNotTheDiscs() {
        val tracks = listOf(song(1, 1, "Alpha"), song(2, 2, "Of Matter"), song(3, 2))
        assertEquals(mapOf(0 to "Alpha", 1 to "Disc 2"), discHeadings(tracks, named = true))
    }

    @Test
    fun headsNothingWithOneDisc() {
        assertEquals(emptyMap<Int, String>(), discHeadings(album.take(2), named = true))
    }
}
