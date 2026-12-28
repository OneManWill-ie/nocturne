package dev.nocturne.playback.log

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RollingFileTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun rolling(limit: Long) = RollingFile(folder.root.resolve("new.log"), folder.root.resolve("old.log"), limit)

    @Test
    fun keepsLinesInOrder() {
        val log = rolling(1_000)
        log.add("one")
        log.add("two")
        assertEquals("one\ntwo\n", log.text())
    }

    @Test
    fun theOldestGoWhenItFills() {
        val log = rolling(8)
        // Two lines of four bytes fill a file.
        listOf("aaa", "bbb", "ccc", "ddd", "eee").forEach(log::add)
        assertEquals("ccc\nddd\neee\n", log.text())
    }

    @Test
    fun clearingLeavesNothing() {
        val log = rolling(4)
        listOf("aaa", "bbb").forEach(log::add)
        log.clear()
        assertEquals("", log.text())
    }
}
