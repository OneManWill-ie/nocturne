package dev.nocturne.library.scan

/*
 * Deleting a file on a phone often only renames it or moves it out of sight
 * until the bin is emptied. Such files are deleted as far as the user knows,
 * so the library leaves them out. Only names made for that purpose count: a
 * folder such as "...And Justice for All" is music.
 */

// Android's own bin and half-copied files: ".trashed-<expiry>-name", ".pending-<expiry>-name".
// And "._name", which a Mac leaves beside a file it has written: it holds no sound.
private val THROWN_AWAY_FILE = Regex("""^(\.(trashed|pending)-\d+-|\._)""")

// Bins of phones and computers, and the old versions Syncthing keeps.
private val THROWN_AWAY_FOLDER =
    Regex("""\.trash(es|-\d+)?|\.globaltrash|\.recycle|\${'$'}recycle\.bin|\.stversions""", RegexOption.IGNORE_CASE)

internal fun isThrownAwayFile(name: String): Boolean = THROWN_AWAY_FILE.containsMatchIn(name)

internal fun isThrownAwayFolder(name: String): Boolean = THROWN_AWAY_FOLDER.matches(name)
