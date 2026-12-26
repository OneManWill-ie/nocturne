package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class PartsTest {
    private fun songs(vararg discs: Int) =
        discs.mapIndexed { n, disc ->
            TrackEntity(
                id = n.toLong(),
                path = "/m/$n.flac",
                folder = "/m",
                title = "$n",
                discNumber = disc,
                sizeBytes = 1,
                lastModifiedMs = 1,
                dateScannedMs = 1,
            )
        }

    private val proxy = PartTag("Of Matter", "Proxy")
    private val resist = PartTag("Of Matter", "Resist")

    @Test
    fun partsThatFollowOneAnotherAreGrouped() {
        val rows = partRows(songs(1, 1, 1), listOf(proxy, resist, null))
        assertEquals(PartRow("Proxy", "Of Matter", last = false), rows[0])
        assertEquals(PartRow("Resist", null, last = true), rows[1])
        assertEquals(2, rows.size)
    }

    @Test
    fun theFirstPartCarriesTheTimeOfThemAll() {
        val timed = songs(1, 1, 1).mapIndexed { n, song -> song.copy(durationMs = (n + 1) * 1000L) }
        val rows = partRows(timed, listOf(proxy, resist, null))
        assertEquals(3000L, rows[0]?.totalMs)
        assertEquals(0L, rows[1]?.totalMs)
    }

    @Test
    fun oneSongAloneOrSplitByAnotherIsLeftAsItIs() {
        assertEquals(emptyMap<Int, PartRow>(), partRows(songs(1, 1), listOf(proxy, null)))
        assertEquals(emptyMap<Int, PartRow>(), partRows(songs(1, 1, 1), listOf(proxy, null, resist)))
    }

    @Test
    fun partsOnDifferentDiscsAreNotOneSong() {
        assertEquals(emptyMap<Int, PartRow>(), partRows(songs(1, 2), listOf(proxy, resist)))
    }

    @Test
    fun twoSongsInARowAreHeadedSeparately() {
        val mind = listOf(PartTag("Of Mind", "Nocturne"), PartTag("Of Mind", "Exile"))
        val rows = partRows(songs(1, 1, 1, 1), listOf(proxy, resist) + mind)
        assertEquals("Of Mind", rows[2]?.heading)
        assertEquals(true, rows[1]?.last)
    }
}
