package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BandsTest {
    private var nextId = 1L

    private fun track(
        title: String,
        artist: String,
        albumArtist: String? = null,
        album: String? = null,
        year: Int? = null,
        members: String? = null,
        modified: Long = 0,
    ) = TrackEntity(
        id = nextId++,
        path = "/music/$title.opus",
        folder = "/music",
        title = title,
        artist = artist,
        albumArtist = albumArtist,
        album = album,
        year = year,
        sizeBytes = 1,
        lastModifiedMs = modified,
        dateScannedMs = 0,
        bandMembers = members,
    )

    private val tag =
        """
        Jane Doe|lead vocals|2014–present
        John Smith|drums|2014–2016, 2018–present
        John Smith|backing vocals|2018–present
        Sam Lee|bass|2014-2018
        """.trimIndent()

    private fun library(members: String? = tag) =
        listOf(
            track("Early", "The Band", "The Band", "First", 2015, members),
            track("Gap", "The Band", "The Band", "Middle", 2017, members),
            track("Late", "The Band", "The Band", "Last", 2020, members),
            track("Undated", "The Band", "The Band", "Lost", null, members),
            // A collaboration that only names the group among the artists.
            track("Together", "Other Lot;The Band", "Other Lot", "Split", 2014),
            track("Solo", "John Smith", "John Smith", "Alone", 2019),
            track("Guest", "Someone;Sam Lee", "Someone", "Theirs", 2021),
        )

    private fun catalog(
        tracks: List<TrackEntity>,
        asArtists: Boolean = true,
    ) = buildCatalog(tracks, "/music", bandInfo = BandInfo(membersAsArtists = asArtists))

    @Test
    fun everyFormOfDateIsRead() {
        fun stints(dates: String) = parseBandMembers("A|drums|$dates").single().stints
        assertEquals(listOf(Stint(2014, 2014)), stints("2014"))
        assertEquals(listOf(Stint(2014, 0)), stints("2014–present"))
        assertEquals(listOf(Stint(2014, 0)), stints("2014 - Present"))
        assertEquals(listOf(Stint(2014, 0)), stints("2014–"))
        assertEquals(listOf(Stint(2014, 2016)), stints("2014-2016"))
        assertEquals(listOf(Stint(2014, 2016)), stints("2014—2016"))
        assertEquals(listOf(Stint(2014, 2016), Stint(2018, 0)), stints("2014–2016, 2018–present"))
        assertEquals("2014, 2016–present", parseBandMembers("A|2014,2016–").single().years)
    }

    @Test
    fun twoPartsHaveNoInstrumentAndBadLinesAreLeftOut() {
        val lines =
            parseBandMembers("  Jane Doe | 2014 \r\nnobody\n|drums|2014\nA|drums|soon\n\nB | bass | 2010–2012 ")
        assertEquals(listOf("Jane Doe", "B"), lines.map { it.name })
        assertNull(lines.first().instrument)
        assertEquals("bass", lines.last().instrument)
        assertTrue(parseBandMembers("just words").isEmpty())
    }

    @Test
    fun aPersonsLinesAreOneMemberAndSingersComeFirst() {
        val band = bandsIn(library("Kit|drums|2014\nBo|guitar|2014\n$tag")).byBand.getValue("the band")
        assertEquals(listOf("Jane Doe", "John Smith", "Bo", "Sam Lee", "Kit"), band.members.map { it.name })
        assertEquals(2, band.members[1].roles.size)
    }

    @Test
    fun aMemberIsInTheYearsOfAnyStintBothEndsCounted() {
        val john = bandsIn(library()).byBand.getValue("the band").members.first { it.name == "John Smith" }
        assertTrue(john.wasIn(2016))
        assertFalse(john.wasIn(2017))
        assertTrue(john.wasIn(2030))
        assertTrue(john.wasIn(null))
    }

    @Test
    fun aStoppedBandEndedWithThoseWhoStayedLongest() {
        val band = bandsIn(library("A|2000–2004\nB|2000–2008\nC|2005–2008")).byBand.getValue("the band")
        assertEquals(listOf("B", "C"), lastLineUp(band).map { it.name })
    }

    @Test
    fun theMostRecentlyChangedFilesListIsUsedWhole() {
        val tracks =
            listOf(
                track("Old", "The Band", album = "One", members = "A|2001\nB|2001", modified = 1),
                track("New", "The Band", album = "Two", members = "C|2002", modified = 9),
                // Nothing that reads, so it doesn't count however new.
                track("Newest", "The Band", album = "Three", members = "not a list", modified = 20),
            )
        assertEquals(listOf("C"), bandsIn(tracks).byBand.getValue("the band").members.map { it.name })
    }

    @Test
    fun theTagBelongsToTheFirstAlbumArtist() {
        val bands = bandsIn(listOf(track("Split", "X", "The Band;Other Lot", members = tag)))
        assertEquals(setOf("the band"), bands.byBand.keys)
    }

    @Test
    fun membersGetTheGroupsSongsFromTheirYears() {
        val catalog = catalog(library())
        val library = catalog.bands!!

        fun with(person: String) = library.songsWith(library.bands.byPerson.getValue(person).single()).map { it.title }
        assertEquals(listOf("Together", "Early", "Late"), with("john smith"))
        assertEquals(listOf("Together", "Early", "Gap"), with("sam lee"))
    }

    @Test
    fun membersListTheGroupsOwnAlbumsFromTheirYears() {
        val library = catalog(library()).bands!!

        fun albums(person: String) = library.albumsWith(library.bands.byPerson.getValue(person).single()).map { it.name }

        // "Split" has one of the group's songs on it, but it is another act's album.
        assertEquals(listOf("First", "Last"), albums("john smith"))
        assertEquals(listOf("First", "Middle"), albums("sam lee"))
    }

    @Test
    fun everyMemberIsAnArtistOnce() {
        val names = catalog(library()).artists.map { it.name }
        assertEquals(1, names.count { it == "John Smith" })
        assertEquals(1, names.count { it == "Jane Doe" })
        assertEquals(1, names.count { it == "Sam Lee" })
        val jane = catalog(library()).artists.first { it.name == "Jane Doe" }
        assertTrue(jane.tracks.isEmpty())
        assertEquals("Member of The Band", jane.detail)
    }

    @Test
    fun withoutMembersAsArtistsOnlyThoseWithSongsAreListed() {
        val names = catalog(library(), asArtists = false).artists.map { it.name }
        assertFalse("Jane Doe" in names)
        assertTrue("John Smith" in names)
    }

    @Test
    fun otherActivityIsOwnReleasesFeaturesAndOtherBandsOnly() {
        val tracks = library() + track("Elsewhere", "Third", "Third", "Third One", 2012, "Sam Lee|guitar|2010–2013")
        val library = catalog(tracks).bands!!
        val activity = library.activity(library.bands.byBand.getValue("the band"))
        // Jane has done nothing else, so isn't there.
        assertEquals(listOf("John Smith", "Sam Lee"), activity.map { it.member.name })
        val john = activity.first().items.single() as Outside.Album
        assertEquals("Alone", john.album.name)
        assertTrue(john.own)
        val sam = activity.last().items
        assertEquals("Third", (sam[0] as Outside.InBand).membership.band.name)
        assertEquals("Guest", (sam[1] as Outside.Song).track.title)
        assertEquals(2, sam.size)
    }

    @Test
    fun anAlbumsYearPicksWhoseOtherWorkIsShown() {
        val library = catalog(library()).bands!!
        val band = library.bands.byBand.getValue("the band")
        assertEquals(listOf("Sam Lee"), library.activity(band, 2017).map { it.member.name })
        assertEquals(listOf("John Smith"), library.activity(band, 2020).map { it.member.name })
        assertEquals(listOf("John Smith", "Sam Lee"), library.activity(band, null).map { it.member.name })
    }

    @Test
    fun aVariousArtistsAlbumTheyAreAllThroughIsListedAsOne() {
        val tracks =
            library() +
                listOf(
                    track("One", "Jane Doe", "Various Artists", "All Jane", 2016),
                    track("Two", "Jane Doe;Pal", "Various Artists", "All Jane", 2016),
                    track("Three", "Jane Doe", "Various Artists", "Some Jane", 2017),
                    track("Four", "Pal", "Various Artists", "Some Jane", 2017),
                )
        val library = catalog(tracks).bands!!
        val jane = library.activity(library.bands.byBand.getValue("the band")).first { it.member.name == "Jane Doe" }
        assertEquals("Three", (jane.items[0] as Outside.Song).track.title)
        assertEquals("All Jane", (jane.items[1] as Outside.Album).album.name)
        assertEquals(2, jane.items.size)
    }

    @Test
    fun aFeaturedMemberIsSaidToBeOfTheirBandThatYear() {
        val others = "John Smith|drums|2017\nZed|2000"
        val tracks =
            library() +
                track("Side", "Side Lot", "Side Lot", "Side One", 2017, others) +
                track("Feature", "Host;John Smith", "Host", "Host One", 2017) +
                track("Both", "Host;John Smith", "Host", "Host Two", 2019) +
                track("Before", "Host;Sam Lee", "Host", "Host Three", 2001) +
                track("Home", "The Band;Jane Doe", "The Band", "Home", 2015)
        val library = catalog(tracks).bands!!

        fun label(
            name: String,
            title: String,
        ) = library.ofBands(name, tracks.first { it.title == title })
        assertEquals("(of Side Lot)", label("John Smith", "Feature"))
        assertEquals("(of The Band)", label("John Smith", "Both"))
        // None that year: the latest.
        assertEquals("(of The Band)", label("Sam Lee", "Before"))
        // On the band's own album it goes without saying.
        assertNull(label("Jane Doe", "Home"))
        assertNull(label("Host", "Feature"))
    }

    @Test
    fun severalBandsInAYearAreJoined() {
        val tracks =
            library() +
                track("Side", "Side Lot", "Side Lot", "Side One", 2015, "Jane Doe|2015") +
                track("Feature", "Host;Jane Doe", "Host", "Host One", 2015)
        val library = catalog(tracks).bands!!
        val said = library.ofBands("Jane Doe", tracks.last())!!
        assertTrue(said, said == "(of The Band and Side Lot)" || said == "(of Side Lot and The Band)")
    }

    @Test
    fun removingOrEditingTheTagTakesEverythingItMade() {
        val edited = catalog(library("Jane Doe|lead vocals|2014–present"))
        assertFalse(edited.artists.any { it.name == "Sam Lee" && it.detail.startsWith("Member") })
        assertNull(edited.bands!!.bands.byPerson["john smith"])
        val removed = catalog(library(null))
        assertNull(removed.bands)
        assertFalse(removed.artists.any { it.name == "Jane Doe" })
        // Their own songs and features stay.
        assertTrue(removed.artists.any { it.name == "John Smith" })
        assertTrue(removed.artists.any { it.name == "Sam Lee" })
    }

    @Test
    fun noTagOrNotAskedForMeansNothingNew() {
        assertNull(catalog(library(null)).bands)
        val off = buildCatalog(library(), "/music")
        assertNull(off.bands)
        assertFalse(off.artists.any { it.name == "Jane Doe" })
    }
}
