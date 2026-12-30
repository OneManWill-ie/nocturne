package dev.nocturne.player.ui

import dev.nocturne.player.library.sectionLetter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val TRACK = 1000f
private const val PULLED = -100f
private const val BACK = 0f

class ScrubTest {
    private val names =
        listOf("Abba", "Beck", "Cage", "Cake", "Can", "Cell", "Chic", "Clash", "Cure", "Cure B", "Doors", "Eels")
    private val label: RowLabel = { row, letters -> sectionLetter(names[row], letters) }

    private fun list(
        centre: Int,
        place: Float = 0f,
    ) = object : ScrubList {
        override val total = names.size
        override val label = this@ScrubTest.label

        override fun place() = place

        override fun centreRow() = centre
    }

    private fun scrub(
        centre: Int,
        place: Float = 0f,
        mayPull: Boolean = true,
    ) = Scrub(list(centre, place), ScrubSizes(56f, 24f, 24f, 32f, 200f, 48f), mayPull)

    @Test
    fun twoLettersAreOnlyWhatTheListHolds() {
        val run = letterRun(6, names.size, label)!!

        assertEquals(2, run.first)
        assertEquals(listOf("CA", "CA", "CA", "CE", "CH", "CL", "CU", "CU"), run.pairs)
    }

    @Test
    fun aNameWithNoSecondLetterIsMarkedSo() {
        assertEquals("C#", sectionLetter("C.H.", 2))
        assertEquals("C#", sectionLetter("C", 2))
        assertEquals("#", sectionLetter("99 Red", 2))
    }

    @Test
    fun rowsWithNoSecondLetterHaveNoRun() {
        assertNull(letterRun(0, 1) { _, _ -> "#" })
        assertNull(letterRun(0, 1) { _, _ -> "1981" })
        assertNull(letterRun(0, 1) { _, _ -> null })
    }

    @Test
    fun everyRowOfARunCanBeStoppedOnAndASmallPairIsWidened() {
        val run = LetterRun(10, List(40) { "CA" } + "CE" + "CU")

        (10 until 10 + run.pairs.size).forEach { assertEquals(it, run.rowAt(run.placeOf(it))) }
        // CE is one row of 42, but has its half share of a third.
        val width = (0..1000).count { run.pairOf(run.rowAt(it / 1000f)) == "CE" }
        assertEquals(true, width > 100)
    }

    @Test
    fun pullingOutStartsWhereTheViewIsAndMovesNothing() {
        val scrub = scrub(centre = 8)
        // The bubble names a C row; the middle of the view is another, "Cure".
        scrub.move(BACK, TRACK * 0.5f, TRACK)

        val step = scrub.move(PULLED, TRACK * 0.5f, TRACK)

        assertEquals("CU", step.label)
        assertEquals(ScrubTo.Stay, step.to)
    }

    @Test
    fun pulledOutStaysWithinTheLetter() {
        val scrub = scrub(centre = 8)
        scrub.move(BACK, TRACK * 0.5f, TRACK)
        scrub.move(PULLED, TRACK * 0.5f, TRACK)

        val top = scrub.move(PULLED, -TRACK, TRACK)
        val bottom = scrub.move(PULLED, TRACK * 2, TRACK)

        assertEquals("CA" to ScrubTo.Row(2), top.label to top.to)
        assertEquals("CU" to ScrubTo.Row(9), bottom.label to bottom.to)
    }

    @Test
    fun theLetterTheBubbleNamedIsKeptWhereTheMiddleIsAnother() {
        val scrub = scrub(centre = 10)
        scrub.move(BACK, TRACK * 0.5f, TRACK)

        assertEquals("CE", scrub.move(PULLED, TRACK * 0.5f, TRACK).label)
    }

