package dev.nocturne.player.car

import dev.nocturne.player.library.LibraryPage

// The ids of what a car browses: a kind, then what it is of.
internal const val CAR_GAP = "\u001F"
internal const val CAR_MORE = "more"
internal const val CAR_TAB = "tab"
internal const val CAR_GROUP = "group"
internal const val CAR_SONGS = "songs"
internal const val CAR_PART = "part"
internal const val CAR_PLAY = "play"
internal const val CAR_SHUFFLE = "shuffle"
internal const val CAR_SEARCH = "search"

/** The most lines shown in one list before it is cut into parts. */
const val CAR_PART_SIZE = 150

internal fun carId(
    kind: String,
    rest: String,
) = kind + CAR_GAP + rest

internal fun carParts(id: String): Pair<String, String> = id.substringBefore(CAR_GAP) to id.substringAfter(CAR_GAP, "")

internal fun pageNamed(name: String): LibraryPage? = LibraryPage.entries.firstOrNull { it.name == name }
