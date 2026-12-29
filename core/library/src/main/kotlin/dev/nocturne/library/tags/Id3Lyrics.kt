@file:Suppress("MagicNumber") // byte-level format code

package dev.nocturne.library.tags

/**
 * Lyrics in ID3. The usual names mean the USLT frame, which is where players
 * look; any other name is a user-text (TXXX) frame of that description.
 */
internal object Id3Lyrics {
    private const val HEADER = 10
    private const val UTF16: Byte = 1
    private const val UTF8: Byte = 3
    private val ownFrame = setOf("LYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS")

    /**
     * [frames] with the lyrics under [name] replaced by [text], or just removed
     * for null. Null if one of them can't be read well enough to tell.
     */
    fun set(
        frames: List<ByteArray>,
        major: Int,
        name: String,
        text: String?,
    ): List<ByteArray>? {
        val unsynced = name.uppercase() in ownFrame
        // A compressed or encrypted TXXX gives no telling whose it is.
        if (!unsynced && frames.any { id(it) == "TXXX" && it[9].toInt() != 0 }) return null
        val kept =
            frames.filterNot { frame ->
                if (unsynced) {
                    id(frame) == "USLT" || isCopy(frame, name)
                } else {
                    id(frame) == "TXXX" && described(frame).equals(name, ignoreCase = true)
                }
            }
        return when {
            text == null -> kept
            unsynced -> kept + uslt(major, text)
            else -> kept + Id3Rewriter.userText(major, name, text)
        }
    }

    private fun id(frame: ByteArray) = String(frame, 0, 4, Charsets.ISO_8859_1)

    /** A user-text frame of the same name, which would go on saying the old words. */
    private fun isCopy(
        frame: ByteArray,
        name: String,
    ) = id(frame) == "TXXX" && frame[9].toInt() == 0 && described(frame).equals(name, ignoreCase = true)

    private fun described(frame: ByteArray): String? {
        val payload = frame.copyOfRange(HEADER, frame.size)
        return Id3v2Parser.described(payload, 1)?.first
    }

    /** Encoding, a language ("XXX" for none said), an empty description, the words. */
    private fun uslt(
        major: Int,
        text: String,
    ): ByteArray {
        val language = "XXX".toByteArray()
        val data =
            if (major == 4) {
                byteArrayOf(UTF8) + language + byteArrayOf(0) + text.toByteArray()
            } else {
                val description = Id3Rewriter.utf16("") + byteArrayOf(0, 0)
                byteArrayOf(UTF16) + language + description + Id3Rewriter.utf16(text)
            }
        return Id3Rewriter.frame("USLT", major, data)
    }
}
