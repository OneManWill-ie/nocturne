package dev.nocturne.player.car

import dev.nocturne.library.browse.SortKey
import dev.nocturne.library.browse.SortOrder
import dev.nocturne.library.browse.buildCatalog
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.car.CarEntry
import dev.nocturne.playback.car.CarLibraries
import dev.nocturne.player.library.LibraryPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarTreeTest {
    private fun track(
        id: Long,
        title: String,
        artist: String = "Band",
        album: String = "Record",
    ) = TrackEntity(
        id = id,
        path = "/m/$title$id.flac",
        folder = "/m",
        title = title,
        artist = artist,
        album = album,
        sizeBytes = 0L,
        lastModifiedMs = 0L,
        dateScannedMs = 0L,
    )

    private val few = listOf(track(1, "Alpha"), track(2, "Beta", "Other", "Second"), track(3, "Gamma"))

    private fun tree(
        tracks: List<TrackEntity> = few,
        tabs: List<LibraryPage> = LibraryPage.entries.take(3),
        order: SortOrder = SortOrder(),
    ) = CarTree(buildCatalog(tracks, "/m"), emptyList(), tabs) { order }

    private fun CarTree.open(entry: CarEntry) = children(entry.id)

    private fun CarTree.root() = children(CarLibraries.ROOT)

    private fun titles(entries: List<CarEntry>) = entries.map { it.title }

    @Test
    fun theFirstTabsAreAcrossTheTopAndTheRestUnderMore() {
        val all = listOf(LibraryPage.Albums, LibraryPage.Tracks, LibraryPage.Artists)
        assertEquals(listOf("Albums", "Tracks", "Artists"), titles(tree(tabs = all).root()))

        val many = all + LibraryPage.Genres + LibraryPage.Folders
        val car = tree(tabs = many)
        assertEquals(listOf("Albums", "Tracks", "Artists", "More"), titles(car.root()))
        assertEquals(listOf("Genres", "Folders"), titles(car.open(car.root().last())))
    }

    @Test
    fun aChosenSongPlaysItsWholeListFromThere() {
        val car = tree(tabs = listOf(LibraryPage.Tracks))
        val songs = car.open(car.root().single())
        assertEquals(listOf("Shuffle all", "Alpha", "Beta", "Gamma"), titles(songs))

        val queue = car.queue(songs[2].id)!!
        assertEquals(1, queue.start)
        assertEquals(listOf("Alpha", "Beta", "Gamma"), queue.tracks.map { it.title })
        assertEquals(3, car.queue(songs[0].id)!!.tracks.size)
    }

    @Test
    fun aSongStillPlaysWhenItsListHasChangedSince() {
        val car = tree(tabs = listOf(LibraryPage.Tracks))
        val gamma = car.open(car.root().single()).last()
        val without = tree(few.drop(1), listOf(LibraryPage.Tracks))
        assertEquals("Gamma", without.queue(gamma.id)!!.let { it.tracks[it.start].title })
        assertNull(tree(few.take(2), listOf(LibraryPage.Tracks)).queue(gamma.id))
        assertNull(car.queue("nonsense"))
    }

    @Test
    fun anAlbumOpensToItsSongs() {
        val car = tree(tabs = listOf(LibraryPage.Albums))
        val albums = car.open(car.root().single())
        assertEquals(listOf("Record", "Second"), titles(albums))
        assertTrue(albums.all { it.folder })
        assertEquals(listOf("Shuffle all", "Alpha", "Gamma"), titles(car.open(albums.first())))
    }

    @Test
    fun aLongListByNameIsCutByLetter() {
        val many = (1L..200L).map { track(it, (if (it <= 120) "A" else "B") + it.toString().padStart(3, '0')) }
        val car = tree(many, listOf(LibraryPage.Tracks))
        val top = car.open(car.root().single())
        assertEquals(listOf("Shuffle all", "A", "B"), titles(top))

        val bees = car.open(top[2])
        assertEquals(80, bees.size)
        // Still the whole list, not just the letter.
        val queue = car.queue(bees.first().id)!!
        assertEquals(200, queue.tracks.size)
        assertEquals(120, queue.start)
    }

    @Test
    fun aLongListInAnotherOrderIsCutByPlace() {
        val many = (1L..200L).map { track(it, "Song$it") }
        val car = tree(many, listOf(LibraryPage.Tracks), SortOrder(SortKey.Added))
        assertEquals(listOf("Shuffle all", "1-150", "151-200"), titles(car.open(car.root().single())))
    }

    @Test
    fun spokenNamesPlayThatThingAndOtherWordsTheSongsFound() {
        val car = tree()
        assertEquals(listOf("Beta"), car.spoken("other")!!.tracks.map { it.title })
        assertEquals(listOf("Alpha"), car.spoken("alpha")!!.tracks.map { it.title })
        assertEquals(3, car.spoken("")!!.tracks.size)
        assertNull(car.spoken("zzzz"))
        val found = car.search("gamma").single()
        assertEquals("Gamma", car.queue(found.id)!!.tracks.single().title)
    }
}
