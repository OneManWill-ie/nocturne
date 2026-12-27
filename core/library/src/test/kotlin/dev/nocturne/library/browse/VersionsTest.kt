package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionsTest {
    private var nextId = 1L

    private fun song(
        album: String,
        folder: String = "/m/$album",
        artist: String = "Testra",
        albumArtist: String? = artist,
    ) = TrackEntity(
        id = nextId++,
        path = "$folder/$nextId.mp3",
        folder = folder,
        title = "t$nextId",
        album = album,
        artist = artist,
        albumArtist = albumArtist,
        sizeBytes = 1,
        lastModifiedMs = 0,
        dateScannedMs = 0,
    )

    private fun read(
        name: String,
        rules: VersionRules = VersionRules(),
    ) = VersionReader(rules).read(name)

    private fun catalog(
        vararg songs: TrackEntity,
        grouping: VersionGrouping? = VersionGrouping(onArtistPages = true, inAlbumsTab = true),
    ) = buildCatalog(songs.toList(), "/m", grouping = grouping)

    private fun shown(catalog: Catalog) = onePerFamily(catalog.albums, catalog.versions).map { it.name }

    @Test
    fun aListedWordInAnyBracketMakesAVersion() {
        for (name in listOf("Erra (Deluxe Edition)", "Erra [deluxe]", "Erra {DELUXE}")) {
            assertEquals("Erra", read(name).base)
        }
        assertEquals("Deluxe Edition", read("Erra (Deluxe Edition)").label)
        assertEquals("2011 Remastered", read("Erra (2011 Remastered)").label)
    }

    @Test
    fun otherBracketsAreLeftInTheName() {
        assertNull(read("Erra (Part Two)").label)
        assertEquals("Erra (Part Two)", read("Erra (Part Two) (Instrumental)").base)
        assertNull(read("Undeluxe (Predeluxe)").label)
        // Nothing would be left to group by.
        assertNull(read("(Instrumental)").label)
    }

    @Test
    fun onlyTheChosenBracketsCount() {
        assertNull(read("Erra [Deluxe]", VersionRules(brackets = "(")).label)
    }

    @Test
    fun aPatternOfTheUsersOwnTakesTheirPlace() {
        val rules = VersionRules(pattern = "- (.*)$")
        assertEquals("Erra", read("Erra - Deluxe", rules).base)
        assertNull(read("Erra (Deluxe)", rules).label)
    }

    @Test
    fun aBrokenPatternGroupsNothing() {
        assertFalse(isUsablePattern("("))
        assertNull(read("Erra (Deluxe)", VersionRules(pattern = "(")).label)
    }

    @Test
    fun theListsOrderSaysWhichShows() {
        val songs = arrayOf(song("Erra (Instrumental)"), song("Erra (Deluxe)"), song("Erra"))
        assertEquals(listOf("Erra"), shown(catalog(*songs)))
        val deluxeFirst = VersionRules(words = listOf("Deluxe", ORIGINAL_VERSION, "Instrumental"))
        assertEquals(listOf("Erra (Deluxe)"), shown(catalog(*songs, grouping = VersionGrouping(deluxeFirst, true))))
    }

    @Test
    fun aVersionWithTwoWordsRanksByTheWorse() {
        val catalog = catalog(song("Erra (Deluxe Instrumental)"), song("Erra (Expanded)"))
        assertEquals(listOf("Erra (Expanded)"), shown(catalog))
    }

    @Test
    fun versionsAreListedBestFirst() {
        val catalog = catalog(song("Erra (Instrumental)"), song("Erra"), song("Erra (Deluxe)"))
        val labels = catalog.versions.values.first().map { it.label }
        assertEquals(listOf("Original", "Deluxe", "Instrumental"), labels)
    }

    @Test
    fun anotherArtistsAlbumOfTheNameIsNoVersion() {
        val catalog = catalog(song("Erra", artist = "One"), song("Erra (Deluxe)", artist = "Two"))
        assertTrue(catalog.versions.isEmpty())
    }

    @Test
    fun twoAlbumsOfTheVerySameNameBothStay() {
        val catalog =
            catalog(
                song("Hits", folder = "/m/a", albumArtist = null),
                song("Hits", folder = "/m/b", albumArtist = null),
                song("Hits (Deluxe)", albumArtist = null),
            )
        assertEquals(listOf("Hits", "Hits"), shown(catalog))
    }

    @Test
    fun artistsCountGroupedVersionsOnce() {
        val songs = arrayOf(song("Erra"), song("Erra (Deluxe)"))
        assertEquals("1 album · 1 song", catalog(*songs).artists.single().detail)
        val listingAll = VersionGrouping(onArtistPages = true, hideSongs = false)
        assertEquals("1 album · 2 songs", catalog(*songs, grouping = listingAll).artists.single().detail)
        assertEquals("2 albums · 2 songs", catalog(*songs, grouping = null).artists.single().detail)
    }

    @Test
    fun aVersionWithNoPreferredOneBesideItKeepsItsSongs() {
        val catalog = catalog(song("Erra"), song("Erra (Deluxe)", artist = "Guest", albumArtist = "Testra"))
        val guest = catalog.artists.single { it.name == "Guest" }
        assertEquals(guest.tracks, preferredVersionsOnly(guest.tracks, catalog.versions))
        assertEquals("1 album · 1 song", guest.detail)
    }
}
