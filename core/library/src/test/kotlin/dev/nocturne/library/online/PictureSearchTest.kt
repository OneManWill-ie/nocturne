package dev.nocturne.library.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PictureSearchTest {
    private val asked = mutableListOf<String>()

    private fun web(vararg answers: Pair<String, String>) =
        Web { url ->
            asked.add(url)
            answers.firstOrNull { it.first in url }?.second?.encodeToByteArray()
        }

    private val bands =
        """{"artists":[
        {"id":"mb-1","name":"Muse","disambiguation":"English rock band","type":"Group","country":"GB"},
        {"id":"mb-2","name":"Muse","disambiguation":"US singer"},
        {"id":"mb-3","name":"Muses"}]}"""

    @Test
    fun namesakesAreToldApartAndNoneIsGuessedAt() {
        val found = bandsNamed(web("ws/2/artist" to bands), "Muse")!!

        assertEquals(listOf("mb-1", "mb-2", "mb-3"), found.map { it.id })
        assertEquals("English rock band · Group · GB", found.first().note)
        assertNull(onlyBand(found, "Muse"))
        assertEquals("mb-3", onlyBand(found, "muses")?.id)
        assertNull(bandsNamed(web(), "Muse"))
    }

    @Test
    fun fanartLogosComeBestLikedFirstWithSmallPreviews() {
        val answer =
            """{"musiclogo":[{"url":"https://a.tv/fanart/music/low.png","likes":"1"}],
            "hdmusiclogo":[{"url":"https://a.tv/fanart/music/a.png","likes":"1"},
            {"url":"https://a.tv/fanart/music/b.png","likes":"9"}],
            "artistthumb":[{"url":"https://a.tv/fanart/music/t.jpg","likes":"2"}]}"""
        val web = web("v3/music/mb-1?api_key=k" to answer)

        val logos = fanartOffers(web, "mb-1", icons = false, key = " k ")

        assertEquals(listOf("b.png", "a.png", "low.png"), logos.map { it.full.substringAfterLast('/') })
        assertEquals("https://a.tv/preview/music/b.png", logos.first().preview)
        assertEquals(1, fanartOffers(web, "mb-1", icons = true, key = "k").size)
    }

    @Test
    fun aSiteWithoutItsKeyIsNotAsked() {
        val offers = PictureSearch(web()).offers("mb-1", false, SearchKeys(), setOf(PictureSource.FanartTv))

        assertEquals(0, offers.found.size)
        assertEquals(emptyList<PictureSource>(), offers.failed)
        assertEquals(emptyList<String>(), asked)
    }

    @Test
    fun oneSiteFailingLeavesTheOthers() {
        val web = web("artist-mb.php" to """{"artists":[{"strArtistLogo":"https://x/l.png"}]}""")
        val sources = setOf(PictureSource.FanartTv, PictureSource.AudioDb)

        val offers = PictureSearch(web).offers("mb-1", false, SearchKeys("k", "j"), sources)

        assertEquals(listOf("https://x/l.png"), offers.found.map { it.full })
        assertEquals(listOf(PictureSource.FanartTv), offers.failed)
    }

    @Test
    fun aCommonsPictureSaysItsLicence() {
        val web =
            web(
                "list=search" to """{"query":{"search":[{"title":"Q1"}]}}""",
                "wbgetclaims" to
                    """{"claims":{"P18":[{"mainsnak":{"datavalue":{"value":"The band.jpg"}}}]}}""",
                "prop=imageinfo" to
                    """{"query":{"pages":{"7":{"imageinfo":[{"extmetadata":
                    {"LicenseShortName":{"value":"CC BY-SA 4.0"}}}]}}}}""",
            )

        val offers = PictureSearch(web).offers("mb-1", true, SearchKeys(), setOf(PictureSource.Commons))

        assertEquals("CC BY-SA 4.0", offers.found.single().note)
        assertEquals(
            "https://commons.wikimedia.org/wiki/Special:FilePath/The_band.jpg?width=800",
            offers.found.single().full,
        )
    }
}
