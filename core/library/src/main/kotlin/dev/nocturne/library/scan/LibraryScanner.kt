package dev.nocturne.library.scan

import dev.nocturne.library.LibraryContract
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.library.tags.ParsedTags
import dev.nocturne.library.tags.TagParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.util.stream.Collectors

/**
 * Incremental library scanner: walks supported files under [root],
 * skips unchanged (size + mtime), parses tags (tags win on rating — D4),
 * preserves app-side favorites, and prunes vanished files.
 */
class LibraryScanner(private val parser: TagParser = TagParser) {
    data class ScanReport(
        val filesSeen: Int,
        val filesParsed: Int,
        val filesUnchanged: Int,
        val filesPruned: Int,
        val errors: List<String>,
    )

    private sealed interface Outcome {
        data object Parsed : Outcome

        data object Unchanged : Outcome

        data class Failed(val message: String) : Outcome
    }

    suspend fun scan(
        root: Path,
        store: TrackStore,
        clock: () -> Long = System::currentTimeMillis,
    ): ScanReport =
        withContext(Dispatchers.IO) {
            var parsed = 0
            var unchanged = 0
            val errors = mutableListOf<String>()
            val seenPaths = HashSet<String>()

            for (path in collectFiles(root)) {
                seenPaths.add(path.toString())
                when (val outcome = processFile(path, store, clock)) {
                    Outcome.Parsed -> parsed++
                    Outcome.Unchanged -> unchanged++
                    is Outcome.Failed -> errors.add(outcome.message)
                }
            }

            val pruned = prune(root, store, seenPaths)
            ScanReport(
                filesSeen = seenPaths.size,
                filesParsed = parsed,
                filesUnchanged = unchanged,
                filesPruned = pruned,
                errors = errors,
            )
        }

    private fun collectFiles(root: Path): List<Path> =
        Files.walk(root).use { stream ->
            stream.filter { path -> Files.isRegularFile(path) }
                .filter { path -> supportedExtensions.contains(extensionOf(path)) }
                .collect(Collectors.toList()) // Stream.toList() needs API 34; minSdk is 26
        }

    @Suppress("TooGenericExceptionCaught") // deliberate per-file boundary: one corrupt file never aborts the scan
    private suspend fun processFile(
        path: Path,
        store: TrackStore,
        clock: () -> Long,
    ): Outcome =
        try {
            val attrs = Files.readAttributes(path, BasicFileAttributes::class.java)
            val existing = store.byPath(path.toString())
            if (isUnchanged(existing, attrs)) {
                Outcome.Unchanged
            } else {
                FileTagSource(path).use { source ->
                    val tags = parser.parse(source)
                    store.upsert(trackEntity(path, tags, attrs, existing, clock()))
                }
                Outcome.Parsed
            }
        } catch (e: Exception) {
            Outcome.Failed("${path.fileName}: ${e.message}")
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
            dateScannedMs = nowMs,
        )

    private suspend fun prune(
        root: Path,
        store: TrackStore,
        seenPaths: Set<String>,
    ): Int {
        val rootPrefix = root.toString()
        val vanished =
            store.allPaths()
                .filter { it.startsWith(rootPrefix) && it !in seenPaths }
        if (vanished.isNotEmpty()) {
            store.deleteByPaths(vanished)
        }
        return vanished.size
    }

    private val supportedExtensions: Set<String> by lazy {
        LibraryContract.SUPPORTED_EXTENSIONS
            .split(',')
            .map { it.trim().lowercase() }
            .toSet()
    }

    private fun extensionOf(path: Path): String = path.toString().substringAfterLast('.', "").lowercase()
}
