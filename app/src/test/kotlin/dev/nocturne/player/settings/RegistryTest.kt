package dev.nocturne.player.settings

import dev.nocturne.player.artists.ArtistLayout
import dev.nocturne.player.settings.places.CoverAtTop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RegistryTest {
    private val titles = allSettings.flatMap { section -> section.entries.map { it.title } }

    @Test
    fun `no two settings share a name`() {
        assertEquals(emptyList<String>(), titles.groupBy { it }.filter { it.value.size > 1 }.keys.toList())
    }

    @Test
    fun `every place has something in it`() {
        assertEquals(Place.entries.toSet(), allSettings.map { it.place }.toSet())
    }

    @Test
    fun `no name has the bar that splits a place from a line`() {
        assertTrue(titles.none { '|' in it })
    }

    @Test
    fun `search finds by name before what else mentions it`() {
        val found = findSettings("logo").map { it.entry.title }
        assertTrue("Logo size" in found)
        assertTrue("Swipe between logos" in found)
        val named = found.takeWhile { "logo" in it.lowercase() }
        assertTrue(found.drop(named.size).none { "logo" in it.lowercase() })
    }

    @Test
    fun `search wants every word, in any order, from the name or the way to it`() {
        val found = findSettings("page artist albums").map { it.entry.title }
        assertTrue("Albums in a row" in found)
        assertTrue("Fade out" !in found)
        assertTrue(findSettings("sleep fade").any { it.entry.title == "Fade out" })
    }

    @Test
    fun `every setting a Customise sheet asks for exists`() {
        for (screen in Customise.entries) {
            assertEquals(screen.lines, screen.entries().map { it.title })
        }
    }

    @Test
    fun `an empty search finds nothing`() {
        assertEquals(0, findSettings("  ").size)
        assertEquals(0, findSettings("zzzz").size)
    }

    @Test
    fun `the cover at the top is one choice over two settings`() {
        for (choice in CoverAtTop.entries) {
            assertEquals(choice, CoverAtTop.of(choice.applied(ArtistLayout())))
        }
        assertEquals(CoverAtTop.Always, CoverAtTop.of(ArtistLayout()))
    }
}