    @Test
    fun comingBackCarriesOnFromThereWithoutAJump() {
        val scrub = scrub(centre = 8, place = 0.7f)
        scrub.move(BACK, TRACK * 0.5f, TRACK)
        scrub.move(PULLED, TRACK * 0.5f, TRACK)

        val back = scrub.move(BACK, TRACK * 0.5f, TRACK)
        val moved = scrub.move(BACK, TRACK * 0.75f, TRACK)
        val end = scrub.move(BACK, TRACK, TRACK)

        assertEquals(ScrubTo.Stay, back.to)
        assertNull(back.run)
        // At the usual speed: a quarter of the track is a quarter of the list.
        assertEquals(0.95f, (moved.to as ScrubTo.Place).at, 0.001f)
        assertEquals(ScrubTo.Place(1f), end.to)
    }

    @Test
    fun switchedOffThePullDoesNothing() {
        val scrub = scrub(centre = 8, mayPull = false)

        val step = scrub.move(PULLED, TRACK * 0.5f, TRACK)

        assertEquals(ScrubTo.Place(0.5f), step.to)
        assertNull(step.run)
    }

    // A letter is a small part of a long list: four rows of 64, C from row 40.
    private val long =
        List(20) { "Abba" } + List(20) { "Beck" } + listOf("Cake", "Can", "Cell", "Chic") + List(20) { "Doors" }

    private val onCan = TRACK * 41.5f / 63

    private fun longScrub(): Scrub {
        val rows =
            object : ScrubList {
                override val total = long.size
                override val label: RowLabel = { row, letters -> sectionLetter(long[row], letters) }

                override fun place() = 0f

                override fun centreRow() = 41
            }
        return Scrub(rows, ScrubSizes(56f, 24f, 24f, 32f, 200f, 48f), true)
    }

    private fun leaning(x: Float): Pair<Scrub, ScrubStep> {
        val scrub = longScrub()
        scrub.move(BACK, onCan, TRACK)
        return scrub to scrub.move(x, onCan, TRACK)
    }

    @Test
    fun theLettersAreaGrowsTheFurtherTheFingerLeans() {
        val lengths =
            listOf(-1f, -20f, -40f, -55f).map { x ->
                val step = leaning(x).second
                assertEquals("C", step.label)
                assertEquals(false, step.pulled)
                assertEquals(ScrubTo.Stay, step.to)
                step.run!!.endInclusive - step.run!!.start
            }

        assertEquals(lengths.sorted(), lengths)
        assertEquals(true, lengths.last() > 2 * lengths.first())
    }

    @Test
    fun aWobbleWhileLeaningDoesNotChangeTheLetter() {
        val straight = longScrub()
        straight.move(BACK, onCan, TRACK)
        assertEquals("B", straight.move(BACK, onCan - 30f, TRACK).label)

        val scrub = leaning(-50f).first

        assertEquals("C", scrub.move(-50f, onCan - 30f, TRACK).label)
    }

    @Test
    fun goingWellPastItWhileLeaningStillChangesLetter() {
        val (scrub, start) = leaning(-20f)
        val top = start.run!!.start

        val step = scrub.move(-20f, top - 1f, TRACK)

        assertEquals("B" to ScrubTo.Row(39), step.label to step.to)
        // And it takes a move back of its own to undo.
        assertEquals("B", scrub.move(-20f, top, TRACK).label)
    }

    @Test
    fun rightOutTakesTheLetterItWasLeaningOn() {
        val (scrub, _) = leaning(-40f)

        val step = scrub.move(PULLED, onCan, TRACK)

        assertEquals(true, step.pulled)
        assertEquals("CA" to ScrubTo.Stay, step.label to step.to)
    }

    @Test
    fun backInTheStripItCarriesOnWithoutAJump() {
        val (scrub, _) = leaning(-40f)

        val back = scrub.move(BACK, onCan, TRACK)

        assertEquals(ScrubTo.Stay, back.to)
        assertNull(back.run)
    }

    @Test
    fun aStretchSqueezedAgainstAnEndStillReachesIt() {
        val stretch = stretchAround(finger = 10f, value = 0.5f, length = 400f, track = 1000f, room = 48f)

        assertEquals(0f, stretch.valueAt(10f - 48f), 0.001f)
        assertEquals(0.5f, stretch.valueAt(10f), 0.001f)
        assertEquals(1f, stretch.valueAt(210f), 0.001f)
    }
}
