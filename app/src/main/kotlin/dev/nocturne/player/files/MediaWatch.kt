package dev.nocturne.player.files

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import dev.nocturne.library.scan.LookPacing
import dev.nocturne.playback.log.EventLog

/**
 * Hears from Android when files on the phone change (a sync, a download, a copy
 * over USB) and has the library looked over, for as long as the app is running,
 * in view or playing out of it.
 */
internal object MediaWatch {
    // Every file, not only what Android calls audio: songs under .nomedia aren't.
    private val everyFile: Uri get() = Uri.parse("content://media")

    // A photo or a film can't change the library.
    private val notMusic = setOf("images", "video")

    fun start(context: Context) {
        val app = context.applicationContext
        val handler = Handler(Looper.getMainLooper())
        val pacing = LookPacing()
        val look =
            Runnable {
                pacing.looking()
                if (LibraryKeeper.mayLook(app)) {
                    EventLog.note("Files changed on the phone: looking")
                    Scans.lookAgain(app, LibraryKeeper.folderIn(app))
                }
            }
        val watcher =
            object : ContentObserver(handler) {
                override fun onChange(
                    selfChange: Boolean,
                    uri: Uri?,
                ) {
                    if (uri?.pathSegments.orEmpty().any { it in notMusic }) return
                    handler.removeCallbacks(look)
                    handler.postDelayed(look, pacing.heard(SystemClock.elapsedRealtime(), Scans.lastLook))
                }
            }
        app.contentResolver.registerContentObserver(everyFile, true, watcher)
    }
}
