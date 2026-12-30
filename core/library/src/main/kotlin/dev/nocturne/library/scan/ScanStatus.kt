package dev.nocturne.library.scan

import dev.nocturne.library.LibraryContract

/** A scan as the user sees it: how far it is, and what has been worth saying. */
data class ScanStatus(
    val root: String,
    val running: Boolean = true,
    val done: Int = 0,
    /** Zero while the files are still being looked for. */
    val total: Int = 0,
    val current: String = "",
    val log: List<String> = listOf("Looking for music in $root"),
    /** Something went wrong or nothing was there: worth leaving on screen. */
    val troubled: Boolean = false,
    /** The tags are read and the song lengths Android didn't know are being read. */
    val measuring: Boolean = false,
) {
    /** What the scan is busy with, while it runs. */
    val doing: String get() = if (measuring) "Reading song lengths" else "Scanning library"
}

private const val LISTED = 5

fun ScanStatus.after(progress: LibraryScanner.ScanProgress): ScanStatus {
    val found = if (total == 0 && progress.total > 0) log + "Found ${songs(progress.total)}" else log
    return copy(done = progress.filesSeen, total = progress.total, current = progress.current, log = found)
}

/** The [done]th of [total] files is being opened for its length. */
fun ScanStatus.measuring(
    done: Int,
    total: Int,
    current: String,
): ScanStatus {
    val said = if (measuring) log else log + "Reading the length of ${songs(total)}"
    return copy(done = done, total = total, current = current, log = said, measuring = true)
}

fun ScanStatus.finished(report: LibraryScanner.ScanReport): ScanStatus {
    val lines = ArrayList<String>()
    if (report.filesSeen == 0) {
        lines += "No audio files found"
        if (report.otherFiles > 0) {
            val kinds = LibraryContract.SUPPORTED_EXTENSIONS.replace(",", ", ")
            lines += "Other files there: ${report.otherFiles}. Nocturne reads $kinds"
        }
    } else {
        val read = report.filesParsed
        lines += "Done: $read read, ${report.filesUnchanged} unchanged, ${report.filesPruned} removed"
    }
    if (report.marked > 0) lines += "Folders left out for a .nomedia file: ${report.marked}"
    lines += listed("Couldn't open", report.unreadable)
    lines += listed("Couldn't read", report.errors)
    val troubled = report.filesSeen == 0 || report.unreadable.isNotEmpty() || report.errors.isNotEmpty()
    return copy(running = false, current = "", log = log + lines, troubled = troubled, measuring = false)
}

private fun listed(
    heading: String,
    items: List<String>,
): List<String> {
    val more = items.size - LISTED
    val first = items.take(LISTED).map { "$heading: $it" }
    return if (more > 0) first + "$heading $more more" else first
}

private fun songs(count: Int): String = if (count == 1) "1 audio file" else "$count audio files"
