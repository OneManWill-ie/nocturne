package dev.nocturne.library.tags

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime

/** The modified date of a file the app has saved into. */
object FileDates {
    /**
     * Put a song's old date back after saving into it, as some taggers can.
     * Off by default: sync tools tell a changed file by its date.
     */
    @Volatile var keepOld = false

    fun now(): FileTime = FileTime.fromMillis(System.currentTimeMillis())

    /**
     * Gives [file] the date [to]. It has to be said: on Android a file that
     * takes another's place can be left with the other one's date.
     */
    fun stamp(
        file: Path,
        to: FileTime = now(),
    ) {
        // Some volumes refuse to have a date set.
        runCatching { Files.setLastModifiedTime(file, to) }
    }
}
