package dev.nocturne.player.files

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resume

/**
 * Android's own list of the phone's files. From Android 11 an app without
 * "All files access" sees only the songs that are on it, and a folder that has
 * just been copied over can be listed long after it arrived.
 */
object MediaIndex {
    fun decidesWhatIsSeen(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return !FileAccess.canWrite(context)
    }

    /** Has Android look through [dir] and everything in it, and waits until it has. */
    suspend fun refresh(
        context: Context,
        dir: File,
    ) {
        withTimeoutOrNull(LIMIT_MS) {
            suspendCancellableCoroutine { waiting ->
                val done = MediaScannerConnection.OnScanCompletedListener { _, _ -> waiting.resume(Unit) }
                MediaScannerConnection.scanFile(context, arrayOf(dir.path), null, done)
            }
        }
    }

    // Past this the scan goes ahead with what is listed.
    private const val LIMIT_MS = 600_000L
}
