package dev.nocturne.playback.history

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.Player
import dev.nocturne.library.db.PlayDao
import dev.nocturne.playback.lastfm.Listen
import dev.nocturne.playback.lastfm.ListenFeed
import dev.nocturne.playback.lastfm.ListenTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Notes down each song [player] plays enough of. */
class PlayRecorder(
    context: Context,
    player: Player,
    scope: CoroutineScope,
    dao: PlayDao,
) {
    private val store = PlayHistoryStore(context)
    private val tracker =
        ListenTracker(
            elapsed = SystemClock::elapsedRealtime,
            now = System::currentTimeMillis,
            counts = { duration, played -> countsAsPlay(duration, played, store.load().percent) },
            // Only the file matters here; it travels as the title.
            onListen = { heard -> note(scope, dao, heard.title) },
        )
    private val feed =
        ListenFeed(player, tracker, listenFor = { item ->
            item.localConfiguration?.uri?.path?.let { Listen("", it, null, 0, 0) }
        })

    private fun note(
        scope: CoroutineScope,
        dao: PlayDao,
        path: String,
    ) {
        scope.launch(Dispatchers.IO) { dao.played(path, System.currentTimeMillis()) }
    }

    fun start() = feed.start()

    fun stop() = feed.stop()
}
