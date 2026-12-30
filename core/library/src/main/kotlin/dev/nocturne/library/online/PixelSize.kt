package dev.nocturne.library.online

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** How big a picture is, in pixels. */
data class PixelSize(val width: Int, val height: Int)

/** The size a png, jpg or webp that starts with [bytes] says it is; null if they don't say. */
fun pixelSize(bytes: ByteArray): PixelSize? {
    val size =
        when (imageType(bytes)) {
            "png" -> pngSize(bytes)
            "jpg" -> jpegSize(bytes)
            "webp" -> webpSize(bytes)
            else -> null
        }
    return size?.takeIf { it.width > 0 && it.height > 0 }
}

/** Reads [stream] only until the picture in it has said its size. */
internal fun sizeFrom(stream: InputStream): PixelSize? {
    val read = ByteArrayOutputStream()
    val buffer = ByteArray(STEP)
    var size: PixelSize? = null
    var more = true
    while (size == null && more && read.size() < HEADER_MOST) {
        val count = stream.read(buffer)
        more = count >= 0
        if (more) {
            read.write(buffer, 0, count)
            size = pixelSize(read.toByteArray())
        }
    }
    return size
}

/** A jpg can carry a lot ahead of its size, but not usually more than this. */
internal const val HEADER_MOST = 256 * 1024

private const val STEP = 4 * 1024

/** [count] bytes from [at] as one number, or -1 where they run out. */
private fun ByteArray.number(
    at: Int,
    count: Int,
    bigEndian: Boolean,
): Int {
    if (at + count > size) return -1
    var value = 0
    for (index in 0 until count) {
        val next = if (bigEndian) index else count - 1 - index
        value = (value shl Byte.SIZE_BITS) or (this[at + next].toInt() and BYTE)
    }
    return value
}

private fun pngSize(bytes: ByteArray): PixelSize {
    val width = bytes.number(PNG_WIDTH, PNG_SIDE, true)
    return PixelSize(width, bytes.number(PNG_HEIGHT, PNG_SIDE, true))
}

/** Walks the segments to the one that describes the frame. */
private fun jpegSize(bytes: ByteArray): PixelSize? {
    var at = 2
    var size: PixelSize? = null
    while (size == null && at + 1 < bytes.size && bytes.number(at, 1, true) == BYTE) {
        val marker = bytes.number(at + 1, 1, true)
        val length = bytes.number(at + 2, 2, true)
        when {
            // Padding, and markers with nothing after them.
            marker == BYTE -> at += 1
            marker == TEMPORARY || marker in FIRST_RESTART..IMAGE_END -> at += 2
            marker == SCAN || length < 0 -> at = bytes.size
            marker in FIRST_FRAME..LAST_FRAME && marker !in NOT_FRAMES ->
                {
                    val height = bytes.number(at + FRAME_HEIGHT, 2, true)
                    size = PixelSize(bytes.number(at + FRAME_WIDTH, 2, true), height)
                }
            else -> at += 2 + length
        }
    }
    return size
}

/** webp comes three ways: lossy, lossless, and extended. */
private fun webpSize(bytes: ByteArray): PixelSize? =
    when (bytes.drop(CHUNK_NAME).take(CHUNK_LENGTH).map { it.toInt().toChar() }.joinToString("")) {
        "VP8 " ->
            PixelSize(
                bytes.number(LOSSY_WIDTH, 2, false) and FOURTEEN_BITS,
                bytes.number(LOSSY_WIDTH + 2, 2, false) and FOURTEEN_BITS,
            )
        "VP8L" -> {
            val packed = bytes.number(LOSSLESS_SIZE, PNG_SIDE, false)
            PixelSize((packed and FOURTEEN_BITS) + 1, ((packed ushr BITS_PER_SIDE) and FOURTEEN_BITS) + 1)
        }
        "VP8X" ->
            PixelSize(
                bytes.number(EXTENDED_WIDTH, EXTENDED_SIDE, false) + 1,
                bytes.number(EXTENDED_WIDTH + EXTENDED_SIDE, EXTENDED_SIDE, false) + 1,
            )
        else -> null
    }.takeIf { bytes.size >= WEBP_HEADER }

private const val BYTE = 0xFF
private const val PNG_WIDTH = 16
private const val PNG_HEIGHT = 20
private const val PNG_SIDE = 4
private const val TEMPORARY = 0x01
private const val FIRST_RESTART = 0xD0
private const val IMAGE_END = 0xD9
private const val SCAN = 0xDA
private const val FIRST_FRAME = 0xC0
private const val LAST_FRAME = 0xCF

// Huffman tables, a reserved one and arithmetic coding: among the frames, but not one.
private const val TABLES = 0xC4
private const val RESERVED = 0xC8
private const val CODING = 0xCC
private val NOT_FRAMES = setOf(TABLES, RESERVED, CODING)
private const val FRAME_HEIGHT = 5
private const val FRAME_WIDTH = 7
private const val CHUNK_NAME = 12
private const val CHUNK_LENGTH = 4
private const val WEBP_HEADER = 30
private const val LOSSY_WIDTH = 26
private const val LOSSLESS_SIZE = 21
private const val BITS_PER_SIDE = 14
private const val FOURTEEN_BITS = 0x3FFF
private const val EXTENDED_WIDTH = 24
private const val EXTENDED_SIDE = 3
