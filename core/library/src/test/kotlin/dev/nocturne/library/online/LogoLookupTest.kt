package dev.nocturne.library.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoLookupTest {
    private val asked = mutableListOf<String>()
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0)

    private fun web(vararg answers: Pair<String, ByteArray>) =
        Web { url ->
            asked.add(url)
            answers.firstOrNull { it.first in url }?.second
        }

    private fun String.bytes() = encodeToByteArray()

    private val groups =
        """{"release-groups":[{"score":100,"title":"Sanctum",
        "artist-credit":[{"name":"Angelmaker","artist":{"id":"mb-1"}}]}]}""".bytes()
    private val item = """{"query":{"search":[{"title":"Q1"}]}}""".bytes()
    private val claims =
        """{"claims":{"P154":[{"mainsnak":{"datavalue":{"value":"A logo.svg"}}}]}}""".bytes()

    @Test
    fun theAlbumSettlesTheBandAndWikimediaHasTheLogo() {
        val web =
            web(
                "release-group" to groups,
                "list=search" to item,
                "wbgetclaims" to claims,
                "Special:FilePath/A_logo.svg" to png,
            )

        val found = LogoLookup(web).find("Angelmaker", null, listOf("Sanctum"), "")

        assertEquals("png", (found as FoundLogo.Image).type)
        assertTrue(asked.none { "theaudiodb" in it })
    }

    @Test
    fun anAlbumByAnotherBandNamesNobody() {
        val web = web("release-group" to groups)

        assertEquals(FoundLogo.None, LogoLookup(web).find("Someone else", null, listOf("Sanctum"), ""))
        assertEquals(1, asked.size)
    }

    @Test
    fun theAudioDbIsOnlyAskedWithAKey() {
        val web =
            web(
                "list=search" to """{"query":{"search":[]}}""".bytes(),
                "artist-mb.php?i=mb-1" to """{"artists":[{"strArtistLogo":"https://x/l.png"}]}""".bytes(),
                "https://x/l.png" to png,
            )

        assertEquals(FoundLogo.None, LogoLookup(web).find("A", "mb-1", emptyList(), " "))
        assertTrue(LogoLookup(web).find("A", "mb-1", emptyList(), "key") is FoundLogo.Image)
    }

    @Test
    fun aSiteThatCantBeReachedIsNotAnAnswer() {
        assertEquals(FoundLogo.Unreachable, LogoLookup(web()).find("A", "mb-1", emptyList(), ""))
    }

    @Test
    fun anErrorSentAsAReplyIsNotAnAnswerEither() {
        val web = web("release-group" to """{"error":"The server is busy"}""".bytes())

        assertEquals(FoundLogo.Unreachable, LogoLookup(web).find("A", null, listOf("B"), ""))
    }

    @Test
    fun onlyPicturesAreKept() {
        assertEquals("jpg", imageType(byteArrayOf(-1, -40, -1, 0)))
        assertNull(imageType("<html>not found</html>".bytes()))
    }

    @Test
    fun aTaggedIdIsUsedWhenItPairsWithTheName() {
        val tags = mapOf("ARTIST" to listOf("A", "B"), "MUSICBRAINZ_ARTISTID" to listOf("1", "2"))

        assertEquals("2", taggedArtistId("b", tags))
        assertNull(taggedArtistId("B", tags + ("MUSICBRAINZ_ARTISTID" to listOf("1"))))
        assertNull(taggedArtistId("C", tags))
    }
}
