package dev.nocturne.library.playlist

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

class PlaylistFoldersTest {
    @get:Rule val folder = TemporaryFolder()

    private val root: Path get() = folder.root.toPath().resolve("Music")

    private fun file(path: String): Path {
        val file = root.resolve(path)
        Files.createDirectories(file.parent)
        return Files.write(file, "#EXTM3U".toByteArray())
    }

    @Test
    fun aPlaylistAScanSawIsShownWhereverItIs() {
        val near = file("_playlists/near.m3u8")
        val far = file("albums/band/far.m3u8")
        val hidden = file(".trash/old.m3u8")

        assertEquals(listOf(near), PlaylistFiles.find(root))
        assertEquals(listOf(far, near), PlaylistFiles.find(root, PlaylistSources(known = listOf(far, hidden))))
    }

    @Test
    fun withFoldersChosenOnlyThoseAreRead() {
        file("_playlists/near.m3u8")
        val chosen = file("mine/chosen.m3u8")
        val saved = file("new/saved.m3u8")

        val sources = PlaylistSources(only = listOf(chosen.parent), also = listOf(saved.parent))

        assertEquals(listOf(chosen, saved), PlaylistFiles.find(root, sources))
    }

    @Test
    fun aNewPlaylistGoesWhereChosenOrWhereTheOthersAre() {
        val music = Paths.get("Music")
        val lists = music.resolve("lists")
        val other = music.resolve("other")
        val together = listOf(lists.resolve("a.m3u8"), lists.resolve("b.m3u8"))

        assertEquals(other, newPlaylistFolder(other, together, music))
        assertEquals(lists, newPlaylistFolder(null, together, music))
        assertEquals(lists, newPlaylistFolder(null, together + other.resolve("c.m3u8"), music))
        assertEquals(music.resolve("_playlists"), newPlaylistFolder(null, emptyList(), music))
    }
}
