package dev.nocturne.playback.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetStateTest {
    @Test
    fun severalArtistsReadAsAList() {
        val state = widgetState("Title", "A;B ; C", true, "/x.flac")

        assertEquals(WidgetState("Title", "A, B, C", true, "/x.flac"), state)
    }

    @Test
    fun thePlaceInTheQueueCountsFromOne() {
        assertEquals("5/8", queuePlace(4, 8))
        assertEquals(null, queuePlace(0, 0))
    }

    @Test
    fun missingNamesAreSaidSo() {
        assertEquals("Unknown artist", widgetState("Title", null, false, null).artist)
        assertEquals(WidgetState(), widgetState(null, "Artist", true, "/x.flac"))
    }

    @Test
    fun theSmallCoverHasNoButtonUnlessOneWasChosen() {
        assertEquals(SmallButton.None, WidgetLook().small.button)
        assertEquals(SmallButton.None, smallButtonNamed(null))
        assertEquals(SmallButton.Middle, smallButtonNamed("Middle"))
    }

    @Test
    fun aSquareSitsInTheMiddleOfTheWidget() {
        assertEquals(0 to 60, squareMargins(200, 320))
        assertEquals(40 to 0, squareMargins(280, 200))
    }
}
