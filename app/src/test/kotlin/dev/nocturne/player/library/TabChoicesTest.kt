package dev.nocturne.player.library

import org.junit.Assert.assertEquals
import org.junit.Test

class TabChoicesTest {
    private fun shown(
        order: String?,
        hidden: String?,
    ) = arrangeTabs(order, hidden).filter { it.shown }.map { it.page }

    @Test
    fun nothingSavedShowsEveryPageInItsDefaultPlace() {
        assertEquals(LibraryPage.entries - LibraryPage.Years - LibraryPage.Decades, shown(null, null))
    }

    @Test
    fun yearsAndDecadesStayOffUntilTicked() {
        // An arrangement saved before they existed.
        val before = "Favorites,Playlists,Tracks,Albums,Recent,Artists,AlbumArtists,Genres,Folders"
        assertEquals(false, LibraryPage.Years in shown(before, ""))
        // Ticking saves every page by name, so it stays.
        val after = arrangeTabs(null, null).joinToString(",") { it.page.name }
        assertEquals(true, LibraryPage.Years in shown(after, "Decades"))
        assertEquals(false, LibraryPage.Decades in shown(after, "Decades"))
    }

    @Test
    fun savedOrderAndHiddenPagesAreKept() {
        val order = LibraryPage.entries.reversed().joinToString(",") { it.name }
        val pages = shown(order, "Folders,Genres,Years,Decades")

        assertEquals(LibraryPage.AlbumArtists, pages.first())
        assertEquals(LibraryPage.Favorites, pages.last())
    }

    @Test
    fun aPageTheSavedOrderPredatesFollowsItsNeighbour() {
        val order = "Artists,Tracks,Favorites,Playlists,Albums,Recent,Genres,Folders"

        assertEquals(LibraryPage.AlbumArtists, shown(order, null)[1])
    }

    @Test
    fun hidingEverythingShowsEverything() {
        val all = LibraryPage.entries.joinToString(",") { it.name }

        assertEquals(LibraryPage.entries.size, shown(null, all).size)
    }

    @Test
    fun aPageThatJustWentStillHasAKey() {
        val shown = listOf(LibraryPage.Tracks, LibraryPage.Albums)

        assertEquals("Albums", pageKey(shown, 1))
        assertEquals(2, pageKey(shown, 2))
    }
}
