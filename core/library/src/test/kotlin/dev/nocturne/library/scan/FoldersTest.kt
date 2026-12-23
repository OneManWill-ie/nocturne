package dev.nocturne.library.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldersTest {
    private val phone = "/storage/emulated/0"

    @Test
    fun pickedFoldersBecomePaths() {
        assertEquals("$phone/Music/flac", pickedFolder("primary:Music/flac", phone))
        assertEquals(phone, pickedFolder("primary:", phone))
        assertEquals("$phone/Documents/x", pickedFolder("home:x", phone))
        assertEquals("/storage/1A2B-3C4D/Songs", pickedFolder("1A2B-3C4D:Songs", phone))
        assertNull(pickedFolder("nothing", phone))
    }

    @Test
    fun aFolderDoesNotOwnItsNamesakes() {
        assertTrue(isInside("$phone/Music/a.mp3", "$phone/Music"))
        assertFalse(isInside("$phone/Music2/a.mp3", "$phone/Music"))
    }
}
