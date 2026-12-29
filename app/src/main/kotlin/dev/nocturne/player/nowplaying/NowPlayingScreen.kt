package dev.nocturne.player.nowplaying

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.shuffleQueue
import dev.nocturne.player.art.AlbumArt
import dev.nocturne.player.art.PagedBackdrop
import dev.nocturne.player.art.coverPose
import dev.nocturne.player.art.pose
import dev.nocturne.player.library.TrackActions
import dev.nocturne.player.lyrics.CoverOrLyrics
import dev.nocturne.player.lyrics.LyricDrafts
import dev.nocturne.player.lyrics.LyricSettings
import dev.nocturne.player.lyrics.LyricsCover
import dev.nocturne.player.lyrics.SaveLyricsButton
import dev.nocturne.player.lyrics.rememberInstrumental
import dev.nocturne.player.lyrics.rememberLyricSettings
import dev.nocturne.player.queue.QueueUndo
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.LocalAppearance
import dev.nocturne.player.ui.StarBar

/** Single artwork-led screen (spec-ui §2). Its vertical drags belong to the sheet. */
@Suppress("LongParameterList")
@Composable
fun NowPlayingScreen(
    player: Player,
    nowPlaying: NowPlaying,
    byId: Map<String, TrackEntity>,
    actions: TrackActions,
    onClose: () -> Unit,
    onShowQueue: () -> Unit,
    onArtist: (TrackEntity) -> Unit,
    onInfo: (TrackEntity) -> Unit,
    onAlbum: (TrackEntity) -> Unit,
    onMenu: (TrackEntity) -> Unit,
    /** The menu in the corner, about where the song belongs. */
    onMore: (TrackEntity) -> Unit,
    /** Saves the song's lyrics, asking whatever needs to be asked first. */
    onAskSave: (TrackEntity) -> Unit,
    /** The library's albums, for the album buttons to move through. */
    albums: List<TrackGroup>,
) {
    val track = byId[nowPlaying.mediaId]
    val pager = rememberTrackPager(nowPlaying)
    val onTitles = remember { MutableInteractionSource() }
    val buttons = rememberRowButtons()
    val saved = rememberLyricSettings()
    // Without its button there would be no way to put lyrics away, so they only
    // show while there is something on trial.
    val onTrial = track != null && LyricDrafts.of(track.path) != null
    val lyrics = if (NowButton.Lyrics in buttons || onTrial) saved else saved.copy(shown = false)
    val parts =
        PlayerParts(
            onClose = onClose,
            onMore = { track?.let(onMore) },
            save = { track?.takeIf { lyrics.shown }?.let { SaveLyricsButton(it, onAskSave) } },
            cover = { modifier ->
                TrackPager(player, nowPlaying, modifier, { pose(coverPose(it)) }, pager, onTitles) { mediaId ->
                    CoverSquare { square ->
                        val song = byId[mediaId]
                        val path = song?.path
                        CoverOrLyrics(
                            path,
                            lyrics,
                            square,
                            cover = { Cover(path, onShowQueue) { byId[mediaId]?.let(onMenu) } },
                        ) {
                            LyricsCover(song, player, mediaId == nowPlaying.mediaId, lyrics, Modifier.fillMaxSize())
                        }
                    }
                }
            },
            titles = { gap ->
                Titles(
                    nowPlaying,
                    onArtist = { track?.let(onArtist) },
                    onAlbum = { track?.let(onAlbum) },
                    topGap = gap,
                    // Swiping the names changes song, as swiping the cover does.
                    modifier = Modifier.turnsPages(pager, onTitles),
                )
            },
            controls = { info ->
                SeekBar(player)
                Transport(player, nowPlaying.isPlaying, byId, albums)
                if (track != null && LocalAppearance.current.stars) {
                    StarBar(rating = track.rating, onRate = { actions.rate(track, it) })
                }
                val mode = nowPlaying.repeatMode
                ButtonRow(buttons) { RowButton(it, player, mode, track, byId, actions, saved, onShowQueue) }
                if (info) InfoLine(player, track, byId, onInfo, onShowQueue)
            },
        )
    Box(modifier = Modifier.fillMaxSize()) {
        PagedBackdrop(pager) { page ->
            if (page in 0 until player.mediaItemCount) byId[player.getMediaItemAt(page).mediaId]?.path else null
        }
        PlayerLayout(parts, Edge)
    }
}

