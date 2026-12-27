package dev.nocturne.player.ui

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SelectionTest {
    private val rows =
        (1L..5L).map { id ->
            val track =
                TrackEntity(
                    id = id,
                    path = "/$id",
                    folder = "/",
                    title = "$id",
                    sizeBytes = 0L,
                    lastModifiedMs = 0L,
                    dateScannedMs = 0L,
                )
            Pick("$id", track)
        }

    private fun Selection.titles() = tracks.joinToString("") { it.title }

    @Test
    fun songsComeOutInListOrderHoweverTheyWerePicked() {
        val selection = Selection()
        selection.start(rows, "4")
        selection.toggle("2")

        assertEquals("24", selection.titles())
    }

    @Test
    fun extendingTakesEverythingSinceTheLastRowTouched() {
        val selection = Selection()
        selection.start(rows, "4")
        selection.extendTo("2")
        assertEquals("234", selection.titles())

        selection.extendTo("5")
        assertEquals("2345", selection.titles())
    }

    @Test
    fun unpickingTheLastSongEndsIt() {
        val selection = Selection()
        selection.start(rows, "1")
        selection.toggle("1")

        assertFalse(selection.isActive)
    }

    @Test
    fun selectAllThenClear() {
        val selection = Selection()
        selection.start(rows, "3")
        selection.selectAll()
        assertEquals("12345", selection.titles())

        selection.clear()
        assertEquals("", selection.titles())
    }
}
