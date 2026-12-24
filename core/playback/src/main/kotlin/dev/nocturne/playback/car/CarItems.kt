@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback.car

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaConstants

/** Covers are served by the app's provider under this name. */
fun artAuthority(context: Context): String = context.packageName + ".art"

internal fun CarEntry.toMediaItem(context: Context): MediaItem {
    val art = artOf?.let { Uri.parse("content://${artAuthority(context)}/$it") }
    val style =
        Bundle().apply {
            if (grid) {
                putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                )
            }
        }
    return MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setArtist(subtitle)
                .setArtworkUri(art)
                .setIsBrowsable(folder)
                .setIsPlayable(!folder)
                .setExtras(style)
                .build(),
        )
        .build()
}