/** The square in the middle of a pager page that the cover or the lyrics fill. */
@Composable
private fun CoverSquare(content: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = Edge), Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        content(Modifier.size(side).aspectRatio(1f).clip(RoundedCornerShape(CoverCorner)))
    }
}

/** The picture itself; tapping it opens the queue, holding it the song's menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Cover(
    path: String?,
    onTap: () -> Unit,
    onHold: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sidePx = with(LocalDensity.current) { maxWidth.roundToPx() }
        val touches = Modifier.fillMaxSize().combinedClickable(onClick = onTap, onLongClick = onHold)
        AlbumArt(path, sidePx, CoverCorner, touches)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class) // thumb and track slots; long press
@Composable
private fun SeekBar(player: Player) {
    val progress by rememberBarProgress(player)
    // While dragging, the thumb follows the finger rather than the player.
    var dragged by remember { mutableStateOf<Float?>(null) }
    val fraction = dragged ?: progress.fraction
    Slider(
        value = fraction,
        onValueChange = { dragged = it },
        onValueChangeFinished = {
            dragged?.let { player.seekTo((it * progress.durationMs).toLong()) }
            dragged = null
        },
        thumb = { Box(Modifier.size(Thumb).background(MaterialTheme.colorScheme.primary, CircleShape)) },
        track = {
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(TrackLine),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        },
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val shown = (fraction * progress.durationMs).toLong()
        // Held, the time gone by takes the song back to its start.
        Text(
            formatTime(shown),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.combinedClickable(onClick = {}, onLongClick = { player.seekTo(0) }),
        )
        Text(formatTime(progress.durationMs), style = MaterialTheme.typography.labelMedium)
    }
}

/** The chosen buttons, spread across. */
@Composable
private fun ButtonRow(
    buttons: List<NowButton>,
    button: @Composable (NowButton) -> Unit,
) {
    Row(Modifier.widthIn(max = UtilitiesWidth).fillMaxWidth(), Arrangement.SpaceEvenly) {
        for (one in buttons) button(one)
    }
    Spacer(Modifier.height(InfoGap))
}

@Suppress("LongParameterList") // what any of the buttons needs
@Composable
private fun RowButton(
    button: NowButton,
    player: Player,
    repeatMode: Int,
    track: TrackEntity?,
    byId: Map<String, TrackEntity>,
    actions: TrackActions,
    lyrics: LyricSettings,
    onShowQueue: () -> Unit,
) {
    when (button) {
        // Shuffle here reorders the whole queue around the current track.
        NowButton.Shuffle ->
            IconButton(onClick = {
                QueueUndo.note(player)
                player.shuffleQueue(wholeQueue = true) { byId[it.toString()] }
            }) {
                Icon(Glyphs.Shuffle, contentDescription = "Shuffle")
            }
        NowButton.Repeat -> RepeatButton(player, repeatMode)
        NowButton.Favorite -> if (track != null) FavoriteButton(track, actions.setFavorite)
        NowButton.Lyrics -> LyricsButton(lyrics, rememberInstrumental(track?.path, lyrics))
        NowButton.Queue ->
            IconButton(onClick = onShowQueue) { Icon(Glyphs.Queue, contentDescription = "Queue") }
        NowButton.Sleep -> SleepButton()
    }
}

private val Edge = 20.dp
private val UtilitiesWidth = 380.dp
private val CoverCorner = 16.dp
private val InfoGap = 8.dp
private val Thumb = 14.dp
private val TrackLine = 4.dp
