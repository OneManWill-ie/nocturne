package dev.nocturne.player.library

import dev.nocturne.library.browse.SortKey
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.DetailKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class PageSortTest {
    private fun track(
        id: Long,
        title: String,
        album: String,
        year: Int,
    ) = TrackEntity(
        id = id,
        path = "/m/$id.flac",
        folder = "/m",
        title = title,
        album = album,
        year = year,
        sizeBytes = 0L,
        lastModifiedMs = Calendar.getInstance().apply { set(2026, Calendar.MARCH, 10) }.timeInMillis,
        dateScannedMs = 0L,
    )

    // As a decade's page has them: by year, then album.
    private val songs = listOf(track(1, "Cedar", "Zoo", 1981), track(2, "Ash", "Ant", 1984), track(3, "Birch", "Mud", 1989))

    private fun titles(sort: PageSort) = pageSorted(songs, sort).map { it.title }

    @Test
    fun theOwnOrderIsKeptAndCanBeTurnedRound() {
        assertEquals(listOf("Cedar", "Ash", "Birch"), titles(PageSort()))
        assertEquals(listOf("Birch", "Ash", "Cedar"), titles(PageSort(reversed = true)))
    }

    @Test
    fun otherOrdersSortTheSongs() {
        assertEquals(listOf("Ash", "Birch", "Cedar"), titles(PageSort(SortKey.Name)))
        assertEquals(listOf("Ash", "Birch", "Cedar"), titles(PageSort(SortKey.Album)))
        assertEquals(listOf("Birch", "Ash", "Cedar"), titles(PageSort(SortKey.Year, reversed = true)))
    }

    @Test
    fun theBubbleSaysWhatTheOrderGoesBy() {
        val song = songs.first()
        assertEquals("1981", pageLabel(DetailKind.Decade, PageSort(), song))
        assertEquals("Z", pageLabel(DetailKind.Genre, PageSort(), song))
        assertNull(pageLabel(DetailKind.Folder, PageSort(), song))
        assertNull(pageLabel(DetailKind.Playlist, PageSort(), song))
        assertEquals("C", pageLabel(DetailKind.Playlist, PageSort(SortKey.Name), song))
    }

    @Test
    fun aListOfYearsIsMarkedByTheYearAndDatesByTheMonth() {
        val decade = TrackGroup("1980", "1980s", "", songs)
        assertEquals("1980s", groupLabel(decade, SortKey.Name, numbered = true))
        assertEquals("#", groupLabel(decade, SortKey.Name))
        val before = Locale.getDefault()
        Locale.setDefault(Locale.UK)
        try {
            assertEquals("Mar 26", addedLabel(decade))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun aFolderInsideAnotherIsMarkedByTheOuterOne() {
        assertEquals("B", folderLabel(TrackGroup("/m/Band/Live", "Live", "Band · 3 songs", songs)))
        assertEquals("L", folderLabel(TrackGroup("/m/Live", "Live", "3 songs", songs)))
    }

    @Test
    fun aSortIsKeptAsItWas() {
        for (sort in listOf(PageSort(), PageSort(SortKey.Artist), PageSort(reversed = true))) {
            assertEquals(sort, PageSort.load(sort.save()))
        }
        assertEquals(PageSort(), PageSort.load(null))
    }
}
