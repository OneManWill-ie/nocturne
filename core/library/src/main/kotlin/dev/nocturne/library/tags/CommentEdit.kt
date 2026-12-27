@file:Suppress(
    "MagicNumber",
    "ReturnCount",
    "CyclomaticComplexMethod",
) // byte-level format code: early returns and offsets are the idiom

package dev.nocturne.library.tags

import java.io.ByteArrayOutputStream

private const val RATING_KEY = "RATING"

/** [block] with [this] edit made to it; null if its structure doesn't add up. */
internal fun TagEdit.comments(block: ByteArray): ByteArray? =
    when (this) {
        is TagEdit.Rate ->
            commentsSetting(block, RATING_KEY, stars.takeIf { it > 0 }?.let { Ratings.starsToVorbis(it).toString() })
        is TagEdit.Add -> commentsSetting(block, name, value)
        is TagEdit.Lyrics -> commentsSetting(block, name, text)
    }

/**
 * [block] (a Vorbis comment structure, plus whatever follows it) with its
 * [name] comment set to [value], or removed for null. Every other byte of every
 * other comment is kept, as is the trailer. Returns null if the structure
 * doesn't add up.
 */
private fun commentsSetting(
    block: ByteArray,
    name: String,
    value: String?,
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
        if (!key.equals(name, ignoreCase = true)) {
            entries.add(entry)
        } else if (value != null && !written) {
            // Keep the spelling the file already uses.
            entries.add("$key=$value".toByteArray(Charsets.UTF_8))
            written = true
        }
    }
    if (value != null && !written) entries.add("$name=$value".toByteArray(Charsets.UTF_8))

    val out = ByteArrayOutputStream(block.size + name.length * 2)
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
