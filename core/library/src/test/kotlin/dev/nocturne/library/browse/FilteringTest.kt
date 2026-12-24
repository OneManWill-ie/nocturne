package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FilteringTest {
    private fun track(
        title: String,
        genre: String? = null,
        year: Int? = null,
        ms: Long? = null,
        album: String? = null,
    ) = TrackEntity(
        path = "/$title",
        folder = "/",
        title = title,
        genre = genre,
        year = year,
        durationMs = ms,
        album = album,
        sizeBytes = 0L,
        lastModifiedMs = 0L,
        dateScannedMs = 0L,
    )

    private val tracks =
        listOf(
            track("a", genre = "Rock;Pop", year = 1984, ms = 210_700L, album = "One"),
            track("b", genre = "jazz", year = 1999, ms = 400_000L, album = "Two"),
            track("c", album = "Two"),
        )

    private fun kept(filter: LibraryFilter) = filterTracks(tracks, filter).joinToString("") { it.title }

    @Test
    fun songsMustMatchEveryBoundAndMissingTagsDoNot() {
        assertEquals("abc", kept(LibraryFilter()))
        assertEquals("ab", kept(LibraryFilter(genres = setOf("pop", "jazz"))))
        assertEquals("a", kept(LibraryFilter(fromYear = 1980, toYear = 1989)))
        assertEquals("b", kept(LibraryFilter(fromYear = 1990)))
        // 3:30.7 is shown as 3:30, so it is at most 3:30.
        assertEquals("a", kept(LibraryFilter(maxMs = 210_000L)))
        assertEquals("b", kept(LibraryFilter(minMs = 211_000L)))
        assertEquals("", kept(LibraryFilter(genres = setOf("pop"), fromYear = 1990)))
    }

    @Test
    fun groupsMatchByAnySongAndTheirWholeLength() {
        val one = TrackGroup("1", "One", "", tracks.take(1))
        val two = TrackGroup("2", "Two", "", tracks.drop(1))
        val groups = listOf(one, two)

        assertEquals(listOf(two), filterGroups(groups, LibraryFilter(genres = setOf("jazz"))))
        assertEquals(listOf(one), filterGroups(groups, LibraryFilter(toYear = 1990)))
        assertEquals(listOf(two), filterGroups(groups, LibraryFilter(minMs = 300_000L)))
        assertEquals(2, filterGroups(groups, LibraryFilter(genres = setOf("jazz"))).single().tracks.size)
    }

    @Test
    fun leavingOutShowsExactlyWhatAskingForHides() {
        assertEquals("bc", kept(LibraryFilter(without = setOf("pop"))))
        assertEquals("bc", kept(LibraryFilter(fromYear = 1980, toYear = 1989, butYears = true)))
        assertEquals("bc", kept(LibraryFilter(maxMs = 210_000L, butLength = true)))
        // Asked for jazz or pop, but no rock.
        assertEquals("b", kept(LibraryFilter(genres = setOf("pop", "jazz"), without = setOf("rock"))))
        // "All but" says nothing until there is a bound.
        assertFalse(LibraryFilter(butYears = true, butLength = true).isOn)
    }

    @Test
    fun oneSongBeingLeftOutLeavesOutItsGroup() {
        val one = TrackGroup("one", "One", "", listOf(tracks[0]))
        val two = TrackGroup("two", "Two", "", listOf(tracks[1], tracks[2]))
        val groups = listOf(one, two)

        assertEquals(listOf(two), filterGroups(groups, LibraryFilter(without = setOf("rock"))))
        assertEquals(listOf(one), filterGroups(groups, LibraryFilter(without = setOf("jazz"))))
        assertEquals(listOf(two), filterGroups(groups, LibraryFilter(toYear = 1990, butYears = true)))
        assertEquals(listOf(one), filterGroups(groups, LibraryFilter(minMs = 300_000L, butLength = true)))
    }

    @Test
    fun aFilterSurvivesBeingKept() {
        val filter =
            LibraryFilter(
                setOf("rock", "drum & bass"),
                fromYear = 1980,
                maxMs = 90_000L,
                without = setOf("jazz"),
                butYears = true,
                butLength = true,
            )

        assertEquals(filter, decodeFilter(filter.encode()))
        assertEquals(LibraryFilter(), decodeFilter(null))
        assertFalse(decodeFilter("").isOn)
    }

    @Test
    fun lengthsAreTypedAsMinutesOrClockTimesWithADotForTheColon() {
        assertEquals(2_700_000L, parseLength("45"))
        assertEquals(210_000L, parseLength("3.30"))
        assertEquals(210_000L, parseLength("3,30"))
        assertEquals(210_000L, parseLength(" 3:30 "))
        assertEquals(3_900_000L, parseLength("1:05:00"))
        val bad = listOf("", "abc", "-1", "2.5", "3:5", "3:75", "3:", "1:00:00:00")
        for (text in bad) assertEquals(text, null, parseLength(text))
        assertEquals("45", typedLength(2_700_000L))
        assertEquals("3:30", typedLength(210_000L))
        assertEquals("65", typedLength(3_900_000L))
    }

    @Test
    fun yearsAndDecadesGroupTheTaggedSongsEarliestFirst() {
        val songs = tracks + track("d", year = 1980) + track("e", year = 0)

        assertEquals(listOf("1980", "1984", "1999"), yearGroups(songs).map { it.name })
        assertEquals(listOf("1980s", "1990s"), decadeGroups(songs).map { it.name })
        assertEquals("da", decadeGroups(songs).first().tracks.joinToString("") { it.title })
        assertEquals("1 album · 2 songs", decadeGroups(songs).first().detail)
    }
}
