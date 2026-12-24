package dev.nocturne.playback.lastfm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.URLDecoder

class LastFmApiTest {
    private val sent = mutableListOf<Map<String, String>>()
    private var answer = """<lfm status="ok"><token>abc</token></lfm>"""
    private val api =
        LastFmApi(ApiAccount("K", "S")) { body ->
            sent.add(
                body.split('&').associate {
                    URLDecoder.decode(it.substringBefore('='), "UTF-8") to
                        URLDecoder.decode(it.substringAfter('='), "UTF-8")
                },
            )
            answer
        }

    @Test
    fun parametersAreSignedInNameOrder() {
        assertEquals("6853c6d6f1ccd87e06f779211e32567c", signature(mapOf("method" to "auth.getToken", "api_key" to "K"), "S"))
        assertEquals("1f37d642a6a41b1fae08eb0015749ca2", signature(mapOf("b" to "2\u00E9", "a" to "1"), "sec"))

        api.token()

        assertEquals("6853c6d6f1ccd87e06f779211e32567c", sent.single()["api_sig"])
    }

    @Test
    fun aScrobbleNumbersEachSong() {
        val first = Listen("A & B", "One", "Album", 200_000, 1000, albumArtist = "Various", mbid = "id-1")
        api.scrobble(listOf(first, first.copy(title = "Two", album = null, startedAt = 2000)), "sk1")

        val params = sent.single()
        assertEquals("track.scrobble", params["method"])
        assertEquals("A & B", params["artist[0]"])
        assertEquals("Two", params["track[1]"])
        assertEquals("2000", params["timestamp[1]"])
        assertEquals("200", params["duration[0]"])
        assertEquals("Album", params["album[0]"])
        assertTrue("album[1]" !in params)
        assertEquals("Various", params["albumArtist[0]"])
        assertEquals("id-1", params["mbid[0]"])
        assertEquals(signature(params - "api_sig", "S"), params["api_sig"])
    }

    @Test
    fun repliesAreReadForSessionsAndRefusals() {
        answer = """<lfm status="ok"><session><name>me &amp; co</name><key>k9</key></session></lfm>"""
        assertEquals(Session("me & co", "k9"), sessionOf((api.session("abc") as Reply.Ok).body))

        answer = """<lfm status="failed"><error code="14">Unauthorized Token</error></lfm>"""
        assertEquals(Reply.Refused(14, "Unauthorized Token"), api.session("abc"))

        answer = "<html>gateway error</html>"
        assertEquals(Reply.Unreachable, api.session("abc"))
        assertEquals(Reply.Unreachable, LastFmApi(ApiAccount("K", "S")) { throw IOException() }.token())
    }
}
