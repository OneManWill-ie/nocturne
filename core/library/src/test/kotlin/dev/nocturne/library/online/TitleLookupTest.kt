package dev.nocturne.library.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleLookupTest {
    private val asked = mutableListOf<String>()

    /** Answers by the first key an address holds. */
    private fun web(vararg answers: Pair<String, String>) =
        Web { url ->
            asked.add(url)
            answers.firstOrNull { it.first in url }?.second?.encodeToByteArray()
        }

    private fun recording(
        title: String,
        length: Int,
        vararg pseudo: Pair<String, String>,
    ): String {
        val releases =
            pseudo.joinToString(",") { (id, track) ->
                """{"id":"$id","status":"Pseudo-Release","media":[{"track":[{"title":"$track"}]}]}"""
            }
        return """{"score":99,"title":"$title","length":$length,"releases":[$releases]}"""
    }

    private fun search(vararg recordings: String) = """{"recordings":[${recordings.joinToString(",")}]}"""

    private fun release(
        language: String,
        script: String = "Latn",
    ) = """{"text-representation":{"language":"$language","script":"$script"}}"""

    @Test
    fun tellsTheTranslationFromTheRomanisation() {
        val web =
            web(
                "recording?" to search(recording("夜に駆ける", 1000, "r1" to "Yoru ni Kakeru", "r2" to "Racing")),
                "release/r1" to release("jpn"),
                "release/r2" to release("eng"),
            )

        val found = TitleLookup(web).find(SongQuery("夜に駆ける", "YOASOBI"))

        assertEquals(Translations(translated = "Racing", romanized = "Yoru ni Kakeru"), found)
    }

    @Test
    fun otherSongsAndTitlesInOtherLanguagesAreLeftOut() {
        val web =
            web(
                "recording?" to
                    search(recording("夜に駆ける (live)", 1000, "r1" to "Wrong"), recording("夜", 1000, "r2" to "Yoru")),
                "release/r2" to release("kor", "Hang"),
            )

        assertEquals(Translations(), TitleLookup(web).find(SongQuery("夜", "x")))
        assertTrue(asked.none { "release/r1" in it })
    }

    @Test
    fun theRecordingNearestInLengthComesFirst() {
        val web =
            web(
                "recording?" to
                    search(recording("夜", 9000, "far" to "Far"), recording("夜", 1100, "near" to "Near")),
                "release/" to release("eng"),
            )

        assertEquals("Near", TitleLookup(web).find(SongQuery("夜", "x", durationMs = 1000))?.translated)
    }

    @Test
    fun aRecordingIdIsSearchedForByItself() {
        val web = web("recording?" to search(recording("別の表記", 1, "r" to "Night")), "release/" to release("eng"))

        val found = TitleLookup(web).find(SongQuery("夜", "x", recordingId = "abc"))

        assertEquals("Night", found?.translated)
        assertTrue(encoded("rid:\"abc\"") in asked.first())
    }

    @Test
    fun beingUnableToAskIsNotTheSameAsFindingNothing() {
        assertNull(TitleLookup(web()).find(SongQuery("夜", "x")))
    }

    @Test
    fun quotesInATitleDoNotBreakTheQuery() {
        assertEquals("\"say \\\"yes\\\"\"", quoted("say \"yes\""))
    }
}
