package dev.nocturne.library.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsTest {
    private fun times(lyrics: Lyrics) = lyrics.lines.map { it.timeMs }

    @Test
    fun lineStampsInAnyPrecisionSortAndRepeat() {
        val lyrics = parseLyrics("[ti:Name]\n[00:02.5]two\n[00:01.05]one\n[00:03:250][01:00]again\n[00:04.00]\n")!!

        assertEquals(LyricSync.Lines, lyrics.sync)
        assertEquals(listOf(1050L, 2500L, 3250L, 4000L, 60000L), times(lyrics))
        assertEquals(listOf("one", "two", "again", "", "again"), lyrics.lines.map { it.text })
    }

    @Test
    fun theOffsetTagBringsLyricsForward() {
        assertEquals(listOf(9500L), times(parseLyrics("[offset:+500]\n[00:10.00]a")!!))
        assertEquals(listOf(10500L), times(parseLyrics("[offset:-500]\n[00:10.00]a")!!))
    }

    @Test
    fun wordStampsGiveEachWordItsTime() {
        val line = parseLyrics("[00:10.00] <00:10.00> Some <00:10.50> words <00:11.00>")!!.lines.single()

        assertEquals("Some words", line.text)
        assertEquals(listOf(LyricWord(10000, "Some "), LyricWord(10500, "words ")), line.words)
    }

    @Test
    fun syllablesStayJoinedAndRepeatsShiftTheirWords() {
        val lyrics = parseLyrics("[00:10.00][00:20.00]<00:10.00>Hel<00:10.40>lo")!!

        assertEquals(LyricSync.Words, lyrics.sync)
        assertEquals("Hello", lyrics.lines.last().text)
        assertEquals(listOf(20000L, 20400L), lyrics.lines.last().words.map { it.timeMs })
    }

    @Test
    fun plainTextKeepsItsVersesAndHasNoTimes() {
        val lyrics = parseLyrics("\n[ar:Someone]\nfirst\n\nsecond\n\n")!!

        assertEquals(LyricSync.None, lyrics.sync)
        assertEquals(listOf("first", "", "second"), lyrics.lines.map { it.text })
        assertNull(parseLyrics("[ar:Someone]\n\n"))
    }

    @Test
    fun theCurrentLineAndWordFollowThePosition() {
        val lyrics = parseLyrics("[00:01.00]<00:01.00>a <00:02.00>b\n[00:05.00]c")!!

        assertEquals(-1, lyrics.lineAt(999))
        assertEquals(0, lyrics.lineAt(4999))
        assertEquals(1, lyrics.lineAt(5000))
        assertEquals(1, lyrics.lines[0].wordsSungAt(1500))
        assertEquals(2, lyrics.lines[0].wordsSungAt(2000))
    }

    @Test
    fun delaysMoveLinesAndWordsSeparately() {
        val lyrics = parseLyrics("[00:01.00]<00:01.00>a <00:02.00>b\n[00:05.00]c")!!

        assertEquals(LyricMoment(0, 1), lyrics.momentAt(1500, 0, 0))
        assertEquals(LyricMoment(-1, 0), lyrics.momentAt(1500, 600, 0))
        assertEquals(LyricMoment(1, 0), lyrics.momentAt(4800, -200, 0))
        assertEquals(LyricMoment(0, 2), lyrics.momentAt(1500, 0, -500))
        assertEquals(LyricMoment(0, 0), lyrics.momentAt(1500, 0, 600))
    }

    @Test
    fun aTapLandsOnTheWordOrTheLine() {
        val line = parseLyrics("[00:01.00]<00:01.00>a <00:02.00>b")!!.lines.single()

        assertEquals(2000L, line.seekTarget(line.words[1], 0, 0))
        assertEquals(1700L, line.seekTarget(line.words[1], 500, -300))
        assertEquals(1500L, line.seekTarget(null, 500, -300))
        assertEquals(0L, line.seekTarget(null, -3000, 0))
    }

    @Test
    fun thePreferenceDecidesBetweenTagAndFile() {
        val words = Lyrics(emptyList(), LyricSync.Words)
        val lines = Lyrics(listOf(LyricLine(0, "tag")), LyricSync.Lines)
        val fileLines = Lyrics(listOf(LyricLine(0, "file")), LyricSync.Lines)

        assertEquals(words, chooseLyrics(words, fileLines, LyricPreference.MostDetailed))
        assertEquals(fileLines, chooseLyrics(lines, fileLines, LyricPreference.MostDetailed))
        assertEquals(lines, chooseLyrics(lines, words, LyricPreference.EmbeddedFirst))
        assertEquals(fileLines, chooseLyrics(words, fileLines, LyricPreference.FileFirst))
        assertEquals(words, chooseLyrics(words, null, LyricPreference.FileFirst))
    }

    @Test
    fun aStampAfterTheLastWordEndsTheLine() {
        val lyrics =
            parseLyrics(
                "[00:10.00]<00:10.00>one <00:11.00>two <00:12.00>\n" +
                    "[00:20.00][00:40.00]<00:20.00>again <00:21.50>\n" +
                    "[00:30.00]<00:30.00>no <00:31.00>end\n" +
                    "[00:50.00]a whole line<00:52.00>",
            )!!
        assertEquals(listOf(12_000L, 21_500L, null, 41_500L, 52_000L), lyrics.lines.map { it.endMs })
        assertEquals("one two", lyrics.lines.first().text)
    }

    @Test
    fun aLineSungOutRestsUntilTheNext() {
        val lyrics =
            parseLyrics(
                "[00:10.00]<00:10.00>one <00:12.00>\n" +
                    "[00:20.00]<00:20.00>two <00:24.50>\n" +
                    "[00:25.00]<00:25.00>three <00:26.00>",
            )!!

        fun over(
            at: Long,
            lineDelay: Int = 0,
            wordDelay: Int = 0,
        ) = lyrics.momentAt(at, lineDelay, wordDelay).over
        assertEquals(false, over(11_999))
        assertEquals(true, over(12_000))
        assertEquals(true, over(19_999))
        assertEquals(false, over(20_000))
        // Half a second before the next is a breath, not a pause.
        assertEquals(false, over(24_800))
        // Nothing follows the last one.
        assertEquals(true, over(27_000))
        // The end is timed as the words are.
        assertEquals(false, over(12_200, wordDelay = 500))
        assertEquals(true, over(12_500, wordDelay = 500))
    }
}
