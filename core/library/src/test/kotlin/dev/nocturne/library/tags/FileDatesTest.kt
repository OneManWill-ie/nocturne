package dev.nocturne.library.tags

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime

class FileDatesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val old = FileTime.fromMillis(1_000_000_000_000L)

    @After
    fun asShipped() {
        FileDates.keepOld = false
    }

    @Test
    fun savingIntoAFileMovesItsDateOn() {
        val file = song()

        assertTrue(RatingWriter.write(file, 4))

        assertTrue(Files.getLastModifiedTime(file) > old)
    }

    @Test
    fun theOldDateCanBeKept() {
        FileDates.keepOld = true
        val file = song()

        assertTrue(RatingWriter.write(file, 4))

        assertEquals(old, Files.getLastModifiedTime(file))
    }

    private fun song(): Path {
        val file = folder.newFile("a.flac").toPath()
        Files.write(file, Fixtures.flac(listOf("TITLE" to "Song")))
        Files.setLastModifiedTime(file, old)
        return file
    }
}
