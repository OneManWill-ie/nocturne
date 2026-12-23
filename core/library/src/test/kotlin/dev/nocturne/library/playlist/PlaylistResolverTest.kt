package dev.nocturne.library.playlist

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files

class PlaylistResolverTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun track(path: String) =
        TrackEntity(
            id = path.hashCode().toLong(),
            path = path,
            folder = path.substringBeforeLast('/'),
            title = path,
            sizeBytes = 1,
            lastModifiedMs = 0,
            dateScannedMs = 0,
        )

    private val song = "/sdcard/Music/_lossy_opus/artist/album/song.opus"
    private val resolver = PlaylistResolver(listOf(track(song)))
    private val dir = "/sdcard/Music/_playlists"

    private fun resolve(entry: String) = resolver.resolve(entry, dir)?.path

    @Test
    fun relativeAbsoluteAndBackslashPathsResolve() {
        assertEquals(song, resolve("../_lossy_opus/artist/album/song.opus"))
        assertEquals(song, resolve(song))
        assertEquals(song, resolve("..\\_lossy_opus\\artist\\album\\song.opus"))
    }

    @Test
    fun caseExtensionAndLibraryRootMayDiffer() {
        assertEquals(song, resolve("../_lossy_opus/Artist/Album/Song.opus"))
        assertEquals(song, resolve("../_lossy_opus/artist/album/song.flac"))
        assertEquals(song, resolve("../_lossless/artist/album/song.flac"))
    }

    @Test
    fun aDifferentSongDoesNotResolve() {
        assertNull(resolve("../_lossy_opus/artist/album/other.opus"))
        assertNull(resolve("../_lossy_opus/artist/other/song.opus"))
    }

    @Test
    fun playlistFoldersAndTheRootAreEnoughWhenTheyHoldAny() {
        val root = temp.root.toPath()
        listOf("_mobilePlaylists/old/b.m3u8", "a.m3u", "artist/album/stray.m3u").forEach {
            val file = root.resolve(it)
            Files.createDirectories(file.parent)
            Files.write(file, ByteArray(0))
        }
        assertEquals(listOf("a.m3u", "b.m3u8"), PlaylistFiles.find(root).map { it.fileName.toString() })
    }

    @Test
    fun findsPlaylistsSkippingHiddenFolders() {
        val root = temp.root.toPath()
        listOf("lists/b.m3u8", "x/a.M3U", ".trash/c.m3u8", "x/song.opus").forEach {
            val file = root.resolve(it)
            Files.createDirectories(file.parent)
            Files.write(file, ByteArray(0))
        }
        assertEquals(listOf("a.M3U", "b.m3u8"), PlaylistFiles.find(root).map { it.fileName.toString() })
    }

    @Test
    fun loadingKeepsUnmatchedLinesInPlace() {
        val root = temp.root.toPath()
        val file = root.resolve("_playlists/mix.m3u8")
        Files.createDirectories(file.parent)
        Files.write(file, "#EXTM3U\n../a/b/gone.opus\n../a/b/here.opus\n".toByteArray())
        val here = root.resolve("a/b/here.opus").toString()

        val playlist = loadPlaylists(root, listOf(track(here))).single()

        assertEquals("mix", playlist.name)
        assertEquals("1 song · 1 missing", playlist.detail)
        assertEquals(listOf(null, here), playlist.lines!!.map { it.track?.path })
    }

    @Test
    fun oldCodePageFilesStillDecode() {
        assertEquals("ü", PlaylistFiles.decode(byteArrayOf(0xFC.toByte())))
        assertEquals("ü", PlaylistFiles.decode("ü".toByteArray()))
    }
}
