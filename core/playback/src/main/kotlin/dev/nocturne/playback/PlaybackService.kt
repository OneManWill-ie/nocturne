@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback

import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import dev.nocturne.library.browse.ArtistSeparators
import dev.nocturne.library.browse.withSplitArtists
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.playback.car.CarLibraries
import dev.nocturne.playback.car.LibraryCallback
import dev.nocturne.playback.history.PlayRecorder
import dev.nocturne.playback.lastfm.Scrobbler
import dev.nocturne.playback.queue.QueueRepository
import dev.nocturne.playback.queue.RoomQueueStore
import dev.nocturne.playback.sleep.SleepDriver
import dev.nocturne.playback.widget.FROM_NOTIFICATION
import dev.nocturne.playback.widget.WidgetUpdater
import dev.nocturne.playback.widget.openApp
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

    private val loudness = LoudnessBook()
    private val libraryScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        val store = ReplayGainStore(this)
        loudness.settings = store.load()
        unwatchSettings = store.watch { loudness.settings = it }
        val player =
            ExoPlayer.Builder(this, GainRenderersFactory(this, loudness))
                .setMediaSourceFactory(DefaultMediaSourceFactory(this, extractors()))
                // true = ExoPlayer manages audio focus for us
                .setAudioAttributes(MUSIC_ATTRIBUTES, true)
                .setHandleAudioBecomingNoisy(true)
                // A car's or headset's wind buttons move ten seconds either way.
                .setSeekBackIncrementMs(WIND_MS)
                .setSeekForwardIncrementMs(WIND_MS)
                .build()
        // The next song is opened ahead, so skipping to it needn't wait for the file.
        player.preloadConfiguration = ExoPlayer.PreloadConfiguration(PRELOAD_NEXT_US)
        player.addListener(PlayFailures(this, player))
        val playback = PlaybackStore(this)
        val outward = SessionPlayer(player, queueScope, playback::load)
        val button = HeadsetButton(queueScope, outward) { playback.load().headsetPresses }
        val car = CarLibraries.create?.invoke(applicationContext)
        val callback = LibraryCallback(this, libraryScope, car, button)
        val session = MediaLibrarySession.Builder(this, outward, callback)
        // Without this a tap on the player's notification does nothing.
        openApp(this, FROM_NOTIFICATION)?.let(session::setSessionActivity)
        session.setBitmapLoader(SessionArt(this).also { art = it })
        mediaSession = session.build()

        val artists = ArtistSeparators(this).also { it.applyMark() }
        val dao = LibraryDatabase.getInstance(this).dao()
        libraryScope.launch { dao.observeAllByTitle().collect(loudness::update) }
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
        sleeper = SleepDriver(player, queueScope)
        queueScope.launch { queueSync?.restore() }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        queueSync?.stop()
        scrobbler?.stop()
        widgets?.stop()
        sleeper?.stop()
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
        const val WIND_MS = 10_000L

        /** How much of the next song is read before it is its turn. */
        const val PRELOAD_NEXT_US = 10_000_000L

        /** Process-lifetime, not cancelled with the service: the final queue save must finish. */
        val queueScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

        val MUSIC_ATTRIBUTES: AudioAttributes =
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()
    }
}

/** Media3's readers, and ours for AIFF. */
private fun extractors(): ExtractorsFactory =
    ExtractorsFactory {
        val usual = DefaultExtractorsFactory().createExtractors()
        Array(usual.size + 1) { if (it == 0) AiffExtractor() else usual[it - 1] }
    }
