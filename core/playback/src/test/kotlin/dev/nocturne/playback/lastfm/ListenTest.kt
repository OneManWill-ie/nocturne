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

    private val tags = SongTags("Title", "Earth, Wind & Fire;K/DA", "Various", "Album")

    @Test
    fun theFirstOfSeveralArtistsIsSentAndUntaggedSongsAreNot() {
        assertEquals(Listen("Earth, Wind & Fire", "Title", "Album", 0, 0), listenOf(tags))
        assertEquals(null, listenOf(SongTags(title = "Title")))
        assertEquals(null, listenOf(SongTags(title = "", artist = "Artist")))
    }

    @Test
    fun anyTagCanBeSentAsAnyField() {
        val swapped = TagChoice(artist = SongTag.AlbumArtist, title = SongTag.Album, album = SongTag.Title)
        assertEquals(Listen("Various", "Album", "Title", 0, 0), listenOf(tags, swapped))

        val asAlbum = listenOf(tags, TagChoice(album = SongTag.Artist))
        assertEquals("Earth, Wind & Fire, K/DA", asAlbum?.album)
        assertEquals(null, listenOf(tags, TagChoice(album = null))?.album)
    }

    @Test
    fun aMissingChosenTagFallsBackForArtistAndTitleOnly() {
        val bare = SongTags(title = "Title", artist = "Artist")
        val choice = TagChoice(artist = SongTag.AlbumArtist, title = SongTag.Album, album = SongTag.AlbumArtist)

        assertEquals(Listen("Artist", "Title", null, 0, 0), listenOf(bare, choice))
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
        val first = Listen("A\tB", "One", "Al", 1000, 1)
        ScrobbleQueue(store).add(first)
        ScrobbleQueue(store).add(first.copy(title = "Two", album = null))

        val reopened = ScrobbleQueue(store)
        assertEquals(listOf("A B", "A B"), reopened.all().map { it.artist })
        reopened.drop(1)
        assertEquals(listOf("Two"), ScrobbleQueue(store).all().map { it.title })
        assertEquals(null, reopened.all().single().album)
    }
}
