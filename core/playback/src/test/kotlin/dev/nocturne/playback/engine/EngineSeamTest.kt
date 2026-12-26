package dev.nocturne.playback.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Keeps the engine swappable: nothing outside it may come to lean on the standard one. */
class EngineSeamTest {
    private val main = File("src/main/kotlin/dev/nocturne/playback")
    private val sources = main.walk().filter { it.extension == "kt" }.toList()

    /** Files mentioning any of [marks], outside the standard engine's own folder. */
    private fun outsideMentioning(vararg marks: String) =
        sources
            .map { it.relativeTo(main).invariantSeparatorsPath to it.readText() }
            .filter { (path, text) -> !path.startsWith("engine/standard/") && marks.any(text::contains) }
            .map { it.first }

    @Test
    fun onlyTheStandardEngineUsesExoPlayersOwnParts() {
        assertTrue(sources.isNotEmpty())
        val own = arrayOf("media3.exoplayer", "media3.extractor", "media3.decoder")
        assertEquals(emptyList<String>(), outsideMentioning(*own))
    }

    @Test
    fun onlyTheFactoryNamesTheStandardEngine() {
        assertEquals(listOf("engine/PlayerEngine.kt"), outsideMentioning("engine.standard"))
    }
}
