package dev.nocturne.library.tags

import java.io.IOException
import java.nio.file.Path

/** Adds a found translation to a file that has none, by way of [SafeRewrite]. */
object TranslatedTitleWriter {
    private const val TAG = "TRANSLATEDTITLE"

    /**
     * True if [title] was added. False, with the file untouched, if it already
     * has a translated title of its own or couldn't be written safely.
     */
    fun write(
        file: Path,
        title: String,
    ): Boolean {
        val value = title.trim()
        if (value.isEmpty() || !lacksOne(file)) return false
        return SafeRewrite.apply(file, TagEdit.Add(TAG, value)) { old, new ->
            TagParser.parse(new) == TagParser.parse(old) &&
                AllTags.extract(new) == AllTags.extract(old) + (TAG to listOf(value))
        }
    }

    /** Whether no spelling of the tag ("Translated Title" too) is there; false if unreadable. */
    private fun lacksOne(file: Path): Boolean =
        try {
            FileTagSource(file).use(AllTags::extract).keys.none { it.replace("_", "") == TAG }
        } catch (ignored: IOException) {
            false
        } catch (ignored: IllegalArgumentException) {
            false
        }
}
