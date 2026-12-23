package dev.nocturne.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueModelContractTest {
    @Test
    fun modelIsSingleList() {
        val expected = "single-list-current-index"
        assertEquals(expected, QueueModelContract.MODEL)
    }
}
