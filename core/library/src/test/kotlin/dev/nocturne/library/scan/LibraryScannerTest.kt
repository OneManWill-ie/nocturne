package dev.nocturne.library.scan

import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.db.arrivedMs
import dev.nocturne.library.tags.OwnWrites
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.time.Instant

class LibraryScannerTest {
    private lateinit var dir: Path
    private val store = InMemoryTrackStore()
    private val scanner = LibraryScanner()

    @Before
    fun setUp() {
        dir = Files.createTempDirectory("nocturne-scan")
    }

    @After
    fun tearDown() {
        dir.toFile().deleteRecursively()
    }

    private fun write(
        name: String,
        bytes: ByteArray,
    ) {
        Files.write(dir.resolve(name), bytes)
    }

    private fun touch(name: String) {
        val file = dir.resolve(name)
        Files.setLastModifiedTime(file, FileTime.from(Instant.now().plusSeconds(60)))
    }

    @Test
    fun firstScanParsesAndStores() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 128))
            write("b.flac", flacFile("Song B"))
            write("c.txt", "not audio".toByteArray())

            val report = scanner.scan(dir, store)

            assertEquals(2, report.filesSeen)
            assertEquals(2, report.filesParsed)
            assertEquals(0, report.filesUnchanged)
            assertEquals(0, report.filesPruned)
            assertTrue(report.errors.isEmpty())
            assertEquals(2, store.count())

            val a = store.byPath(dir.resolve("a.mp3").toString())!!
            assertEquals("Song A", a.title)
            assertEquals(3, a.rating)
            val b = store.byPath(dir.resolve("b.flac").toString())!!
            assertEquals("Song B", b.title)
            assertEquals(4, b.rating)
        }

    @Test
    fun foldersMarkedNoMediaAreLeftOutAndTheirSongsForgotten() =
        runBlocking {
            Files.createDirectories(dir.resolve("kept"))
            Files.createDirectories(dir.resolve("marked/deeper"))
            write("kept/a.mp3", id3File("Song A", rating = 0))
            write("marked/b.mp3", id3File("Song B", rating = 0))
            write("marked/deeper/c.mp3", id3File("Song C", rating = 0))
            scanner.scan(dir, store)
            assertEquals(3, store.count())

            write("marked/.nomedia", ByteArray(0))
            val report = scanner.scan(dir, store)

            assertEquals(1, report.filesSeen)
            assertEquals(1, report.marked)
            assertEquals(2, report.filesPruned)
            assertEquals(1, store.count())
        }

    @Test
    fun aNoMediaFileInTheChosenFolderItselfHidesNothing() =
        runBlocking {
            write(".nomedia", ByteArray(0))
            write("a.mp3", id3File("Song A", rating = 0))

            assertEquals(1, scanner.scan(dir, store).filesSeen)
        }

    @Test
    fun markedFoldersAreReadWhenAskedFor() =
        runBlocking {
            Files.createDirectories(dir.resolve("marked"))
            write("marked/.nomedia", ByteArray(0))
            write("marked/a.mp3", id3File("Song A", rating = 0))

            val report = LibraryScanner(skipMarked = false).scan(dir, store)

            assertEquals(1, report.filesSeen)
            assertEquals(0, report.marked)
        }

    @Test
    fun rescanSkipsUnchangedFiles() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 128))
            scanner.scan(dir, store)

            val report = scanner.scan(dir, store)

            assertEquals(1, report.filesSeen)
            assertEquals(0, report.filesParsed)
            assertEquals(1, report.filesUnchanged)
        }

    @Test
    fun progressCountsFilesAndTheLogSaysHowItWent() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 128))
            write("b.flac", flacFile("Song B"))
            write("notes.txt", "not audio".toByteArray())
            var status = ScanStatus("Music")

            val report = scanner.scan(dir, store, onProgress = { status = status.after(it) })
            status = status.finished(report)

            assertEquals(2, status.total)
            assertEquals(2, status.done)
            assertEquals(1, report.otherFiles)
            assertEquals("Found 2 audio files", status.log[1])
            assertEquals("Done: 2 read, 0 unchanged, 0 removed", status.log.last())
            assertEquals(false, status.troubled)
        }

    @Test
    fun aScanIsNotFinishedWhileLengthsAreStillBeingRead() {
        val read = ScanStatus("Music").copy(done = 5, total = 5)

        val first = read.measuring(1, 3, "a.opus")
        val second = first.measuring(2, 3, "b.opus")

        assertTrue(second.running)
        assertEquals("Reading song lengths", second.doing)
        assertEquals(2, second.done)
        assertEquals(3, second.total)
        assertEquals("b.opus", second.current)
        // Said once, however many files there are.
        assertEquals(read.log + "Reading the length of 3 audio files", second.log)
    }

    @Test
    fun anEmptyScanSaysWhatWasThereInstead() =
        runBlocking {
            write("song.wma", "?".toByteArray())

            val status = ScanStatus("Music").finished(scanner.scan(dir, store))

            assertTrue(status.troubled)
            assertEquals("No audio files found", status.log[1])
            assertTrue(status.log[2].startsWith("Other files there: 1. Nocturne reads mp3, flac"))
        }

    @Test
    fun aFolderThatCannotBeReadLosesNothing() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 128))
            scanner.scan(dir, store)
            val away = Files.move(dir, dir.resolveSibling(dir.fileName.toString() + "-away"))

            val report = scanner.scan(dir, store)
            Files.move(away, dir)

            assertEquals(0, report.filesPruned)
            assertEquals(1, store.count())
        }

    @Test
    fun changedFileReparsesAndTagRatingWins() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 128))
            scanner.scan(dir, store)
            assertEquals(3, store.byPath(dir.resolve("a.mp3").toString())!!.rating)

            write("a.mp3", id3File("Song A", rating = 196))
            touch("a.mp3")
            val report = scanner.scan(dir, store)

            assertEquals(1, report.filesParsed)
            assertEquals(4, store.byPath(dir.resolve("a.mp3").toString())!!.rating)
        }

    @Test
    fun aSongSavedOverFromOutsideArrivesAgain() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 128))
            scanner.scan(dir, store)
            val path = dir.resolve("a.mp3").toString()
            val first = store.byPath(path)!!

            write("a.mp3", id3File("Song A (Deluxe)", rating = 128))
            Files.setLastModifiedTime(dir.resolve("a.mp3"), FileTime.fromMillis(first.lastModifiedMs + 60_000L))
            scanner.scan(dir, store)

            assertEquals(first.lastModifiedMs + 60_000L, store.byPath(path)!!.arrivedMs)
        }

    @Test
    fun savingByNocturneDoesNotMakeASongArriveAgain() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 128))
            scanner.scan(dir, store)
            val file = dir.resolve("a.mp3")
            val first = store.byPath(file.toString())!!

            write("a.mp3", id3File("Song A", rating = 196))
            Files.setLastModifiedTime(file, FileTime.fromMillis(first.lastModifiedMs + 60_000L))
            OwnWrites.note(file)
            scanner.scan(dir, store)
            assertEquals(first.arrivedMs, store.byPath(file.toString())!!.arrivedMs)

            // A later change from outside still counts.
            write("a.mp3", id3File("Song A, retagged", rating = 196))
            Files.setLastModifiedTime(file, FileTime.fromMillis(first.lastModifiedMs + 120_000L))
            scanner.scan(dir, store)
            assertEquals(first.lastModifiedMs + 120_000L, store.byPath(file.toString())!!.arrivedMs)
        }

    @Test
    fun aSongThatKeptItsDateDoesNotMove() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 128))
            scanner.scan(dir, store)
            val file = dir.resolve("a.mp3")
            val first = store.byPath(file.toString())!!

            write("a.mp3", id3File("Song A with a longer name", rating = 128))
            Files.setLastModifiedTime(file, FileTime.fromMillis(first.lastModifiedMs))
            scanner.scan(dir, store)

            assertEquals(first.arrivedMs, store.byPath(file.toString())!!.arrivedMs)
        }

    @Test
    fun aChangedSongKeepsWhenItArrivedIfChangesAreNotCounted() =
        runBlocking {
            val scanner = LibraryScanner(changedCountsAsNew = false)
            write("a.mp3", id3File("Song A", rating = 128))
            scanner.scan(dir, store)
            val path = dir.resolve("a.mp3").toString()
            val first = store.byPath(path)!!
            assertEquals(first.lastModifiedMs, first.arrivedMs)

            repeat(2) { round ->
                write("a.mp3", id3File("Song A", rating = 196))
                Files.setLastModifiedTime(dir.resolve("a.mp3"), FileTime.fromMillis(first.lastModifiedMs + 60_000L * (round + 1)))
                scanner.scan(dir, store)
            }

            val edited = store.byPath(path)!!
            assertTrue(edited.lastModifiedMs > first.lastModifiedMs)
            assertEquals(first.arrivedMs, edited.arrivedMs)
        }

    @Test
    fun rereadingAFileThatHasNotChangedKeepsItsLength() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 0))
            scanner.scan(dir, store)
            val path = store.allPaths().single()
            store.upsert(store.byPath(path)!!.copy(durationMs = 25_000L))

            scanner.scan(dir, store, rereadAll = true)
            assertEquals(25_000L, store.byPath(path)!!.durationMs)

            // A file that has changed is measured afresh.
            write("a.mp3", id3File("Song A, the longer one", rating = 0))
            touch("a.mp3")
            scanner.scan(dir, store)
            assertNull(store.byPath(path)!!.durationMs)
        }

    @Test
    fun rereadKeepsARatingThatOnlyTheAppHas() =
        runBlocking {
            write("a.mp3", id3File("Unrated", rating = 0))
            scanner.scan(dir, store)
            val path = store.allPaths().single()
            store.upsert(store.byPath(path)!!.copy(rating = 3))

            scanner.scan(dir, store, rereadAll = true)

            assertEquals(3, store.byPath(path)!!.rating)
        }

    @Test
    fun vanishedFileIsPruned() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 128))
            write("b.flac", flacFile("Song B"))
            scanner.scan(dir, store)
            assertEquals(2, store.count())

            Files.delete(dir.resolve("b.flac"))
            val report = scanner.scan(dir, store)

            assertEquals(1, report.filesPruned)
            assertEquals(1, store.count())
            assertEquals(null, store.byPath(dir.resolve("b.flac").toString()))
        }

    @Test
    fun filesInABinAreNotPartOfTheLibrary() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 0))
            write("b.mp3", id3File("Song B", rating = 0))
            scanner.scan(dir, store)

            // What deleting from a phone's file app does.
            Files.move(dir.resolve("b.mp3"), dir.resolve(".trashed-1799999999-b.mp3"))
            write(".pending-1799999999-c.mp3", id3File("Half copied", rating = 0))
            for (bin in listOf(".Trash", ".Trash-1000", ".stversions", "\$RECYCLE.BIN")) {
                Files.createDirectories(dir.resolve(bin))
                write("$bin/old.mp3", id3File("Old", rating = 0))
            }
            val report = scanner.scan(dir, store, rereadAll = true)

            assertEquals(1, report.filesSeen)
            assertEquals(1, report.filesPruned)
            assertEquals(1, store.count())
        }

    @Test
    fun whatAMacLeavesBesideAFileIsNotASong() =
        runBlocking {
            write("a.flac", flacFile("Song A"))
            write("._a.flac", "Mac metadata".toByteArray())

            val report = scanner.scan(dir, store)

            assertEquals(1, report.filesSeen)
            assertTrue(report.errors.isEmpty())
            assertEquals(listOf(dir.resolve("a.flac").toString()), store.allPaths())
        }

    @Test
    fun namesThatOnlyStartWithDotsAreStillMusic() =
        runBlocking {
            Files.createDirectories(dir.resolve("...And Justice for All"))
            write("...And Justice for All/...Baby.mp3", id3File("Song A", rating = 0))

            assertEquals(1, scanner.scan(dir, store).filesSeen)
        }

    @Test
    fun aFileListedButGoneWhenReadIsDropped() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 0))
            write("b.mp3", id3File("Song B", rating = 0))
            scanner.scan(dir, store)
            var other: Path? = null

            val report =
                scanner.scan(dir, store, rereadAll = true, onProgress = {
                    // Whichever is read second goes while the first is being dealt with.
                    if (other == null) {
                        other = dir.resolve(if (it.current == "a.mp3") "b.mp3" else "a.mp3")
                        Files.delete(other)
                    }
                })

            assertEquals(1, report.filesPruned)
            assertEquals(1, store.count())
            assertTrue(report.errors.isEmpty())
        }

    @Test
    fun aFolderTakenAwayPartWayThroughLosesNothing() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 0))
            write("b.mp3", id3File("Song B", rating = 0))
            scanner.scan(dir, store)
            val away = dir.resolveSibling(dir.fileName.toString() + "-away")

            val report =
                scanner.scan(dir, store, rereadAll = true, onProgress = {
                    if (Files.exists(dir)) Files.move(dir, away)
                })
            Files.move(away, dir)

            assertEquals(0, report.filesPruned)
            assertEquals(2, store.count())
        }

    @Test
    fun favoriteSurvivesRescan() =
        runBlocking {
            write("a.mp3", id3File("Song A", rating = 128))
            scanner.scan(dir, store)

            val a = store.byPath(dir.resolve("a.mp3").toString())!!
            store.upsert(a.copy(favorite = true))

            scanner.scan(dir, store)

            assertTrue(store.byPath(dir.resolve("a.mp3").toString())!!.favorite)
        }

    // -- fixtures --------------------------------------------------------------

    private fun id3File(
        title: String,
        rating: Int,
    ): ByteArray {
        val tag =
            dev.nocturne.library.tags.Fixtures.Id3.tag(
                listOf(
                    dev.nocturne.library.tags.Fixtures.Id3.textFrame("TIT2", title),
                    dev.nocturne.library.tags.Fixtures.Id3.popmFrame("noone@noone", rating),
                ),
            )
        return tag + "audio-bytes".toByteArray() // ID3 tag followed by fake audio
    }

    private fun flacFile(title: String): ByteArray =
        dev.nocturne.library.tags.Fixtures.flac(
            listOf(
                "TITLE" to title,
                "RATING" to "80",
            ),
        )
}

/** In-memory [TrackStore] for scanner tests. */
private class InMemoryTrackStore : TrackStore {
    private val map = LinkedHashMap<String, TrackEntity>()
    private var nextId = 1L

    override suspend fun byPath(path: String): TrackEntity? = map[path]

    override suspend fun upsert(track: TrackEntity) {
        val existing = map[track.path]
        val withId = if (existing != null) track.copy(id = existing.id) else track.copy(id = nextId++)
        map[track.path] = withId
    }

    override suspend fun allPaths(): List<String> = map.keys.toList()

    override suspend fun deleteByPaths(paths: List<String>) {
        paths.forEach(map::remove)
    }

    override suspend fun count(): Int = map.size

    override suspend fun byPaths(paths: List<String>): List<TrackEntity> = paths.mapNotNull(map::get)

    override suspend fun upsertAll(tracks: List<TrackEntity>) {
        for (track in tracks) upsert(track)
    }
}
