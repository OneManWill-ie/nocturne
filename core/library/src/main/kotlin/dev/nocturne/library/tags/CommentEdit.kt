@file:Suppress(
    "MagicNumber",
    "ReturnCount",
    "CyclomaticComplexMethod",
) // byte-level format code: early returns and offsets are the idiom

package dev.nocturne.library.tags

import java.io.ByteArrayOutputStream

private const val RATING_KEY = "RATING"

/**
 * [block] (a Vorbis comment structure, plus whatever follows it) with its
 * RATING set to [stars] on the user's 1-5 scale, or removed for 0. Every
 * other byte of every other comment is kept, as is the trailer. Returns null
 * if the structure doesn't add up.
 */
internal fun commentsWithRating(
    block: ByteArray,
    stars: Int,
): ByteArray? {
    var at = 0

    fun length(): Int? {
        if (at + 4 > block.size) return null
        var value = 0
        for (i in 3 downTo 0) value = (value shl 8) or (block[at + i].toInt() and 0xFF)
        at += 4
        return value.takeIf { it >= 0 && it <= block.size - at }
    }

    val vendorLength = length() ?: return null
    val vendor = block.copyOfRange(at, at + vendorLength)
    at += vendorLength
    if (at + 4 > block.size) return null
    var count = 0
    for (i in 3 downTo 0) count = (count shl 8) or (block[at + i].toInt() and 0xFF)
    at += 4

    val entries = ArrayList<ByteArray>()
    var written = false
    repeat(count) {
        val size = length() ?: return null
        val entry = block.copyOfRange(at, at + size)
        at += size
        val key = String(entry, Charsets.UTF_8).substringBefore('=')
        if (!key.equals(RATING_KEY, ignoreCase = true)) {
            entries.add(entry)
        } else if (stars > 0 && !written) {
            // Keep the spelling the file already uses.
            entries.add("$key=${Ratings.starsToVorbis(stars)}".toByteArray(Charsets.UTF_8))
            written = true
        }
    }
    if (stars > 0 && !written) entries.add("$RATING_KEY=${Ratings.starsToVorbis(stars)}".toByteArray())

    val out = ByteArrayOutputStream(block.size + RATING_KEY.length * 2)
    out.writeLittleEndian(vendor.size)
    out.write(vendor)
    out.writeLittleEndian(entries.size)
    for (entry in entries) {
        out.writeLittleEndian(entry.size)
        out.write(entry)
    }
    out.write(block, at, block.size - at)
    return out.toByteArray()
}

private fun ByteArrayOutputStream.writeLittleEndian(value: Int) {
    for (shift in 0..24 step 8) write((value shr shift) and 0xFF)
}
