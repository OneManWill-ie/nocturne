package dev.nocturne.library.online

import dev.nocturne.library.lyrics.LyricSync
import dev.nocturne.library.lyrics.parseLyrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsLookupTest {
    private val song = LyricsQuery("Test Song", "The Band", "First", durationMs = 200_000)

    private fun record(
        title: String = "Test Song",
        artist: String = "The Band",
        album: String = "First",
        seconds: Int = 200,
        rest: String = "\"syncedLyrics\":\"[00:01.00] la\"",
    ) = """{"trackName":"$title","artistName":"$artist","albumName":"$album","duration":$seconds,$rest}"""

    private fun answering(vararg records: String) = Web { records.joinToString(",", "[", "]").toByteArray() }

    private fun found(vararg records: String) = LyricsLookup(answering(*records)).find(song)

    @Test
    fun aRecordOfTheSameSongIsTaken() {
        assertEquals(LyricsAnswer.Found("[00:01.00] la"), found(record(seconds = 201)))
    }

    @Test
    fun everyDifferentSetOfWordsIsOfferedBestFirst() {
        fun words(text: String) = "\"syncedLyrics\":\"[00:01.00] $text\""
        val web =
            answering(
                record(seconds = 207, rest = words("further")),
                record(rest = "\"plainLyrics\":\"plain\""),
                record(rest = words("la")),
                record(album = "Other", rest = words("la  ")),
                record(seconds = 260, rest = words("far off")),
            )
        val texts = LyricsLookup(web).all(song, furtherMs = 10_000)!!.map { it.text }
        assertEquals(listOf("[00:01.00] la", "plain", "[00:01.00] further"), texts)
        assertEquals(2, LyricsLookup(web).all(song)!!.size)
    }

    @Test
    fun anotherVersionOrSongIsNot() {
        assertEquals(LyricsAnswer.None, found(record(seconds = 203)))
        assertEquals(LyricsAnswer.None, found(record(title = "Test Song Live")))
        assertEquals(LyricsAnswer.None, found(record(artist = "Someone Else")))
        assertEquals(LyricsAnswer.None, found())
    }

    @Test
    fun guestsNamedInOneAndNotTheOtherDoNotMatter() {
        assertTrue(found(record(title = "Test Song (feat. A Guest)")) is LyricsAnswer.Found)
        assertTrue(found(record(artist = "The Band & A Guest")) is LyricsAnswer.Found)
    }

    @Test
    fun timedLinesBeatPlainWordsAndPlainWordsBeatNone() {
        val plain = record(rest = "\"plainLyrics\":\"la\"")
        val none = record(rest = "\"instrumental\":true")
        assertEquals(LyricsAnswer.Found("[00:01.00] la"), found(none, plain, record()))
        assertEquals(LyricsAnswer.Found("la"), found(none, plain))
    }

    @Test
    fun amongEqualsTheSongsOwnAlbumWins() {
        val other = record(album = "Hits", rest = "\"plainLyrics\":\"other\"")
        val own = record(seconds = 201, rest = "\"plainLyrics\":\"own\"")
        assertEquals(LyricsAnswer.Found("own"), found(other, own))
    }

    @Test
    fun anInstrumentalIsSaidSo() {
        val answer = found(record(rest = "\"instrumental\":true")) as LyricsAnswer.Found
        assertTrue(parseLyrics(answer.text)!!.instrumental)
    }

    @Test
    fun noAnswerIsNotTheSameAsNoLyrics() {
        assertEquals(LyricsAnswer.Unreachable, LyricsLookup { null }.find(song))
    }

    @Test
    fun aTitleWithGuestsIsAskedAgainWithoutThem() {
        val asked = mutableListOf<String>()
        val web = Web { asked.add(it).let { "[]".toByteArray() } }
        LyricsLookup(web).find(song.copy(title = "Test Song (feat. A Guest)"))
        assertEquals(2, asked.size)
        assertTrue("guest" !in asked.last().lowercase())
    }

    private val timed =
        """
        version: '1.0'
        metadata:
          title: Test Song
        lines:
        - text: it's one two
          start_ms: 1000
          end_ms: 2500
          words:
          - text: 'it''s '
            start_ms: 1000
          - text: "one "
            start_ms: 1500
          - text: two
            start_ms: 62005
        - text: ''
          start_ms: 70000
        """.trimIndent()

    @Test
    fun wordTimesBecomeAnEnhancedLrc() {
        val lyrics = parseLyrics(wordTimedLrc(timed)!!)!!
        assertEquals(LyricSync.Words, lyrics.sync)
        assertEquals("it's one two", lyrics.lines.first().text)
        assertEquals(listOf(1000L, 1500L, 62005L), lyrics.lines.first().words.map { it.timeMs })
        assertEquals(70000L, lyrics.lines.last().timeMs)
    }

    @Test
    fun aFileWithoutWordTimesOrThatCannotBeReadIsLeft() {
        assertNull(wordTimedLrc("version: '1.0'\nlines:\n- text: la\n  start_ms: 1\n"))
        assertNull(wordTimedLrc("lines:\n- text: |\n    la\n  start_ms: 1\n"))
        assertNull(wordTimedLrc("plain: words"))
    }
}
