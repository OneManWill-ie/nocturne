package dev.nocturne.library.update

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ReleaseTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val home = "https://github.com/OneManWill-ie/nocturne/releases/download/v1.2.0/"
    private val bytes = "an app".toByteArray()
    private val sum = "d18b3aa60c1aef5a0ae3dc0bdb1e8e4c58a3a3cda02d8e1d1f0d1a2b7d9f4a10"

    private fun answer(
        url: String = home + "nocturne-1.2.0.apk",
        extra: String = "",
    ) = """
        {"tag_name": "v1.2.0", $extra "body": "## New\r\n- **Faster** lists\r\n- A `tag`",
         "assets": [
           {"name": "notes.txt", "size": 3, "browser_download_url": "${home}notes.txt"},
           {"name": "nocturne-1.2.0.apk", "size": 6, "digest": "sha256:$sum", "browser_download_url": "$url"}
         ]}
    """

    @Test
    fun aReleaseIsReadWithItsAppAndPlainNotes() {
        val release = parseRelease(answer())!!
        assertEquals("1.2.0", release.version)
        assertEquals("New\n\u2022 Faster lists\n\u2022 A tag", release.notes)
        assertEquals(home + "nocturne-1.2.0.apk", release.apkUrl)
        assertEquals(6L, release.apkSize)
        assertEquals(sum, release.sha256)
    }

    @Test
    fun aFileFromElsewhereIsNotOffered() {
        assertNull(parseRelease(answer(url = "https://example.com/nocturne.apk")))
    }

    @Test
    fun draftsPrereleasesAndNonsenseAreNotOffered() {
        assertNull(parseRelease(answer(extra = "\"draft\": true,")))
        assertNull(parseRelease(answer(extra = "\"prerelease\": true,")))
        assertNull(parseRelease("""{"message": "Not Found"}"""))
        assertNull(parseRelease("<html>"))
    }

    @Test
    fun versionsCompareByNumber() {
        assertTrue(isNewer("0.8.10", "0.8.9"))
        assertTrue(isNewer("1.0", "0.9.9"))
        assertFalse(isNewer("0.8.2", "0.8.2"))
        assertFalse(isNewer("0.8", "0.8.0"))
        assertFalse(isNewer("0.7.9", "0.8.0"))
    }

    @Test
    fun aDownloadIsKeptOnlyIfItIsTheListedFile() {
        val listed = Release("1", "", "", bytes.size.toLong(), sha(bytes))
        val file = File(folder.root, "app.apk")
        assertTrue(receive(bytes.inputStream(), file, listed))
        assertArrayEquals(bytes, file.readBytes())

        assertFalse(receive("an apk".toByteArray().inputStream(), file, listed))
        assertFalse(file.exists())
        assertFalse(receive("an".toByteArray().inputStream(), file, listed))
        assertFalse(receive("an app and more".toByteArray().inputStream(), file, listed.copy(sha256 = null)))
        assertFalse(file.exists())
    }

    private fun sha(of: ByteArray) = java.security.MessageDigest.getInstance("SHA-256").digest(of).joinToString("") { "%02x".format(it) }
}
