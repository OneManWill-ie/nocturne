package dev.nocturne.library.playlist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path

class PlaylistPathsTest {
    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var storage: Path
    private lateinit var music: Path
    private lateinit var lists: Path
    private lateinit var paths: PlaylistPaths

    @Before
    fun layOut() {
        storage = temp.root.toPath()
        music = storage.resolve("Music")
        lists = Files.createDirectories(music.resolve("_mobileplaylists"))
        song("Music/_lossy_opus/band/album/one.opus")
        song("Music/_lossy/band/album/one.mp3")
        song("Other/elsewhere.mp3")
        paths = PlaylistPaths(lists, music, storage)
    }

    private fun song(at: String) {
        val file = storage.resolve(at)
        Files.createDirectories(file.parent)
        Files.createFile(file)
    }

    private fun full(at: String) = storage.resolve(at).toString().replace('\\', '/')

    private val relative = "../_lossy_opus/band/album/one.opus"

    @Test
    fun theWaysOtherPlayersWriteThePhoneBecomeRelative() {
        val lines =
            listOf(
                "primary/Music/_lossy_opus/band/album/one.opus",
                "/storage/emulated/0/Music/_lossy_opus/band/album/one.opus",
                "/sdcard/Music/_lossy_opus/band/album/one.opus",
                full("Music/_lossy_opus/band/album/one.opus"),
            )

        val done = paths.repathed(lines, PathStyle.Relative)

        assertEquals(lines.associateWith { relative }, done.renamed)
        assertEquals(4, done.changed)
        assertEquals(0, done.unplaced)
    }

    @Test
    fun aFullPathByAnotherNameGoesByThePhonesRealFolderFirst() {
        val meant = storage.resolve("Music/a.mp3")

        for (line in listOf("/sdcard/Music/a.mp3", "/storage/self/primary/Music/a.mp3")) {
            assertEquals(meant, paths.candidates(line).first())
        }
    }

    @Test
    fun aLineAlreadyInTheStyleIsNotCounted() {
        val done = paths.repathed(listOf(relative), PathStyle.Relative)

        assertEquals(Repathed(emptyMap(), 0, 0), done)
    }

    @Test
    fun nothingIsSwappedForALookAlikeOrGuessed() {
        val lines =
            listOf(
                // The Opus and MP3 copies are there, the lossless one is not.
                "primary/Music/_lossless/band/album/one.flac",
                "K:\\flac\\band\\album\\one.flac",
                "http://example.invalid/stream.mp3",
                // There, but outside the music folder.
                "primary/Other/elsewhere.mp3",
            )

        val done = paths.repathed(lines, PathStyle.Relative)

        assertTrue(done.renamed.isEmpty())
        assertEquals(4, done.unplaced)
    }

    @Test
    fun relativeLinesBecomeFullPaths() {
        val done = paths.repathed(listOf("../_lossy/band/album/one.mp3", "primary/Other/elsewhere.mp3"), PathStyle.Absolute)

        assertEquals(
            mapOf(
                "../_lossy/band/album/one.mp3" to full("Music/_lossy/band/album/one.mp3"),
                "primary/Other/elsewhere.mp3" to full("Other/elsewhere.mp3"),
            ),
            done.renamed,
        )
    }

    @Test
    fun convertingTheFileKeepsEverythingButThePaths() {
        val file = lists.resolve("list.m3u8")
        val old = "primary/Music/_lossy_opus/band/album/one.opus"
        val before = "#EXTM3U\r\n#EXT-X-RATING:5\r\n$old\r\n#EXT-X-RATING:0\r\ngone.mp3\r\n"
        Files.write(file, before.toByteArray())
        val lines = listOf(old, "gone.mp3")
        val done = paths.repathed(lines, PathStyle.Relative)

        val edit = PlaylistEditor.edit(file, lines) { it.changed(PlaylistChange.Repath(done.renamed)) }!!

        assertEquals(before.replace(old, relative), String(Files.readAllBytes(file)))
        assertTrue(PlaylistEditor.undo(edit))
        assertEquals(before, String(Files.readAllBytes(file)))
    }
}
