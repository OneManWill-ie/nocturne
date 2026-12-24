package dev.nocturne.playback.lastfm

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/** What a call came to. */
sealed interface Reply {
    data class Ok(val body: String) : Reply

    /** Last.fm said no, with its error number. */
    data class Refused(val code: Int, val message: String) : Reply

    /** It couldn't be reached: worth trying again later. */
    data object Unreachable : Reply
}

/** The API key and shared secret from a Last.fm API account. */
data class ApiAccount(val key: String, val secret: String)

/** The parts of the Last.fm web API that scrobbling needs. */
class LastFmApi(
    private val account: ApiAccount,
    private val send: (body: String) -> String = ::post,
) {
    /** The first step of signing in: a token for the user to approve. */
    fun token(): Reply = call("auth.getToken", emptyMap())

    /** The page on which the user approves [token]. */
    fun approvalPage(token: String): String {
        val key = encode(account.key)
        return "https://www.last.fm/api/auth/?api_key=$key&token=$token"
    }

    fun session(token: String): Reply = call("auth.getSession", mapOf("token" to token))

    fun nowPlaying(
        listen: Listen,
        sessionKey: String,
    ): Reply = call("track.updateNowPlaying", song(listen, "") + ("sk" to sessionKey))

    /** At most 50 at a time. */
    fun scrobble(
        listens: List<Listen>,
        sessionKey: String,
    ): Reply {
        val songs =
            listens.withIndex().flatMap { (i, listen) ->
                (song(listen, "[$i]") + ("timestamp[$i]" to listen.startedAt.toString())).toList()
            }
        return call("track.scrobble", songs.toMap() + ("sk" to sessionKey))
    }

    private fun song(
        listen: Listen,
        suffix: String,
    ): Map<String, String> =
        buildMap {
            put("artist$suffix", listen.artist)
            put("track$suffix", listen.title)
            listen.album?.let { put("album$suffix", it) }
            listen.albumArtist?.let { put("albumArtist$suffix", it) }
            listen.mbid?.let { put("mbid$suffix", it) }
            if (listen.durationMs > 0) put("duration$suffix", (listen.durationMs / MS_PER_S).toString())
        }

    private fun call(
        method: String,
        params: Map<String, String>,
    ): Reply {
        val all = params + ("method" to method) + ("api_key" to account.key)
        val signed = all + ("api_sig" to signature(all, account.secret))
        val body = signed.entries.joinToString("&") { "${encode(it.key)}=${encode(it.value)}" }
        return try {
            read(send(body))
        } catch (_: IOException) {
            Reply.Unreachable
        }
    }

    private fun read(body: String): Reply {
        val error = errorTag.find(body)
        return when {
            error != null -> Reply.Refused(error.groupValues[1].toInt(), error.groupValues[2].trim())
            "status=\"ok\"" in body -> Reply.Ok(body)
            else -> Reply.Unreachable
        }
    }

    private companion object {
        const val MS_PER_S = 1000
        val errorTag = Regex("""<error code="(\d+)">([^<]*)</error>""")
    }
}

/** The text of the first `<tag>` in a reply. */
fun valueOf(
    body: String,
    tag: String,
): String? =
    Regex("<$tag>([^<]*)</$tag>").find(body)?.groupValues?.get(1)
        ?.replace("&lt;", "<")?.replace("&gt;", ">")?.replace("&quot;", "\"")?.replace("&amp;", "&")

/** Every parameter's name and value in name order, then the secret, hashed. */
fun signature(
    params: Map<String, String>,
    secret: String,
): String {
    val text = params.toSortedMap().entries.joinToString("") { it.key + it.value } + secret
    return MessageDigest.getInstance("MD5").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
}

private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")

private const val TIMEOUT_MS = 15_000
private const val FIRST_ERROR_STATUS = 400

private fun post(body: String): String {
    val connection = URL("https://ws.audioscrobbler.com/2.0/").openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("User-Agent", "Nocturne")
        connection.outputStream.use { it.write(body.toByteArray()) }
        // A refusal comes with an error status and the reason in the body.
        val failed = connection.responseCode >= FIRST_ERROR_STATUS
        val stream = if (failed) connection.errorStream else connection.inputStream
        return stream?.bufferedReader()?.use { it.readText() }.orEmpty()
    } finally {
        connection.disconnect()
    }
}

/** A signed-in user and the key that acts for them. */
data class Session(val user: String, val key: String)

fun sessionOf(body: String): Session? {
    val user = valueOf(body, "name") ?: return null
    return valueOf(body, "key")?.let { Session(user, it) }
}

/** Why a sign-in step didn't work, in words. */
fun problemOf(reply: Reply): String =
    when (reply) {
        is Reply.Refused -> "Last.fm said: ${reply.message}"
        Reply.Unreachable -> "Couldn't reach Last.fm."
        is Reply.Ok -> "Last.fm's answer made no sense."
    }
