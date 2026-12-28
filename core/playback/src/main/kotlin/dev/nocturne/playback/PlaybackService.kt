@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback

import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import dev.nocturne.library.browse.ArtistSeparators
import dev.nocturne.library.browse.withSplitArtists
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.playback.car.CarLibraries
import dev.nocturne.playback.car.LibraryCallback
import dev.nocturne.playback.car.answer
import dev.nocturne.playback.engine.LoudnessBook
import dev.nocturne.playback.engine.playerEngine
import dev.nocturne.playback.history.PlayRecorder
import dev.nocturne.playback.lastfm.Scrobbler
import dev.nocturne.playback.log.EventLog
import dev.nocturne.playback.log.PlayerLog
import dev.nocturne.playback.log.watchScreen
import dev.nocturne.playback.queue.QueueRepository
import dev.nocturne.playback.queue.RoomQueueStore
import dev.nocturne.playback.sleep.SleepDriver
import dev.nocturne.playback.wake.ACTION_CONNECTED
import dev.nocturne.playback.wake.CarLink
import dev.nocturne.playback.wake.CarNotifications
import dev.nocturne.playback.wake.holdForeground
import dev.nocturne.playback.wake.playOnceHeard
import dev.nocturne.playback.widget.FROM_NOTIFICATION
import dev.nocturne.playback.widget.WidgetUpdater
import dev.nocturne.playback.widget.openApp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The playback service shell: a thin
 * lifecycle shell — the MediaSession owns the player; queue persistence rides
 * [PlayerQueueSync]; UI talks through MediaController/Session only.
 */
class PlaybackService : MediaLibraryService() {
    private var mediaSession: MediaLibrarySession? = null
    private var queueSync: PlayerQueueSync? = null
    private var unwatchSettings: (() -> Unit)? = null
    private var scrobbler: Scrobbler? = null
    private var widgets: WidgetUpdater? = null
    private var sleeper: SleepDriver? = null
    private var history: PlayRecorder? = null
    private var art: SessionArt? = null
    private var stalls: StallGuard? = null
    private var unwatchScreen: (() -> Unit)? = null

    private val loudness = LoudnessBook()

    /** Done once the saved queue is back in the player. */
    private val restored = CompletableDeferred<Unit>()
    private val libraryScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        val store = ReplayGainStore(this)
        loudness.settings = store.load()
        unwatchSettings = store.watch { loudness.settings = it }
        val engine = playerEngine(this, loudness)
        val player = engine.player
        EventLog.note("Playback service started")
        player.addListener(PlayerLog(player))
        unwatchScreen = watchScreen(this)
        player.addListener(PlayFailures(this, player))
        stalls = StallGuard(this, player, queueScope).also(player::addListener)
        val playback = PlaybackStore(this)
        val outward = SessionPlayer(player, queueScope, playback::load)
        val button = HeadsetButton(queueScope, outward) { playback.load().headsetPresses }
        val car = CarLibraries.create?.invoke(applicationContext)
        val callback =
            LibraryCallback(this, libraryScope, car, button) {
                queueScope.answer {
                    restored.await()
                    resumption(outward)
                }
            }
        val session = MediaLibrarySession.Builder(this, outward, callback)
        // Without this a tap on the player's notification does nothing.
        openApp(this, FROM_NOTIFICATION)?.let(session::setSessionActivity)
        session.setBitmapLoader(SessionArt(this).also { art = it })
        mediaSession = session.build()
        setMediaNotificationProvider(CarNotifications(DefaultMediaNotificationProvider(this), ::redraw))

        val artists = ArtistSeparators(this).also { it.applyMark() }
        val dao = LibraryDatabase.getInstance(this).dao()
        val tidy = QueueTidy(player).also(player::addListener)
        libraryScope.launch { tidy.follow(dao.observeAllByTitle(), loudness::update) }
        queueSync =
            PlayerQueueSync(
                player = player,
                repository = QueueRepository(RoomQueueStore(dao)),
                resolveTracks = { ids ->
                    withSplitArtists(ids.chunked(SQL_CHUNK).flatMap { dao.byIds(it) }, artists.load())
                },
                scope = queueScope,
            )
        // Its sends outlive the service, so the last song of a session still goes.
        scrobbler = Scrobbler(this, player, queueScope).also { it.start() }
        widgets = WidgetUpdater(this, outward, queueScope).also(outward::addListener)
        val plays = LibraryDatabase.getInstance(this).plays()
        history = PlayRecorder(this, player, queueScope, plays).also { it.start() }
        sleeper = SleepDriver(engine, queueScope)
        queueScope.launch {
            try {
                queueSync?.restore()
            } finally {
                restored.complete(Unit)
            }
        }
        CarLink.watcher = ::redraw
    }

    /**
     * A play button or a Bluetooth connection may start the app with no screen:
     * show a notice at once, then act when the queue is back.
     */
    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val session = mediaSession
        val connected = intent?.action == ACTION_CONNECTED
        val cold = intent?.action == Intent.ACTION_MEDIA_BUTTON && session?.player?.mediaItemCount == 0
        if (session != null && (connected || cold)) {
            if (!session.player.isPlaying) holdForeground(this)
            if (connected) CarLink.set(true)
            queueScope.launch { woken(session, connected) }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    /** Kept in the foreground while a car is showing the queue, so it stays there when paused. */
    override fun onUpdateNotification(
        session: MediaSession,
        startInForegroundRequired: Boolean,
    ) {
        val shown = CarLink.connected && session.player.mediaItemCount > 0
        super.onUpdateNotification(session, startInForegroundRequired || shown)
    }

    private suspend fun woken(
        session: MediaSession,
        connected: Boolean,
    ) {
        restored.await()
        val player = session.player
        if (player.mediaItemCount == 0) {
            CarLink.set(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            // A session just added draws its own notice once it can; asked any
            // sooner it takes the one already there away.
            if (isSessionAdded(session)) redraw() else addSession(session)
            if (!connected) return
            val play = PlaybackStore(this).load().onConnect == OnConnect.Play
            if (play && !player.isPlaying) playOnceHeard(this, player)
        }
    }

    private fun redraw() {
        mediaSession?.let { onUpdateNotification(it, it.player.playWhenReady) }
    }

    /** What the play button of a car or headset carries on with. */
    private fun resumption(player: Player): MediaSession.MediaItemsWithStartPosition {
        check(player.mediaItemCount > 0) { "Nothing to carry on with" }
        val items = List(player.mediaItemCount, player::getMediaItemAt)
        return MediaSession.MediaItemsWithStartPosition(items, player.currentMediaItemIndex, player.currentPosition)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        EventLog.note("App swiped away")
        val player = mediaSession?.player
        val idle = player == null || !player.playWhenReady && !CarLink.connected
        if (idle || player?.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        CarLink.watcher = null
        queueSync?.stop()
        scrobbler?.stop()
        widgets?.stop()
        sleeper?.stop()
        stalls?.stop()
        unwatchScreen?.invoke()
        EventLog.note("Playback service stopped")
        history?.stop()
        unwatchSettings?.invoke()
        libraryScope.cancel()
        art?.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private companion object {
        const val SQL_CHUNK = 900

        /** Process-lifetime, not cancelled with the service: the final queue save must finish. */
        val queueScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    }
}
