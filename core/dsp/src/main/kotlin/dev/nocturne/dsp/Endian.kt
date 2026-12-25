package dev.nocturne.dsp

/** Reverses the byte order of each [width]-byte sample in the first [length] bytes, in place. */
fun swapSamples(
    bytes: ByteArray,
    length: Int,
    width: Int,
) {
    if (width < 2) return
    var at = 0
    while (at + width <= length) {
        var low = at
        var high = at + width - 1
        while (low < high) {
            val held = bytes[low]
            bytes[low] = bytes[high]
            bytes[high] = held
            low++
            high--
        }
        at += width
    }
}
