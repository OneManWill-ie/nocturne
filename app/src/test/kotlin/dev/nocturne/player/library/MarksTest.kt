package dev.nocturne.player.library

import org.junit.Assert.assertEquals
import org.junit.Test

class MarksTest {
    private val all = MarkChoices(explicit = true, clean = true, instrumental = true)

    private fun tags(vararg pairs: Pair<String, String>) = pairs.associate { (name, value) -> name to listOf(value) }

    private fun marks(
        vararg pairs: Pair<String, String>,
        title: String = "Song",
        sungNothing: Boolean = false,
        choices: MarkChoices = all,
    ) = marksOf(title, tags(*pairs), sungNothing, choices)

    @Test
    fun oneIsExplicitAndTwoIsClean() {
        assertEquals(listOf(Mark.Explicit), marks("EXPLICIT" to "1"))
        assertEquals(listOf(Mark.Clean), marks("EXPLICIT" to "2"))
        assertEquals(listOf(Mark.Explicit), marks("ITUNESADVISORY" to "1"))
        assertEquals(emptyList<Mark>(), marks("EXPLICIT" to "0"))
        assertEquals(emptyList<Mark>(), marks("COMMENT" to "1"))
    }

    @Test
    fun theTagAndValueCanBeChanged() {
        val mine = all.copy(explicitRule = TagRule("%Parental Advisory%", "yes"))
        assertEquals(listOf(Mark.Explicit), marks("PARENTAL_ADVISORY" to "Yes", choices = mine))
        assertEquals(emptyList<Mark>(), marks("EXPLICIT" to "1", choices = mine))
        // A blank value marks nothing, not everything.
        assertEquals(emptyList<Mark>(), marks("EXPLICIT" to "", choices = all.copy(explicitRule = TagRule("E", ""))))
    }

    @Test
    fun eachMarkIsOnlyShownWhenAskedFor() {
        assertEquals(emptyList<Mark>(), marks("EXPLICIT" to "1", sungNothing = true, choices = MarkChoices()))
    }

    @Test
    fun anInstrumentalIsToldInTheWaysThatAreOn() {
        val one = listOf(Mark.Instrumental)
        assertEquals(one, marks(sungNothing = true))
        assertEquals(one, marks("INSTRUMENTAL" to "1"))
        assertEquals(emptyList<Mark>(), marks(title = "Song (Instrumental)"))
        val byTitle = all.copy(byTitle = true)
        assertEquals(one, marks(title = "Song (Instrumental)", choices = byTitle))
        assertEquals(one, marks(title = "Song [Piano Instrumental]", choices = byTitle))
        assertEquals(one, marks(title = "Song - Instrumental", choices = byTitle))
        assertEquals(emptyList<Mark>(), marks(title = "Instrumental Illness", choices = byTitle))
        assertEquals(emptyList<Mark>(), marks(sungNothing = true, choices = all.copy(byLyrics = false)))
    }

    @Test
    fun aSongCanCarryTwoMarks() {
        assertEquals(listOf(Mark.Explicit, Mark.Instrumental), marks("EXPLICIT" to "1", "INSTRUMENTAL" to "1"))
    }
}
