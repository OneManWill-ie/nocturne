@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback.car

import android.content.Context
import android.content.Intent
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import dev.nocturne.playback.HeadsetButton
import dev.nocturne.playback.trackToMediaItem
import kotlinx.coroutines.CoroutineScope

/**
 * What the session answers to: the car's browsing, searching and choosing,
 * and the app's own queue, which is kept out of the platform media session.
 */
internal class LibraryCallback(
    private val context: Context,
    private val scope: CoroutineScope,
    private val library: CarLibrary?,
    private val button: HeadsetButton,
    private val resume: () -> ListenableFuture<MediaSession.MediaItemsWithStartPosition>,
) : MediaLibrarySession.Callback {
    override fun onPlaybackResumption(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = resume()

    override fun onMediaButtonEvent(
        session: MediaSession,
        controllerInfo: MediaSession.ControllerInfo,
        intent: Intent,
    ): Boolean = button.take(intent)

    /**
     * Keeps the queue out of the platform media session: publishing thousands of
     * rows to it on every change stalls the main thread. Transport controls stay.
     */
    override fun onConnect(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): MediaSession.ConnectionResult {
        val accepted = MediaSession.ConnectionResult.AcceptedResultBuilder(session)
        if (session.isMediaNotificationController(controller)) {
            accepted.setAvailablePlayerCommands(
                MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                    .buildUpon()
                    .remove(Player.COMMAND_GET_TIMELINE)
                    .build(),
            )
        }
        return accepted.build()
    }

    override fun onGetLibraryRoot(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<MediaItem>> =
        scope.answer {
            val root = CarEntry(CarLibraries.ROOT, "Nocturne", folder = true)
            LibraryResult.ofItem(root.toMediaItem(context), params)
        }

    override fun onGetChildren(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
        scope.answer { paged(context, library?.children(parentId).orEmpty(), page, pageSize, params) }

    override fun onSearch(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<Void>> =
        scope.answer {
            session.notifySearchResultChanged(browser, query, library?.search(query).orEmpty().size, params)
            LibraryResult.ofVoid()
        }

    override fun onGetSearchResult(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
        scope.answer { paged(context, library?.search(query).orEmpty(), page, pageSize, params) }

    /**
     * The app sends whole songs, which pass as they are. A car sends only the
     * name of what was chosen, or the words that were said.
     */
    override fun onSetMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
        val asked = mediaItems.firstOrNull()?.takeIf { it.localConfiguration == null }
        if (asked == null) {
            return super.onSetMediaItems(mediaSession, controller, mediaItems, startIndex, startPositionMs)
        }
        return scope.answer {
            val queue = requireNotNull(chosen(asked)) { "Nothing to play for ${asked.mediaId}" }
            MediaSession.MediaItemsWithStartPosition(queue.tracks.map(::trackToMediaItem), queue.start, C.TIME_UNSET)
        }
    }

    override fun onAddMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: MutableList<MediaItem>,
    ): ListenableFuture<MutableList<MediaItem>> {
        if (mediaItems.all { it.localConfiguration != null }) {
            return super.onAddMediaItems(mediaSession, controller, mediaItems)
        }
        // Added rather than played: only the one chosen, not the list around it.
        return scope.answer {
            mediaItems.mapNotNull { asked ->
                asked.takeIf { it.localConfiguration != null }
                    ?: chosen(asked)?.let { trackToMediaItem(it.tracks[it.start]) }
            }.toMutableList()
        }
    }

    private suspend fun chosen(asked: MediaItem): CarQueue? {
        val words = asked.requestMetadata.searchQuery
        val found = if (words != null) library?.spoken(words) else library?.queue(asked.mediaId)
        return found?.takeIf { it.tracks.isNotEmpty() }
    }
}

/** One page of [entries], as the car asks for them. */
private fun paged(
    context: Context,
    entries: List<CarEntry>,
    page: Int,
    pageSize: Int,
    params: LibraryParams?,
): LibraryResult<ImmutableList<MediaItem>> {
    val from = (page.toLong() * pageSize).coerceAtMost(entries.size.toLong()).toInt()
    val shown = entries.drop(from).take(pageSize)
    return LibraryResult.ofItemList(ImmutableList.copyOf(shown.map { it.toMediaItem(context) }), params)
}
