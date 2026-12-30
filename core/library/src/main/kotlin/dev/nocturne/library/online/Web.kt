package dev.nocturne.library.online

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException

/** Fetches what is at an address; null when it can't be had just now. */
fun interface Web {
    fun get(url: String): ByteArray?
}

/** [text] made safe to put in an address. */
fun encoded(text: String): String = URLEncoder.encode(text, "UTF-8")

/**
 * The real web. It names the app and nothing about its user, and leaves
 * MusicBrainz the second between requests that it asks for.
 */
object HttpWeb : Web {
    /** Set by the app at start, to say which version is asking. */
    var version = ""

    private val name get() = "Nocturne/$version".trimEnd('/') + " (Android music player)"

    override fun get(url: String): ByteArray? {
        var answer = Answer()
        var tries = TRIES
        while (answer.busy && tries-- > 0) {
            wait(url)
            answer = attempt(url)
            // Longer each time: MusicBrainz is often busy for a few seconds together.
            if (answer.busy) Thread.sleep(BUSY_MS * (TRIES - tries))
        }
        return answer.body
    }

    /**
     * How big the picture at [url] is, reading no more of it than says so; null
     * if that can't be had. Not tried again: it is only worth knowing.
     */
    fun pictureSize(url: String): PixelSize? =
        try {
            val connection = open(url)
            try {
                connection.setRequestProperty("Range", "bytes=0-${HEADER_MOST - 1}")
                val status = connection.responseCode
                val sent = status == HttpURLConnection.HTTP_OK || status == HttpURLConnection.HTTP_PARTIAL
                if (sent) connection.inputStream.use(::sizeFrom) else null
            } finally {
                connection.disconnect()
            }
        } catch (ignored: IOException) {
            null
        }

    private fun open(url: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("User-Agent", name)
        return connection
    }

    private class Answer(val body: ByteArray? = null, val busy: Boolean = true)

    private fun attempt(url: String): Answer =
        try {
            val connection = open(url)
            try {
                val status = connection.responseCode
                val body =
                    when {
                        status == HttpURLConnection.HTTP_OK -> connection.inputStream.use(::capped)
                        // "Nothing on that band" is how fanart.tv answers, not a failure.
                        status == HttpURLConnection.HTTP_NOT_FOUND && url.startsWith(FANART) -> ByteArray(0)
                        else -> null
                    }
                if (status == TOO_MANY) holdOff(connection.getHeaderField("Retry-After"))
                // Busy is worth asking again; anything else is an answer of sorts.
                Answer(body, status == HttpURLConnection.HTTP_UNAVAILABLE || status == TOO_MANY)
            } finally {
                connection.disconnect()
            }
        } catch (ignored: UnknownHostException) {
            // No network: asking again straight away won't help.
            Answer(busy = false)
        } catch (ignored: IOException) {
            // MusicBrainz drops connections when it is under load.
            Answer()
        }

    /** A site that says how long to leave it is left that long. */
    private fun holdOff(seconds: String?) {
        val asked = seconds?.trim()?.toLongOrNull() ?: return
        Thread.sleep((asked * MS_PER_SECOND).coerceIn(0L, LONGEST_HOLD_MS))
    }

    /** Everything, unless it is far larger than anything expected. */
    private fun capped(stream: InputStream): ByteArray? {
        val all = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER)
        var read = stream.read(buffer)
        while (read >= 0 && all.size() <= LARGEST) {
            all.write(buffer, 0, read)
            read = stream.read(buffer)
        }
        return all.toByteArray().takeIf { it.size <= LARGEST }
    }

    private var nextMusicBrainz = 0L

    private fun wait(url: String) {
        if (!url.startsWith("https://musicbrainz.org/")) return
        val pause =
            synchronized(this) {
                val now = System.currentTimeMillis()
                val at = maxOf(now, nextMusicBrainz)
                nextMusicBrainz = at + APART_MS
                at - now
            }
        Thread.sleep(pause)
    }

    private const val FANART = "https://webservice.fanart.tv/"
    private const val TRIES = 5
    private const val TOO_MANY = 429
    private const val BUSY_MS = 1_500L
    private const val APART_MS = 1_100L
    private const val MS_PER_SECOND = 1_000L
    private const val LONGEST_HOLD_MS = 30_000L
    private const val TIMEOUT_MS = 15_000
    private const val BUFFER = 16 * 1024
    private const val LARGEST = 8 * 1024 * 1024
}
