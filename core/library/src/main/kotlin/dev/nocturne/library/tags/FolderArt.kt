package dev.nocturne.library.tags

import java.nio.file.Files
import java.nio.file.Path

/** The picture kept beside the songs, for those with none of their own. */
object FolderArt {
    /** A setting, held here so everything that draws a cover sees it. */
    @Volatile
    var enabled = true

    private const val MOST_BYTES = 20L * 1024 * 1024
    private val PICTURES = setOf("jpg", "jpeg", "png", "webp", "bmp")
    private val NAMES = listOf("cover", "folder", "front")

    /** Windows Media Player's names: AlbumArt_{…}_Large, AlbumArtSmall. */
    private const val WINDOWS = "albumart"

    /**
     * Which of the files in a folder is its cover: only the usual names, so a
     * scanned booklet or a stray photo is never taken for one.
     */
    fun pick(names: List<String>): String? =
        names.mapNotNull { name -> rank(name)?.let { it to name } }
            .minWithOrNull(compareBy({ it.first }, { it.second.lowercase() }))
            ?.second

    private fun rank(name: String): Int? {
        if (name.substringAfterLast('.', "").lowercase() !in PICTURES) return null
        val stem = name.substringBeforeLast('.').lowercase()
        val named = NAMES.indexOf(stem)
        return when {
            named >= 0 -> named
            !stem.startsWith(WINDOWS) -> null
            stem.endsWith("large") -> NAMES.size
            stem.endsWith("small") -> NAMES.size + 2
            else -> NAMES.size + 1
        }
    }

    /** The cover in [song]'s folder; null when there is none, or it can't be read. */
    fun beside(song: Path): ByteArray? {
        val folder = song.parent?.toFile()
        val name = folder?.list()?.let { pick(it.asList()) }
        return name?.let { read(folder.toPath().resolve(it)) }
    }

    private fun read(picture: Path): ByteArray? =
        runCatching {
            if (Files.size(picture) > MOST_BYTES) null else Files.readAllBytes(picture)
        }.getOrNull()
}

/** The cover to show for [song]: its own, or failing that its folder's. */
fun coverData(song: Path): ByteArray? =
    FileTagSource(song).use(ArtExtractor::extract)
        ?: if (FolderArt.enabled) FolderArt.beside(song) else null
