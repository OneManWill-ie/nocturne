@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.player

import android.app.SearchManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dev.nocturne.library.browse.ArtistSeparators
import dev.nocturne.library.browse.withSplitArtists
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.scan.isInside
import dev.nocturne.playback.PlaybackService
import dev.nocturne.playback.keepInQueue
import dev.nocturne.player.files.AllFilesPrompt
import dev.nocturne.player.files.LibraryKeeper
import dev.nocturne.player.files.Scans
import dev.nocturne.player.files.WriteGate
import dev.nocturne.player.library.AppLibrary
import dev.nocturne.player.library.LibraryScan
import dev.nocturne.player.library.RatingSaver
import dev.nocturne.player.library.TrackActions
import dev.nocturne.player.library.setInFavorites
import dev.nocturne.player.logos.LogoShelf
import dev.nocturne.player.nowplaying.NowPlaying
import dev.nocturne.player.nowplaying.shownArtistMark
import dev.nocturne.player.pictures.PictureAssigner
import dev.nocturne.player.pictures.PictureShelf
import dev.nocturne.player.playlists.PlaylistShelf
import dev.nocturne.player.ui.NocturneTheme
import dev.nocturne.player.update.UpdateNudge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * M3: library browse + queue persistence. The UI is a session client (D9);
 * the service owns the player and the queue sync (PlayerQueueSync).
 */
class MainActivity : ComponentActivity() {
    private val controllerState = mutableStateOf<MediaController?>(null)
    private val tracksState = mutableStateOf<List<TrackEntity>?>(null)
    private var controllerFuture: ListenableFuture<MediaController>? = null

    // What was said, until there is a player to hand it to.
    private var asked: String? = null
    private val playAsked: (MediaController) -> Unit = { player ->
        asked?.let {
            player.playSpoken(it)
            openRequest.value = openRequest.value.next(Landing.NowPlaying)
        }
        asked = null
    }

    // Changes when something outside asks for a page.
    private val openRequest = mutableStateOf(OpenRequest())
    private val dao get() = LibraryDatabase.getInstance(applicationContext).dao()
    private val preferences get() = getSharedPreferences("library", MODE_PRIVATE)
    private val keeper: LibraryKeeper = LibraryKeeper(this, ::onFolderChanged)
    private val writeGate = WriteGate(this)
    private val shelf = PlaylistShelf(this, writeGate) { keeper.musicDir.toPath() }
    private val pictures = PictureAssigner(this, writeGate) { keeper.musicDir.path }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        shownArtistMark = ArtistSeparators(this).applyMark()
        setContent {
            NocturneTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    // Null until the database has answered, so "no music" never flashes up.
                    val tracks = tracksState.value ?: return@Surface
                    NocturneApp(
                        opening = openRequest.value,
                        controller = controllerState.value,
                        tracks = tracks,
                        library =
                            AppLibrary(
                                scan =
                                    LibraryScan(
                                        keeper.isScanning,
                                        keeper::rescan,
                                        keeper.status,
                                        keeper::dismissStatus,
                                    ),
                                chooseFolder = keeper::chooseFolder,
                                track = TrackActions(::setFavorite, ::rate),
                                playlists = shelf,
                                pictures = pictures,
                                musicRoot = keeper.musicDir.path,
                            ),
                    )
                    writeGate.Prompt()
                    UpdateNudge()
                    pictures.Prompt()
                    AllFilesPrompt(hasLibrary = tracks.isNotEmpty() || keeper.status != null)
                }
            }
        }
        if (savedInstanceState == null) takeRequest(intent)
        buildController()
        observeTracks()
        keeper.checkOnStart()
        keeper.keepFresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeRequest(intent)
    }

    private fun takeRequest(intent: Intent?) {
        // "Play ... on Nocturne", said to the phone.
        if (intent?.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
            asked = intent.getStringExtra(SearchManager.QUERY).orEmpty()
            controllerState.value?.let(playAsked)
        }
        LandingStore(this).asked(intent)?.let { openRequest.value = openRequest.value.next(it) }
    }

    override fun onResume() {
        super.onResume()
        // The files may have been edited while we were away.
        if (shelf.playlists != null) shelf.reload()
        LogoShelf.changed()
        PictureShelf.changed()
    }

    override fun onDestroy() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        controllerState.value = null
        super.onDestroy()
    }

    private fun buildController() {
        lifecycleScope.launch {
            val token =
                SessionToken(
                    this@MainActivity,
                    ComponentName(this@MainActivity, PlaybackService::class.java),
                )
            val future = MediaController.Builder(this@MainActivity, token).buildAsync()
            controllerFuture = future
            future.addListener(
                {
                    if (!future.isCancelled) controllerState.value = future.get().also(playAsked)
                },
                ContextCompat.getMainExecutor(this@MainActivity),
            )
        }
    }

    private fun observeTracks() {
        // A sync brings playlists too, and songs a list had been missing.
        lifecycleScope.launch {
            snapshotFlow { Scans.looks }.drop(1).collect { if (shelf.playlists != null) shelf.reload() }
        }
        lifecycleScope.launch {
            combine(dao.observeAllByTitle(), ArtistSeparators(this@MainActivity).changes(), ::withSplitArtists)
                .flowOn(Dispatchers.Default)
                .collect { tracksState.value = it }
        }
    }

    private fun onFolderChanged() {
        shelf.forget()
        val folder = keeper.musicDir.path
        val staying = tracksState.value.orEmpty().filter { isInside(it.path, folder) }
        controllerState.value?.keepInQueue(staying.associateBy { it.id })
    }

    private fun rate(
        track: TrackEntity,
        stars: Int,
    ) {
        writeGate.run(
            reason = "To save ratings into your music files, where other players can see them,",
            declineLabel = "Keep in app only",
            mayAsk = !preferences.getBoolean(RATINGS_IN_APP_KEY, false),
        ) { allowed ->
            // Declined once: don't ask again for every star.
            if (!allowed) preferences.edit().putBoolean(RATINGS_IN_APP_KEY, true).apply()
            RatingSaver.save(this, track, stars, intoFile = allowed)
        }
    }

    private fun setFavorite(
        tracks: List<TrackEntity>,
        favorite: Boolean,
    ) {
        if (shelf.favoritesKey == null) {
            lifecycleScope.launch { tracks.forEach { dao.setFavorite(it.id, favorite) } }
        } else if (!shelf.setInFavorites(tracks, favorite)) {
            val message = "Your favourites playlist can't be found. Choose it again in Settings."
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }
}

/** The service finds the songs the words mean. */
private fun MediaController.playSpoken(words: String) {
    val said = MediaItem.RequestMetadata.Builder().setSearchQuery(words).build()
    setMediaItem(MediaItem.Builder().setRequestMetadata(said).build())
    prepare()
    play()
}

private const val RATINGS_IN_APP_KEY = "ratings_in_app_only"
