package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class FoldersTest {
    private val tracks =
        listOf(
            track("/m/lossy/abba/gold/a"),
            track("/m/lossy/abba/gold/b"),
            track("/m/lossy/abba/c"),
            track("/m/opus/muse/d"),
            track("/m/loose"),
        )
    private val catalog = buildCatalog(tracks, "/m")

    @Test
    fun theTreeStartsAtTheFoldersInTheMusicFolder() {
        val top = foldersIn(catalog.folderTree, "/m/")

        assertEquals(listOf("lossy", "opus"), top.map { it.name })
        assertEquals(listOf("1 folder · 3 songs", "1 folder · 1 song"), top.map { it.detail })
    }

    @Test
    fun aFolderHoldsEverythingBeneathIt() {
        val abba = foldersIn(catalog.folderTree, "/m/lossy").single()

        assertEquals("abba", abba.name)
        assertEquals(listOf("c", "a", "b"), abba.tracks.map { it.title })
        assertEquals(listOf("gold"), foldersIn(catalog.folderTree, abba.key).map { it.name })
        assertEquals(emptyList<TrackGroup>(), foldersIn(catalog.folderTree, "/m/lossy/abba/gold"))
    }

    private fun track(path: String) =
        TrackEntity(
            path = path,
            folder = path.substringBeforeLast('/'),
            title = path.substringAfterLast('/'),
            sizeBytes = 0L,
            lastModifiedMs = 0L,
            dateScannedMs = 0L,
        )
}
