package dev.nocturne.library.playlist

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistChangeTest {
    private val track =
        TrackEntity(
            path = "/m/c.mp3",
            folder = "/m",
            title = "c",
            sizeBytes = 1,
            lastModifiedMs = 0,
            dateScannedMs = 0,
        )
    private val paths = listOf("a.mp3", "b.mp3")
    private val playlist = playlistGroup("/m/_playlists/mix.m3u8", paths.map { PlaylistLine(it, null) })

    @Test
    fun theScreenAndTheFileChangeAlike() {
        val changes =
            listOf(
                PlaylistChange.Move(1, 0),
                PlaylistChange.Remove(0),
                PlaylistChange.RemoveSeveral(setOf(0, 2)),
                PlaylistChange.Append(listOf(PlaylistLine("../c.mp3", track))),
            )
        val document = M3u.parse("#EXTM3U\na.mp3\nb.mp3\n")
        for (change in changes) {
            assertEquals(
                document.changed(change).entries.map { it.path },
                playlist.changed(change).lines!!.map { it.path },
            )
        }
    }

    @Test
    fun countsFollowTheChange() {
        assertEquals("mix", playlist.name)
        assertEquals("0 songs · 2 missing", playlist.detail)
        val added = playlist.changed(PlaylistChange.Append(listOf(PlaylistLine("../c.mp3", track))))
        assertEquals("1 song · 2 missing", added.detail)
        assertEquals(listOf(track), added.tracks)
        assertEquals("1 song · 1 missing", added.changed(PlaylistChange.Remove(0)).detail)
    }

    @Test
    fun favoritesAddOnlyWhatIsNewAndRemoveEveryLineOfASong() {
        val first = track.copy(id = 1)
        val second = track.copy(id = 2, path = "/m/d.mp3")
        val list =
            playlistGroup(
                "/m/favorites.m3u8",
                listOf(PlaylistLine("c.mp3", first), PlaylistLine("gone.mp3", null), PlaylistLine("c.mp3", first)),
            )

        assertEquals(listOf(second), list.lacking(listOf(first, second, second)))
        assertEquals(setOf(0, 2), list.placesOf(setOf(1L)))
        assertEquals(emptySet<Int>(), list.placesOf(setOf(2L)))
    }
}
