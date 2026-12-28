package dev.nocturne.player.ui

/** A row on screen: [start] is where it begins along the view, [size] how long it is. */
data class ShownRow(val index: Int, val start: Int, val size: Int)

/**
 * How many rows are off each end of the view, counting the part of a row that
 * hangs over an edge. Rows go by whole numbers but the view doesn't: without the
 * parts, the grip moves in jumps.
 */
data class OffView(val above: Float, val below: Float) {
    val span: Float get() = above + below

    /** 0 at the top of the list, 1 at its end. */
    val place: Float get() = if (span <= 0f) 0f else above / span
}

/** [shown] are the rows laid out, side by side ones sharing a start; [total] counts all there are. */
fun offView(
    shown: List<ShownRow>,
    view: IntRange,
    total: Int,
): OffView {
    // Rows just out of sight may be laid out too.
    val inView = shown.filter { it.size > 0 && it.start < view.last && it.start + it.size > view.first }
    if (inView.isEmpty()) return OffView(0f, 0f)
    val top = inView.filter { it.start == inView.minOf(ShownRow::start) }
    val bottom = inView.filter { it.start == inView.maxOf(ShownRow::start) }
    val over = top.first().let { (view.first - it.start).toFloat() / it.size }
    val under = bottom.first().let { (it.start + it.size - view.last).toFloat() / it.size }
    return OffView(
        above = top.minOf(ShownRow::index) + top.size * over.coerceIn(0f, 1f),
        below = total - 1 - bottom.maxOf(ShownRow::index) + bottom.size * under.coerceIn(0f, 1f),
    )
}

/** Where to scroll to: a row, and how far into it. */
data class Jump(val index: Int, val offset: Int)

/** The scroll that puts the grip at [at] (0 to 1), to the pixel rather than to the row. */
fun jumpFor(
    shown: List<ShownRow>,
    view: IntRange,
    total: Int,
    at: Float,
): Jump {
    val last = (total - 1).coerceAtLeast(0)
    if (at >= 1f || shown.isEmpty()) return Jump(if (at >= 1f) last else 0, 0)
    val rows = at.coerceAtLeast(0f) * offView(shown, view, total).span
    val across = shown.count { it.start == shown.first().start }
    // Side by side rows scroll together, so go to the first of them.
    val index = (rows.toInt() / across * across).coerceAtMost(last)
    val size = shown.map(ShownRow::size).average()
    return Jump(index, ((rows - index) / across * size).toInt())
}
