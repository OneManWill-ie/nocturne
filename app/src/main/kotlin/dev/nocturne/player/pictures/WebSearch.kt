package dev.nocturne.player.pictures

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.widget.Toast
import dev.nocturne.library.online.encoded
import java.io.File

/** Where Search the web goes unless the user says otherwise; {q} is what is looked for. */
const val WEB_SEARCH = "https://www.google.com/search?tbm=isch&q={q}"

private const val QUERY = "{q}"

/** How long a search in the browser is remembered, for the picture to come back. */
private const val WANTED_MS = 60 * 60 * 1000L

/** The page that searches for [subject]'s picture, by [template] if it is a usable one. */
fun searchAddress(
    template: String,
    subject: Subject,
    kind: PictureKind,
): String {
    val words =
        when {
            subject.playlist != null -> subject.name
            kind == PictureKind.Logo -> "${subject.name} band logo png"
            else -> "${subject.name} band"
        }
    val usable = template.trim().takeIf { it.startsWith("https://") && QUERY in it } ?: WEB_SEARCH
    return usable.replace(QUERY, encoded(words))
}

fun stillWanted(
    askedAt: Long,
    now: Long,
): Boolean = now - askedAt in 0..WANTED_MS

/** Whose picture is being looked for in the browser, so one shared back is known to be theirs. */
class PendingPicture(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("picture_search", Context.MODE_PRIVATE))

    fun remember(
        subject: Subject,
        kind: PictureKind,
    ) {
        preferences.edit()
            .putString(KIND, kind.name)
            .putString(NAME, subject.name)
            .putString(PLAYLIST, subject.playlist?.path)
            .putString(PATHS, subject.paths.joinToString("\n"))
            .putLong(AT, System.currentTimeMillis())
            .apply()
    }

    fun current(): Pair<Subject, PictureKind>? {
        val name = preferences.getString(NAME, null)
        val kind = PictureKind.entries.firstOrNull { it.name == preferences.getString(KIND, null) }
        if (name == null || kind == null) return null
        val paths = preferences.getString(PATHS, null).orEmpty().split('\n').filter(String::isNotEmpty)
        val subject = Subject(name, paths, preferences.getString(PLAYLIST, null)?.let(::File))
        return (subject to kind).takeIf { stillWanted(preferences.getLong(AT, 0), System.currentTimeMillis()) }
    }

    fun forget() = preferences.edit().clear().apply()

    private companion object {
        const val KIND = "kind"
        const val NAME = "name"
        const val PLAYLIST = "playlist"
        const val PATHS = "paths"
        const val AT = "at"
    }
}

/** Opens the browser on a search for [request], to share a picture back from. */
fun searchTheWeb(
    context: Context,
    request: PictureRequest,
) {
    PendingPicture(context).remember(request.subject, request.kind)
    val address = searchAddress(PictureStore(context).load().searchAddress, request.subject, request.kind)
    val said =
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)))
            "Hold a picture there and share it to Nocturne."
        } catch (ignored: ActivityNotFoundException) {
            "There's no browser to search with."
        }
    Toast.makeText(context.applicationContext, said, Toast.LENGTH_LONG).show()
}
