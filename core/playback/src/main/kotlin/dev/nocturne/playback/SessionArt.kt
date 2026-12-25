@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.BitmapLoader
import androidx.media3.datasource.DataSourceBitmapLoader
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import dev.nocturne.playback.widget.widgetCover
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * The covers on the notification and lock screen. Media3 shows the picture the
 * player found in the file; for songs where it found none, this reads the file
 * our own way and then looks in its folder.
 */
internal class SessionArt(context: Context) : BitmapLoader {
    private val usual = DataSourceBitmapLoader(context)
    private val background = MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())

    // Asked for again on every pause and play, so the last one is kept.
    private var lastPath: String? = null
    private var last: ListenableFuture<Bitmap>? = null

    override fun supportsMimeType(mimeType: String): Boolean = usual.supportsMimeType(mimeType)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = usual.decodeBitmap(data)

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> = usual.loadBitmap(uri)

    override fun loadBitmapFromMetadata(metadata: MediaMetadata): ListenableFuture<Bitmap>? {
        val own = usual.loadBitmapFromMetadata(metadata)
        val path = metadata.extras?.getString(FILE_PATH)
        if (own != null || path == null) return own
        if (path != lastPath) {
            lastPath = path
            last = background.submit(Callable { requireNotNull(widgetCover(path)) { "No picture" } })
        }
        return last
    }

    fun release() = background.shutdown()
}

/** Where a queued song's file is, carried with its metadata. */
internal const val FILE_PATH = "file_path"
