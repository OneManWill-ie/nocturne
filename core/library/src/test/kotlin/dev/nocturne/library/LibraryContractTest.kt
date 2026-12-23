package dev.nocturne.library

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryContractTest {
    @Test
    fun flacIsSupported() {
        val expected = true
        assertEquals(expected, LibraryContract.SUPPORTED_EXTENSIONS.contains("flac"))
    }
}
