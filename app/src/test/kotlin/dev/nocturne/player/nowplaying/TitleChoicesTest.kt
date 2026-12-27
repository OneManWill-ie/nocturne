package dev.nocturne.player.nowplaying

import dev.nocturne.library.online.Translations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
        val choices = usual.copy(shown = false, original = usual.original.copy(main = true))

        assertEquals(Titled("Night", null), titled("Night", tags("ORIGINALTITLE" to "夜"), choices))
    }

    private val originalLeads = usual.copy(original = usual.original.copy(main = true))
    private val translationLeads = usual.copy(translated = usual.translated.copy(main = true))

    @Test
    fun aFrenchSongAndAJapaneseOneEachHaveTheOtherWordsBeside() {
        assertEquals(Titled("Nuit", "Night"), titled("Nuit", tags("TRANSLATEDTITLE" to "Night"), usual))
        assertEquals(Titled("Yoru", "夜"), titled("Yoru", tags("ORIGINALTITLE" to "夜"), usual))
    }

    @Test
    fun aTagChosenToLeadSendsTheTitleBeside() {
        assertEquals(Titled("夜", "Yoru"), titled("Yoru", tags("ORIGINALTITLE" to "夜"), originalLeads))
        assertEquals(Titled("Night", "Nuit"), titled("Nuit", tags("TRANSLATEDTITLE" to "Night"), translationLeads))
    }

    @Test
    fun theOtherTagGoesBesideALeadingOneInsteadOfTheTitle() {
        val tagged = tags("ORIGINALTITLE" to "夜", "TRANSLATEDTITLE" to "Night")

        assertEquals(Titled("夜", "Night"), titled("Yoru", tagged, originalLeads))
        assertEquals(Titled("Night", "夜"), titled("Yoru", tagged, translationLeads))
        // Both leading: the original does.
        val both = originalLeads.copy(translated = translationLeads.translated)
        assertEquals(Titled("夜", "Night"), titled("Yoru", tagged, both))
    }

    @Test
    fun bothBesideAreBothShownOnce() {
        val tagged = tags("ORIGINALTITLE" to "夜", "TRANSLATEDTITLE" to "Night")

        assertEquals(Titled("Yoru", "夜 / Night"), titled("Yoru", tagged, usual))
        val same = tags("ORIGINALTITLE" to "Night", "TRANSLATEDTITLE" to "night")
        assertEquals(Titled("Yoru", "Night"), titled("Yoru", same, usual))
    }

    @Test
    fun aTagNotReadIsAsGoodAsAbsent() {
        val choices = usual.copy(original = usual.original.copy(read = false, main = true))

        assertEquals(Titled("Yoru", null), titled("Yoru", tags("ORIGINALTITLE" to "夜"), choices))
    }

    @Test
    fun theTagsCanBeNamedOtherwise() {
        val choices = usual.copy(original = TitleSource("%originalname%", main = true))

        assertEquals(Titled("夜", "Yoru"), titled("Yoru", tags("ORIGINALNAME" to "夜"), choices))
    }

    @Test
    fun choicesSavedTheOldWayAreCarriedOver() {
        assertEquals(usual, carriedOver(null, null))
        assertEquals(originalLeads, carriedOver(TitleChoices.ORIGINAL, TitleChoices.TRANSLATED))
        assertEquals(usual, carriedOver(TitleChoices.TITLE, TitleChoices.ORIGINAL))
        val own = carriedOver("%titlesort%", "%subtitle%")
        assertEquals("%titlesort%", own.title)
        assertEquals("%subtitle%", own.translated.format)
        assertFalse(own.original.read)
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

    @Test
    fun onlySongsNeedingATranslationAreLookedUp() {
        val on = usual.copy(lookUp = true)

        assertTrue(wantsLookup("夜", emptyMap(), on))
        assertFalse(wantsLookup("夜", emptyMap(), usual))
        assertFalse(wantsLookup("Night", emptyMap(), on))
        assertTrue(wantsLookup("Nacht", emptyMap(), on.copy(lookUpLatin = true)))
        assertFalse(wantsLookup("夜", tags("TRANSLATED_TITLE" to "Night"), on))
        assertFalse(wantsLookup("夜", emptyMap(), on.copy(translated = on.translated.copy(read = false))))
    }

    @Test
    fun whatIsFoundFillsInOnlyWhatTheFileLacks() {
        val found = Translations(translated = "Night", romanized = "Yoru")

        assertEquals("Night", titled("夜", withFound(emptyMap(), found, false), usual).aside)
        val tagged = tags("TRANSLATEDTITLE" to "Evening")
        assertEquals("Evening", titled("夜", withFound(tagged, found, false), usual).aside)
    }

    @Test
    fun theRomanisedSpellingStandsInOnlyIfWanted() {
        val found = Translations(romanized = "Yoru")

        assertEquals(null, titled("夜", withFound(emptyMap(), found, false), usual).aside)
        assertEquals("Yoru", titled("夜", withFound(emptyMap(), found, true), usual).aside)
    }
}
