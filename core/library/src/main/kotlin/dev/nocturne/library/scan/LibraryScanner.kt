package dev.nocturne.library.scan

import dev.nocturne.library.LibraryContract
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.db.arrivedMs
import dev.nocturne.library.playlist.PlaylistFiles
import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.library.tags.Mp4Parser
import dev.nocturne.library.tags.OwnWrites
import dev.nocturne.library.tags.ParsedTags
import dev.nocturne.library.tags.TagParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

/**
 * Incremental library scanner (M3: batched + progress-aware): walks supported
 * files under [root], skips unchanged (size + mtime), parses tags (tags win
 * on rating — D4), preserves app-side favorites, prunes vanished files (never
 * ones under a folder it couldn't open: unreadable isn't the same as gone).
 * Files in a bin count as vanished.
 * With [skipMarked], a folder holding a .nomedia file is left out, with all
 * that is in it; the chosen folder itself is read whatever it holds.
 * With [changedCountsAsNew], a song saved over from outside the app arrives
 * again, at the date on its file; without, it keeps the date it first had.
 * Upserts are batched; [onProgress] fires as files are found and then per file.
 */
class LibraryScanner(
    private val parser: TagParser = TagParser,
    private val skipMarked: Boolean = true,
    private val changedCountsAsNew: Boolean = true,
) {
    data class ScanReport(
        val filesSeen: Int,
        val filesParsed: Int,
        val filesUnchanged: Int,
        val filesPruned: Int,
        val errors: List<String>,
        /** Files that aren't audio we read: a clue when nothing is found. */
        val otherFiles: Int = 0,
        /** Folders and files the system wouldn't open. */
        val unreadable: List<String> = emptyList(),
        /** Folders left out for holding a .nomedia file. */
        val marked: Int = 0,
        /** The playlist files passed on the way. */
        val playlists: List<String> = emptyList(),
    )

    data class ScanProgress(
        val filesSeen: Int,
        val filesParsed: Int,
        val filesUnchanged: Int,
        val errors: Int,
        /** Zero while the files are still being found. */
        val total: Int = 0,
        /** The name of the file just dealt with. */
        val current: String = "",
    )

    private sealed interface Outcome {
        data class Parsed(val entity: dev.nocturne.library.db.TrackEntity) : Outcome

        data object Unchanged : Outcome

        /** Listed, but no longer there to be read. */
        data object Gone : Outcome

        data class Failed(val message: String) : Outcome
    }

    suspend fun scan(
        root: Path,
        store: TrackStore,
        clock: () -> Long = System::currentTimeMillis,
        onProgress: (ScanProgress) -> Unit = {},
        rereadAll: Boolean = false,
    ): ScanReport =
        withContext(Dispatchers.IO) {
            val unreadable = ArrayList<Path>()
            var others = 0
            var marked = 0
            val lists = ArrayList<Path>()
            val files =
                collectFiles(root, unreadable, lists, onProgress) { skipped -> if (skipped) marked++ else others++ }
            val existingByPath = store.byPaths(files.map(Path::toString)).associateBy(TrackEntity::path)

            var parsed = 0
            var unchanged = 0
            val errors = mutableListOf<String>()
            val seenPaths = HashSet<String>(files.size * EXPECTED_PATHS_FACTOR)
            val batch = ArrayList<TrackEntity>(BATCH_SIZE)

            for ((index, path) in files.withIndex()) {
                val outcome = processFile(path, existingByPath, clock, rereadAll)
                if (outcome != Outcome.Gone) seenPaths.add(path.toString())
                when (outcome) {
                    is Outcome.Parsed -> {
                        batch.add(outcome.entity)
                        parsed++
                        if (batch.size >= BATCH_SIZE) {
                            flush(store, batch)
                        }
                    }
                    Outcome.Unchanged -> unchanged++
                    is Outcome.Failed -> errors.add(outcome.message)
                    Outcome.Gone -> Unit
                }
                val name = path.fileName.toString()
                onProgress(ScanProgress(index + 1, parsed, unchanged, errors.size, files.size, name))
            }
            flush(store, batch)

            val pruned = prune(root, store, seenPaths, unreadable)
            ScanReport(
                filesSeen = seenPaths.size,
                filesParsed = parsed,
                filesUnchanged = unchanged,
                filesPruned = pruned,
                errors = errors,
                otherFiles = others,
                unreadable = unreadable.map(Path::toString),
                marked = marked,
                playlists = lists.map(Path::toString),
            )
        }

    private fun collectFiles(
        root: Path,
        unreadable: MutableList<Path>,
        lists: MutableList<Path>,
        onProgress: (ScanProgress) -> Unit,
        // Told of each thing passed over: true for a folder, false for another kind of file.
        onPassed: (marked: Boolean) -> Unit,
    ): List<Path> {
        val files = ArrayList<Path>()
        Files.walkFileTree(
            root,
            object : SimpleFileVisitor<Path>() {
                override fun visitFile(
                    file: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult {
                    if (isThrownAwayFile(file.fileName.toString())) return FileVisitResult.CONTINUE
                    if (attrs.isRegularFile && extensionOf(file) in supportedExtensions && !isVideo(file)) {
                        files.add(file)
                        if (files.size % FOUND_STEP == 0) onProgress(ScanProgress(files.size, 0, 0, 0))
                    } else if (attrs.isRegularFile) {
                        if (PlaylistFiles.isPlaylist(file)) lists.add(file)
                        onPassed(false)
                    }
                    return FileVisitResult.CONTINUE
                }

                override fun preVisitDirectory(
                    dir: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult {
                    // The chosen folder itself is read whatever it is called.
                    if (dir != root && isThrownAwayFolder(dir.fileName.toString())) return FileVisitResult.SKIP_SUBTREE
                    val left = skipMarked && dir != root && Files.exists(dir.resolve(NO_MEDIA))
                    if (left) onPassed(true)
                    return if (left) FileVisitResult.SKIP_SUBTREE else FileVisitResult.CONTINUE
                }

                // A folder the app may not open is skipped, not the end of the scan.
                override fun visitFileFailed(
                    file: Path,
                    exc: IOException,
                ): FileVisitResult {
                    // Listed but gone when looked at: nothing was kept from us.
                    if (file == root || exc !is NoSuchFileException) unreadable.add(file)
                    return FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(
                    dir: Path,
                    exc: IOException?,
                ): FileVisitResult {
                    if (exc != null) unreadable.add(dir)
                    return FileVisitResult.CONTINUE
                }
            },
        )
        return files
    }

    @Suppress("TooGenericExceptionCaught") // deliberate per-file boundary: one corrupt file never aborts the scan
    private suspend fun processFile(
        path: Path,
        existingByPath: Map<String, TrackEntity>,
        clock: () -> Long,
        rereadAll: Boolean,
    ): Outcome =
        try {
            val attrs = Files.readAttributes(path, BasicFileAttributes::class.java)
            val existing = existingByPath[path.toString()]
            if (!rereadAll && isUnchanged(existing, attrs)) {
                Outcome.Unchanged
            } else {
                FileTagSource(path).use { source ->
                    val entity = trackEntity(path, parser.parse(source), attrs, existing, clock())
                    Outcome.Parsed(keepAppRating(entity, existing, attrs))
                }
            }
        } catch (e: Exception) {
            // Android can go on listing a file that isn't there any more.
            val gone = Files.notExists(path) || "ENOENT" in e.message.orEmpty()
            if (gone) Outcome.Gone else Outcome.Failed("${path.fileName}: ${e.message}")
        }

    /**
     * A file that hasn't changed and carries no rating, but has one in the
     * library, was rated without permission to write to it: keep that.
     */
    private fun keepAppRating(
        entity: TrackEntity,
        existing: TrackEntity?,
        attrs: BasicFileAttributes,
    ): TrackEntity =
        if (entity.rating == 0 && existing != null && isUnchanged(existing, attrs)) {
            entity.copy(rating = existing.rating)
        } else {
            entity
        }

    private suspend fun flush(
        store: TrackStore,
        batch: MutableList<TrackEntity>,
    ) {
        if (batch.isNotEmpty()) {
            store.upsertAll(batch)
            batch.clear()
        }
    }

    private fun isUnchanged(
        existing: TrackEntity?,
        attrs: BasicFileAttributes,
    ): Boolean =
        existing != null &&
            existing.sizeBytes == attrs.size() &&
            existing.lastModifiedMs == attrs.lastModifiedTime().toMillis()

    private fun trackEntity(
        path: Path,
        tags: ParsedTags,
        attrs: BasicFileAttributes,
        existing: TrackEntity?,
        nowMs: Long,
    ): TrackEntity =
        TrackEntity(
            path = path.toString(),
            folder = path.parent?.toString().orEmpty(),
            title = tags.title ?: path.fileName.toString(),
            artist = tags.artist,
            albumArtist = tags.albumArtist,
            album = tags.album,
            trackNumber = tags.trackNumber,
            discNumber = tags.discNumber,
            discName = tags.discName,
            bandMembers = tags.bandMembers,
            year = tags.year,
            genre = tags.genre,
            sizeBytes = attrs.size(),
            lastModifiedMs = attrs.lastModifiedTime().toMillis(),
            rgTrackGain = tags.rgTrackGain,
            rgTrackPeak = tags.rgTrackPeak,
            rgAlbumGain = tags.rgAlbumGain,
            rgAlbumPeak = tags.rgAlbumPeak,
            rating = tags.ratingStars,
            favorite = existing?.favorite ?: false,
            // Lengths are measured apart from the tags, and slowly: the same file is still as long.
            durationMs = existing?.takeIf { isUnchanged(it, attrs) }?.durationMs,
            dateScannedMs = nowMs,
            addedMs = existing?.takeUnless { changedCountsAsNew && savedOverOutside(it, attrs) }?.arrivedMs,
        )

    private suspend fun prune(
        root: Path,
        store: TrackStore,
        seenPaths: Set<String>,
        unreadable: List<Path>,
    ): Int {
        // A card taken out part way through takes the folder with it: that isn't a deletion.
        if (!Files.isDirectory(root)) return 0
        val rootPrefix = root.toString()
        val vanished =
            store.allPaths()
                .filter { it.startsWith(rootPrefix) && it !in seenPaths }
                .filterNot { path -> unreadable.any { Paths.get(path).startsWith(it) } }
        if (vanished.isNotEmpty()) {
            store.deleteByPaths(vanished)
        }
        return vanished.size
    }

    /** An mp4 may be a film; the other extensions say they are sound. */
    private fun isVideo(path: Path): Boolean =
        extensionOf(path) == "mp4" && runCatching { FileTagSource(path).use(Mp4Parser::hasVideo) }.getOrDefault(false)

    private val supportedExtensions: Set<String> by lazy {
        LibraryContract.SUPPORTED_EXTENSIONS
            .split(',')
            .map { it.trim().lowercase() }
            .toSet()
    }

    private fun extensionOf(path: Path): String = path.toString().substringAfterLast('.', "").lowercase()

    private companion object {
        const val NO_MEDIA = ".nomedia"
        const val BATCH_SIZE = 200
        const val FOUND_STEP = 100
        const val EXPECTED_PATHS_FACTOR = 2
    }
}

/** Whether the file has been saved since it was last read, and not by Nocturne. */
private fun savedOverOutside(
    existing: TrackEntity,
    attrs: BasicFileAttributes,
): Boolean {
    val modified = attrs.lastModifiedTime().toMillis()
    return modified > existing.lastModifiedMs && !OwnWrites.made(existing.path, modified)
}
