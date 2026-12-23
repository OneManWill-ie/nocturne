package dev.nocturne.state

import org.junit.Assert.assertEquals
import org.junit.Test

class StateContractTest {
    @Test
    fun consumersAreUiWidgetsNotification() {
        val expected = listOf("ui", "widgets", "notification")
        assertEquals(expected, StateContract.CONSUMERS)
    }
}
