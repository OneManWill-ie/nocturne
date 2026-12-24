package dev.nocturne.player

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleChoicesTest {
    private val usual = TitleChoices()

    private fun tags(vararg pairs: Pair<String, String>) = pairs.associate { it.first to listOf(it.second) }

    @Test
    fun aTranslationGoesBesideTheTitle() {
        val tags = tags("TITLE" to "夜", "TRANSLATEDTITLE" to "Night")

        assertEquals(Titled("夜", "Night"), titled("夜", tags, usual))
    }

    @Test
    fun aTagNameWithSpacesCounts() {
        // "Translated Title" in the file.
        assertEquals("Night", titled("夜", tags("TRANSLATED_TITLE" to "Night"), usual).aside)
    }

    @Test
    fun noTagOrTheSameWordsShowNothingBeside() {
        assertEquals(Titled("Night", null), titled("Night", emptyMap(), usual))
        assertEquals(Titled("Night", null), titled("Night", tags("TRANSLATEDTITLE" to "night"), usual))
    }

    @Test
    fun switchedOffLeavesTheTitleAlone() {
        val choices = usual.copy(shown = false, title = TitleChoices.ORIGINAL)

        assertEquals(Titled("Night", null), titled("Night", tags("ORIGINALTITLE" to "夜"), choices))
    }

    @Test
    fun theOriginalCanLeadAndFallsBackToTheUsualTitle() {
        val choices = usual.copy(title = TitleChoices.ORIGINAL)
        val tagged = tags("ORIGINALTITLE" to "夜", "TRANSLATEDTITLE" to "Night")

        assertEquals(Titled("夜", "Night"), titled("Yoru", tagged, choices))
        assertEquals(Titled("Yoru", "Night"), titled("Yoru", tags("TRANSLATEDTITLE" to "Night"), choices))
    }

    @Test
    fun otherAlphabetsOnlyLeavesLatinTitlesBe() {
        val choices = usual.copy(showWhen = TitleWhen.OtherAlphabets)
        val tags = tags("TRANSLATEDTITLE" to "Night")

        assertEquals("Night", titled("Ночь", tags, choices).aside)
        assertEquals(null, titled("Nächte 2", tags, choices).aside)
    }

    @Test
    fun aConditionHasToComeToSomething() {
        val choices = usual.copy(onlyIf = "%language=jpn%")
        val english = tags("TRANSLATEDTITLE" to "Night")
        val japanese = english + tags("LANGUAGE" to "jpn")

        assertEquals(null, titled("Yoru", english, choices).aside)
        assertEquals("Night", titled("Yoru", japanese, choices).aside)
    }
}
