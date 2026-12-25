package dev.nocturne.playback.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.media3.common.Player
import androidx.media3.common.util.Util
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/** Keeps the widgets in step with [player]: pushed on each change, never polled. */
class WidgetUpdater(
    context: Context,
    private val player: Player,
    scope: CoroutineScope,
) : Player.Listener {
    private val context = context.applicationContext
    private val store = WidgetStore(context)

    // One drawing at a time, and only of the newest state, so quick skips don't queue up.
    private val drawing = Latest<WidgetState>(CoroutineScope(scope.coroutineContext + Dispatchers.IO), ::draw)

    private var coverPath: String? = null
    private var cover: Bitmap? = null

    override fun onEvents(
        player: Player,
        events: Player.Events,
    ) {
        val relevant =
            events.containsAny(
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_MEDIA_METADATA_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED,
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_TIMELINE_CHANGED,
            )
        if (relevant) drawing.offer(current())
    }

    /** The player is going: what it was on stays, shown as stopped. */
    fun stop() {
        player.removeListener(this)
        if (player.mediaItemCount > 0) drawing.offer(current().copy(playing = false))
        drawing.close()
    }

    private fun current(): WidgetState {
        val item = player.currentMediaItem
        return widgetState(
            title = item?.mediaMetadata?.title?.toString(),
            artist = item?.mediaMetadata?.artist?.toString(),
            playing = !Util.shouldShowPlayButton(player),
            path = item?.localConfiguration?.uri?.path,
            place = queuePlace(player.currentMediaItemIndex, player.mediaItemCount),
        )
    }

    private fun draw(state: WidgetState) {
        store.save(state)
        if (!hasWidgets(context)) return
        // Play and pause redraw often; the cover is only read when the song changes.
        if (state.path != coverPath) {
            cover = widgetCover(state.path)
            coverPath = state.path
        }
        showOnWidgets(context, state, cover)
    }
}
