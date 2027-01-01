package dev.nocturne.player.settings

import dev.nocturne.library.online.Json
import dev.nocturne.library.online.jsonText
import dev.nocturne.player.playlists.FAVORITES_KEY
import dev.nocturne.player.playlists.PlaylistPlaces

/** Settings as stored: the keys and values of each file they're kept in. */
internal typealias StoredSettings = Map<String, Map<String, Any>>

/** The preference files that hold settings, so are exported. */
internal val SettingsFiles =
    listOf(
        "appearance",
        "artist_backings",
        "artist_colours",
        "artists",
        "bands",
        "history",
        "holds",
        "lastfm",
        "library",
        "logos",
        "lyrics",
        "marks",
        "now_buttons",
        "pictures",
        "playback",
        "replaygain",
        "sleep",
        "titles",
        "updates",
        "widget",
    )

/** Those that only hold what can be found out again, or is about this phone's files. */
internal val CacheFiles =
    setOf(
        "logo_misses",
        "logo_picks",
        "lyrics_found",
        "lyrics_missed",
        "own_writes",
        "picture_search",
        "playlist_files",
        "translations",
    )

/** What belongs to this phone or is just where things were left, and never travels. */
private val staysHere =
    mapOf(
        "library" to
            setOf("music_folder", "tags_version", "page_name", "ratings_in_app_only", "asked_all_files") +
            "changed_caught_up",
        "lastfm" to setOf("token", "session_key", "user"),
        "updates" to setOf("latest", "checked_at", "skipped", "told", "installing"),
        "widget" to setOf("title", "artist", "playing", "path", "place"),
    )

/** The user's own keys for other services; exported only when asked for. */
private val apiKeys = mapOf("lastfm" to setOf("api_key", "secret"), "logos" to setOf("audiodb_key", "fanart_key"))

/** A record of what has been done, so importing adds to it rather than replacing it. */
private val addedTo = setOf("lyrics" to "used_tags")

/** Settings that name files or folders. */
private val pathKeys = setOf(FAVORITES_KEY, PlaylistPlaces.SAVE_KEY, PlaylistPlaces.READ_KEY)

private const val APP = "Nocturne"
private const val FORMAT = 1

private fun travels(
    file: String,
    key: String,
): Boolean = file in SettingsFiles && key !in staysHere[file].orEmpty()

private fun isApiKey(
    file: String,
    key: String,
): Boolean = key in apiKeys[file].orEmpty()

/** The file to save: [stored] without what stays on this phone. */
internal fun writeSettings(
    stored: StoredSettings,
    musicDir: String,
    withKeys: Boolean,
): String {
    val settings =
        stored.filterKeys { it in SettingsFiles }.mapValues { (file, values) ->
            values
                .filterKeys { travels(file, it) && (withKeys || !isApiKey(file, it)) }
                // A key never filled in must not wipe the one on the other phone.
                .filterNot { (key, value) -> isApiKey(file, key) && value == "" }
                .mapValues { (key, value) ->
                    // Paths among the music are kept from its folder, which may be elsewhere on another phone.
                    typed(if (key in pathKeys) eachPath(value) { it.removePrefix("$musicDir/") } else value)
                }.toSortedMap()
        }
    return jsonText(mapOf("app" to APP, "format" to FORMAT, "settings" to settings))
}

/** Each value says what it is, as a number alone wouldn't. */
private fun typed(value: Any): Map<String, Any> {
    val kind =
        when (value) {
            is Boolean -> "flag"
            is Int -> "int"
            is Long -> "long"
            is Float -> "float"
            is Set<*> -> "set"
            else -> "text"
        }
    return mapOf(kind to if (value is Long) value.toString() else value)
}

/** The settings in a saved file, or null if it isn't one. Only what may travel is read. */
internal fun readSettings(
    text: String,
    musicDir: String,
): StoredSettings? {
    val saved = Json.parse(text)
    if (saved["app"].string != APP || saved["format"].number != FORMAT.toLong()) return null
    val settings = saved["settings"]
    return settings.names.filter { it in SettingsFiles }.associateWith { file ->
        val values = settings[file]
        values.names
            .filter { travels(file, it) }
            .mapNotNull { key ->
                untyped(values[key])?.let { value ->
                    val under = { path: String -> if (path.startsWith("/")) path else "$musicDir/$path" }
                    key to if (key in pathKeys) eachPath(value, under) else value
                }
            }
            .toMap()
    }
}

private fun untyped(value: Json): Any? =
    when (value.names.singleOrNull()) {
        "flag" -> value["flag"].flag
        "int" -> value["int"].number?.toInt()
        "long" -> value["long"].string?.toLongOrNull()
        "float" -> value["float"].decimal?.toFloat()
        "text" -> value["text"].string
        "set" -> value["set"].list.mapNotNull { it.string }.toSet()
        else -> null
    }

/** [change] made to the path, or to each of the paths, that a setting holds. */
private fun eachPath(
    value: Any,
    change: (String) -> String,
): Any = if (value is Set<*>) value.map { change(it.toString()) }.toSet() else change(value.toString())

/** What importing does to one file of settings. */
internal data class SettingsChange(
    val remove: Set<String>,
    val put: Map<String, Any>,
)

/**
 * Turns what [file] holds [now] into what's [wanted]. A setting the import
 * doesn't name goes back to usual, except an API key or a record of what has
 * been done here, and Favorites is left alone if its playlist isn't on this phone.
 */
internal fun changeFor(
    file: String,
    now: Map<String, Any?>,
    wanted: Map<String, Any>,
    exists: (String) -> Boolean,
): SettingsChange {
    val missing = (wanted[FAVORITES_KEY] as? String)?.let { !exists(it) } == true
    val keep = if (missing) setOf(FAVORITES_KEY) else emptySet()
    val remove =
        now.keys.filterTo(mutableSetOf()) {
            travels(file, it) && it !in keep && it !in wanted && !isApiKey(file, it) && file to it !in addedTo
        }
    // A value of another kind than the one held would crash whatever reads it.
    val put =
        wanted
            .filter { (key, value) -> key !in keep && sameKind(now[key], value) }
            .mapValues { (key, value) -> if (file to key in addedTo) joined(now[key], value) else value }
    return SettingsChange(remove, put)
}

private fun joined(
    held: Any?,
    value: Any,
): Any = if (held is Set<*> && value is Set<*>) (held + value).filterNotNull().toSet() else value

private fun sameKind(
    held: Any?,
    value: Any,
): Boolean = held == null || (held is Set<*> && value is Set<*>) || held::class == value::class
