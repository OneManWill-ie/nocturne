package dev.nocturne.playback.widget

import android.content.Context

/** What the widgets show. Saved, so they can be drawn when nothing is running. */
data class WidgetState(
    val title: String = "Nocturne",
    val artist: String = "Nothing playing",
    val playing: Boolean = false,
    /** The song's file, for its cover. */
    val path: String? = null,
    /** Where the song is in the queue, as "5/8". */
    val place: String? = null,
)

/** Where the small cover widget has its play button, if it has one. */
enum class SmallButton { None, Corner, Middle }

fun smallButtonNamed(name: String?): SmallButton {
    val named = SmallButton.entries.firstOrNull { it.name == name }
    return named ?: SmallButton.None
}

/** How the small cover widget is drawn. */
data class SmallCover(
    val button: SmallButton = SmallButton.None,
    /** A square cover in the middle, rather than filling whatever shape the widget is. */
    val square: Boolean = true,
)

/** How the cover widgets are drawn, as chosen in the app's settings. */
data class WidgetLook(
    val title: Boolean = true,
    val artist: Boolean = false,
    val place: Boolean = true,
    /** Darkens the bottom of the cover so the words can be read. */
    val shade: Boolean = true,
    /** All of the cover, rather than filling the widget and trimming it. */
    val whole: Boolean = false,
    val small: SmallCover = SmallCover(),
)

/** The space to leave left and right, and above and below, for a square in the middle. */
fun squareMargins(
    width: Int,
    height: Int,
): Pair<Int, Int> {
    val side = minOf(width, height)
    return (width - side) / 2 to (height - side) / 2
}

/** "5/8" for the fifth of eight, or null with nothing queued. */
fun queuePlace(
    index: Int,
    count: Int,
): String? = if (count > 0) "${index + 1}/$count" else null

/** What to show for a song; [artist] may hold several as "A;B". */
fun widgetState(
    title: String?,
    artist: String?,
    playing: Boolean,
    path: String?,
    place: String? = null,
): WidgetState {
    val empty = WidgetState()
    if (title.isNullOrBlank()) return empty
    val names = artist.orEmpty().split(';').map(String::trim).filter(String::isNotEmpty)
    val shown = names.joinToString(", ").ifEmpty { "Unknown artist" }
    return WidgetState(title, shown, playing, path, place)
}

class WidgetStore(context: Context) {
    private val preferences = context.getSharedPreferences("widget", Context.MODE_PRIVATE)

    fun load(): WidgetState {
        val empty = WidgetState()
        return WidgetState(
            title = preferences.getString(TITLE, null) ?: empty.title,
            artist = preferences.getString(ARTIST, null) ?: empty.artist,
            playing = preferences.getBoolean(PLAYING, false),
            path = preferences.getString(PATH, null),
            place = preferences.getString(PLACE, null),
        )
    }

    fun save(state: WidgetState) {
        preferences.edit()
            .putString(TITLE, state.title)
            .putString(ARTIST, state.artist)
            .putBoolean(PLAYING, state.playing)
            .putString(PATH, state.path)
            .putString(PLACE, state.place)
            .apply()
    }

    fun look(): WidgetLook {
        val usual = WidgetLook()
        return WidgetLook(
            title = preferences.getBoolean(SHOW_TITLE, usual.title),
            artist = preferences.getBoolean(SHOW_ARTIST, usual.artist),
            place = preferences.getBoolean(SHOW_PLACE, usual.place),
            shade = preferences.getBoolean(SHADE, usual.shade),
            whole = preferences.getBoolean(WHOLE, usual.whole),
            small =
                SmallCover(
                    button = smallButtonNamed(preferences.getString(SMALL_BUTTON, null)),
                    square = preferences.getBoolean(SMALL_SQUARE, usual.small.square),
                ),
        )
    }

    fun saveLook(look: WidgetLook) {
        preferences.edit()
            .putBoolean(SHOW_TITLE, look.title)
            .putBoolean(SHOW_ARTIST, look.artist)
            .putBoolean(SHOW_PLACE, look.place)
            .putBoolean(SHADE, look.shade)
            .putBoolean(WHOLE, look.whole)
            .putString(SMALL_BUTTON, look.small.button.name)
            .putBoolean(SMALL_SQUARE, look.small.square)
            .apply()
    }

    private companion object {
        const val TITLE = "title"
        const val ARTIST = "artist"
        const val PLAYING = "playing"
        const val PATH = "path"
        const val PLACE = "place"
        const val SHOW_TITLE = "show_title"
        const val SHOW_ARTIST = "show_artist"
        const val SHOW_PLACE = "show_place"
        const val SHADE = "shade"
        const val WHOLE = "whole_cover"
        const val SMALL_BUTTON = "small_button"
        const val SMALL_SQUARE = "small_square"
    }
}
