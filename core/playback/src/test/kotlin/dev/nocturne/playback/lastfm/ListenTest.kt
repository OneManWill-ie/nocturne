package dev.nocturne.playback.lastfm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ListenTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var clock = 0L
    private val heard = mutableListOf<Listen>()
    private val tracker = ListenTracker({ clock }, { 500L }) { heard.add(it) }
    private val song = Listen("Artist", "Title", null, 0, 0)

    private fun playFor(ms: Long) {
        tracker.play()
        clock += ms
        tracker.pause()
    }

    @Test
    fun halfOrFourMinutesCounts() {
        assertFalse(countsAsListen(30_000, 30_000))
        assertFalse(countsAsListen(100_000, 49_999))
        assertTrue(countsAsListen(100_000, 50_000))
        assertTrue(countsAsListen(3_600_000, 240_000))
    }

    @Test
    fun onlyTimeSpentPlayingCountsAndEachSongOnce() {
        tracker.start(song)
        tracker.duration(100_000)
        playFor(30_000)
        clock += 100_000
        assertTrue(heard.isEmpty())

        playFor(30_000)
        playFor(30_000)
        tracker.start(null)

        assertEquals(listOf(song.copy(durationMs = 100_000, startedAt = 500)), heard)
    }

    @Test
    fun aSkippedSongIsNotSentAndTheNextStartsAfresh() {
        tracker.start(song)
        tracker.duration(100_000)
        tracker.play()
        clock += 20_000
        tracker.start(song.copy(title = "Next"))
        tracker.duration(100_000)
        playFor(40_000)

        assertTrue(heard.isEmpty())
    }

    private val tags =
        completed(
            mapOf(
                "TITLE" to listOf("Title"),
                "ARTIST" to listOf("Earth, Wind & Fire", "K/DA"),
                "ALBUMARTIST" to listOf("Various"),
                "ALBUM" to listOf("Album"),
                "DATE" to listOf("1999-04-01"),
                "MUSICBRAINZ_TRACKID" to listOf("id-1"),
                "RATING" to listOf("80"),
            ),
            fileName = "03 Title",
            stars = 4,
            separators = emptySet(),
        )

    private fun written(format: String) = formatTags(format) { tags[it].orEmpty() }

    @Test
    fun theUsualFormatsSendTheUsualTags() {
        val listen = Listen("Earth, Wind & Fire", "Title", "Album", 0, 0, "Various", "id-1")

        assertEquals(listen, listenOf(tags))
        assertEquals(null, listenOf(mapOf("TITLE" to listOf("Title"))))
        assertEquals("Earth, Wind & Fire, K/DA", listenOf(tags, firstArtistOnly = false)?.artist)
    }

    @Test
    fun anyTagCanBeWrittenIntoAnyField() {
        val formats = TagFormats(artist = "%albumartist%", title = "%album% (%year%)", album = "%rating% stars")
        val listen = listenOf(tags, formats)

        assertEquals("Various", listen?.artist)
        assertEquals("Album (1999)", listen?.title)
        assertEquals("4 stars", listen?.album)
        assertEquals("Earth, Wind & Fire, K/DA - 03 Title", written("%Artist% - %filename%"))
    }

    @Test
    fun aBracketedPartNeedsATagToFillIt() {
        assertEquals("Title", written("%title%[ (%composer%)]"))
        assertEquals("Title (Album)", written("%title%[ (%album%)]"))
        assertEquals("a Various", written("[a [%nothing% ]%albumartist%]"))
        assertEquals("[Title", written("[%title%"))
        assertEquals("100% Title %", written("100% %title% %%"))
    }

    @Test
    fun aSongThatTheSkipFormatWritesAnythingForIsNotSent() {
        assertEquals(null, listenOf(tags, TagFormats(skip = "%rating=4%")))
        assertEquals("Title", listenOf(tags, TagFormats(skip = "%rating=1%%podcast%"))?.title)
    }

    @Test
    fun emptyFieldsAreLeftOutButAnArtistAndTitleAreAlwaysFound() {
        val formats = TagFormats(artist = "%composer%", title = "", album = "", albumArtist = "", mbid = "")

        assertEquals(Listen("Earth, Wind & Fire", "Title", null, 0, 0), listenOf(tags, formats))
    }

    @Test
    fun editingTheQueueLeavesTheSongOnButChoosingItAgainDoesNot() {
        assertTrue(carriesOn(sameSong = true, queueEdited = true, positionMs = 5_000))
        assertFalse(carriesOn(sameSong = true, queueEdited = true, positionMs = 0))
        assertFalse(carriesOn(sameSong = true, queueEdited = false, positionMs = 5_000))
        assertFalse(carriesOn(sameSong = false, queueEdited = true, positionMs = 5_000))
    }

    @Test
    fun theQueueOutlastsTheApp() {
        val store = File(folder.root, "scrobbles")
        val first = Listen("A\tB", "One", "Al", 1000, 1, "Aa", "id")
        ScrobbleQueue(store).add(first)
        ScrobbleQueue(store).add(first.copy(title = "Two", album = null))

        val reopened = ScrobbleQueue(store)
        assertEquals(listOf("A B", "A B"), reopened.all().map { it.artist })
        reopened.drop(1)
        assertEquals(listOf("Two"), ScrobbleQueue(store).all().map { it.title })
        assertEquals(null, reopened.all().single().album)
    }

    @Test
    fun listensQueuedByAnEarlierVersionAreStillRead() {
        val store = File(folder.root, "scrobbles")
        store.writeText("A\tOne\tAl\t1000\t1\n")

        assertEquals(listOf(Listen("A", "One", "Al", 1000, 1)), ScrobbleQueue(store).all())
    }
}
