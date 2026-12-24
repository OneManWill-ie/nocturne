package dev.nocturne.library.tags

import java.io.IOException
import java.nio.file.Path

/** Saves a rating into the file itself (spec-ratings §3), by way of [SafeRewrite]. */
object RatingWriter {
    /** False, with the file untouched, if it couldn't be written safely. */
    fun write(
        file: Path,
        stars: Int,
    ): Boolean {
        require(stars in 0..Ratings.MAX_STARS)
        return read(file)?.ratingStars == stars ||
            SafeRewrite.apply(file, TagEdit.Rate(stars)) { old, new ->
                TagParser.parse(new) == TagParser.parse(old).copy(ratingStars = stars)
            }
    }

    private fun read(file: Path): ParsedTags? =
        try {
            FileTagSource(file).use(TagParser::parse)
        } catch (ignored: IOException) {
            null
        } catch (ignored: IllegalArgumentException) {
            null
        }
}
