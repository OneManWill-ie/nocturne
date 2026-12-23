package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * Real-library ratings: the user's FLACs tag RATING on a 1-5 scale.
 * Assumption-gated: skips on any machine without the library.
 */
class RealLibraryFlacRatingTest {
    @Test
    fun realRatedFlacsReadAsTheirTaggedStars() {
        val root = Path.of("K:", "flac")
        val expected =
            mapOf(
                "a/hi-fi_serious/hi-fi_serious.flac" to 2,
                "a/hi-fi_serious/going_down.flac" to 3,
                "a/hi-fi_serious/pacific_ocean_blue.flac" to 4,
                "alpha_wolf/a_quiet_place_to_die/acid_romance.flac" to 5,
                "abba/gold-_greatest_hits/chiquitita.flac" to 1,
            )
        assumeTrue("user FLAC library not present", expected.keys.all { Files.isRegularFile(root.resolve(it)) })

        for ((name, stars) in expected) {
            val tags = FileTagSource(root.resolve(name)).use(TagParser::parse)
            assertEquals(name, stars, tags.ratingStars)
        }
    }
}
