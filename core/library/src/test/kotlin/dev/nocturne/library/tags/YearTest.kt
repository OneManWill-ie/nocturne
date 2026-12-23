package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Test

class YearTest {
    private fun year(date: String): Int? = VorbisComments.Builder().apply { apply("DATE", date) }.build().year

    @Test
    fun theYearIsTheFourDigitPartOfADate() {
        for (date in listOf("2014", " 2014", "2014 ", "2014-07-15", "15/07/2014", "2014-07-15T10:00:00Z")) {
            assertEquals(date, 2014, year(date))
        }
        assertEquals(null, year("soon"))
    }

    @Test
    fun paddedTrackNumbersStillRead() {
        val builder = VorbisComments.Builder().apply { apply("TRACKNUMBER", " 7 / 12") }
        assertEquals(7, builder.build().trackNumber)
    }
}
