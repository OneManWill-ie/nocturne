package dev.nocturne.playback.log

import android.content.Context
import android.util.Log
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** What one of the two files holds: some hours of listening between them. */
private const val HALF_BYTES = 256L * 1024

private const val KEEP = "keep_log"
private const val TAG = "Nocturne"

private val Stamp = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss.SSS", Locale.ROOT)

/**
 * What the app has been doing lately, for working out what went wrong on a
 * phone that isn't to hand. It stays on the phone unless it is exported.
 */
object EventLog {
    private var file: RollingFile? = null

    /** One thread does all the writing, so lines land whole and in order. */
    private val writer = Executors.newSingleThreadExecutor()

    var enabled = true
        private set

    fun load(context: Context) {
        val folder = context.filesDir
        file = RollingFile(File(folder, "events.log"), File(folder, "events.old.log"), HALF_BYTES)
        enabled = preferences(context).getBoolean(KEEP, true)
    }

    /** Switching it off also throws away what was held. */
    fun keep(
        context: Context,
        value: Boolean,
    ) {
        preferences(context).edit().putBoolean(KEEP, value).apply()
        enabled = value
        if (!value) writer.execute { runCatching { file?.clear() } }
    }

    fun note(line: String) {
        if (!enabled) return
        val stamped = stamped(line)
        writer.execute { runCatching { file?.add(stamped) } }
    }

    /** Something wrong: kept, and said to the system's log as well. */
    fun warn(
        line: String,
        error: Throwable? = null,
    ) {
        Log.w(TAG, line, error)
        note(if (error == null) "! $line" else "! $line\n${Log.getStackTraceString(error).trimEnd()}")
    }

    /** All that is held, once everything noted so far has been written. */
    fun text(): String = writer.submit(Callable { file?.text().orEmpty() }).get()

    /** Notes a crash before the system deals with it. */
    fun keepCrashes() {
        val usual = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            warn("Crashed on ${thread.name}", error)
            runCatching { text() }
            usual?.uncaughtException(thread, error)
        }
    }

    private fun stamped(line: String) = "${LocalDateTime.now().format(Stamp)} $line"

    private fun preferences(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)
}
