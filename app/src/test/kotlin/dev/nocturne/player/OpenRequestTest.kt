package dev.nocturne.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class OpenRequestTest {
    @Test
    fun askingAgainForTheSamePageIsANewRequest() {
        val first = OpenRequest().next(Landing.Queue)
        val again = first.next(Landing.Queue)
        assertEquals(Landing.Queue, again.page)
        assertNotEquals(first, again)
    }

    @Test
    fun goingHomeClosesEveryPage() {
        val navigator = Navigator()
        navigator.open(DetailKind.Settings, "")
        navigator.open(DetailKind.Backup, "")
        navigator.home()
        assertEquals(0, navigator.stack.size)
    }
}
