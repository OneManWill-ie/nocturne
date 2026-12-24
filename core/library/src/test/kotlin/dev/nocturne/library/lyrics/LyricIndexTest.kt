package dev.nocturne.library.lyrics

import dev.nocturne.library.tags.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LyricIndexTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun song(
        name: String,
        lyrics: String,
    ): String {
        val file = folder.newFile(name)
        file.writeBytes(Fixtures.flac(listOf("LYRICS" to lyrics)))
        return file.path
    }

    @Test
    fun wordsAreFoundWithTheLineThatShowsThem() {
        val scattered = song("a.flac", "lantern first\nthen the river")
        val together = song("b.flac", "intro\nby the R\u00EDver lantern tonight")
        val other = song("c.flac", "nothing here")
        val index = LyricIndex(File(folder.root, "index"))
        index.refresh(listOf(scattered, together, other))

        val hits = index.find("river lantern")

        assertEquals(listOf(together, scattered), hits.map { it.path })
        assertEquals("by the R\u00EDver lantern tonight", hits.first().line)
        assertTrue(index.find("ri").isEmpty())
    }

    @Test
    fun theIndexIsKeptAndOnlyChangesAreRead() {
        val path = song("a.flac", "copper meadow")
        val store = File(folder.root, "index")
        LyricIndex(store).refresh(listOf(path))

        val reopened = LyricIndex(store)
        reopened.refresh(listOf(path))
        assertEquals(1, reopened.find("copper").size)

        folder.newFile("a.lrc").writeText("[00:01.00]<00:01.00>signal <00:02.00>harbour")
        reopened.refresh(listOf(path))
        assertEquals("signal harbour", reopened.find("harbour").single().line)
        // The words in the tag still count once a file joins them.
        assertEquals("copper meadow", reopened.find("copper").single().line)

        reopened.refresh(emptyList())
        assertTrue(reopened.find("harbour").isEmpty())
    }

    @Test
    fun aPatternFindsTheFirstLineItMatches() {
        val path = song("a.flac", "one lantern\ntwo rivers")
        val index = LyricIndex(File(folder.root, "index"))
        index.refresh(listOf(path, song("b.flac", "nothing here")))

        assertEquals("two rivers", index.matching(Regex("^two \\w+s$")).single().line)
    }

    @Test
    fun stoppingEarlyKeepsWhatWasRead() {
        val paths = listOf(song("a.flac", "thimble one"), song("b.flac", "thimble two"))
        val index = LyricIndex(File(folder.root, "index"))
        var looked = 0
        index.refresh(paths, keepGoing = { looked < 1 }) { looked = it }

        assertEquals(1, index.find("thimble").size)
    }
}
