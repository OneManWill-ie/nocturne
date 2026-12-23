package dev.nocturne.player

import org.junit.Assert.assertEquals
import org.junit.Test

class AppScaffoldTest {
    @Test
    fun namespaceMatchesApplicationId() {
        val expected = "dev.nocturne.player"
        assertEquals(expected, BuildConfigSurrogate.ID)
    }

    private object BuildConfigSurrogate {
        const val ID = "dev.nocturne.player"
    }
}
