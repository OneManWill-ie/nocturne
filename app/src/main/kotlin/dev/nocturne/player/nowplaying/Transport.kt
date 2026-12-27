package dev.nocturne.player.nowplaying

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumKey
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.Spot
import dev.nocturne.playback.albumStep
import dev.nocturne.playback.wound
import dev.nocturne.player.queue.playAll
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.isWide

/** One round button: how big, what is drawn on it and what a screen reader calls it. */
private class Round(
    val size: Dp,
    val glyph: ImageVector,
    val glyphSize: Dp,
    val label: String,
)

/**
 * Round buttons, biggest in the middle: play, the songs either side of it and,
 * if wanted, the albums at the ends.
 */
@Composable
fun Transport(
    player: Player,
    isPlaying: Boolean,
    byId: Map<String, TrackEntity>,
    albums: List<TrackGroup>,
) {
    val context = LocalContext.current
    val choices = remember(context) { TransportStore(context).load() }
    val step = choices.windSpeed * WIND_EVERY_MS
    val back = rememberHold(choices.skipWinds, WIND_EVERY_MS) { wind(player, byId, -step) }
    val forward = rememberHold(choices.skipWinds, WIND_EVERY_MS) { wind(player, byId, step) }
    val stop =
        rememberHold(choices.playStops, everyMs = null) {
            player.pause()
            player.seekTo(0)
        }
    val edge = if (isWide()) WideEdge else Edge
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = edge), Alignment.Center) {
        val inner = SkipButton * 2 + PlayButton + Gap * 2
        val wanted = if (choices.albumButtons) inner + AlbumButton * 2 + Gap * 2 else inner
        // Shrunk together on a screen too narrow for them.
        val scale = minOf(1f, maxWidth / wanted)

        fun round(
            size: Dp,
            glyph: ImageVector,
            glyphSize: Dp,
            label: String,
        ) = Round(size * scale, glyph, glyphSize * scale, label)

        Row(
            horizontalArrangement = Arrangement.spacedBy(Gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val circles = choices.circles
            if (choices.albumButtons) {
                val look = round(AlbumButton, Glyphs.PreviousAlbum, AlbumGlyph, "Previous album")
                RoundButton(look, circles) { skipAlbum(player, byId, albums, forward = false) }
            }
            RoundButton(round(SkipButton, Glyphs.Rewind, SkipGlyph, "Previous"), circles, back.source) {
                back.tap { player.seekToPrevious() }
            }
            val glyph = if (isPlaying) Glyphs.Pause else Glyphs.Play
            val label = if (isPlaying) "Pause" else "Play"
            RoundButton(round(PlayButton, glyph, PlayGlyph, label), circles, stop.source) {
                stop.tap { if (isPlaying) player.pause() else player.play() }
            }
            RoundButton(round(SkipButton, Glyphs.FastForward, SkipGlyph, "Next"), circles, forward.source) {
                forward.tap { player.seekToNextMediaItem() }
            }
            if (choices.albumButtons) {
                val look = round(AlbumButton, Glyphs.NextAlbum, AlbumGlyph, "Next album")
                RoundButton(look, circles) { skipAlbum(player, byId, albums, forward = true) }
            }
        }
    }
}

@Composable
private fun RoundButton(
    look: Round,
    circle: Boolean,
    source: MutableInteractionSource? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(look.size)
                .clip(CircleShape)
                .background(if (circle) Color.Black else Color.Transparent)
                .clickable(source, LocalIndication.current, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            look.glyph,
            contentDescription = look.label,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(look.glyphSize),
        )
    }
}

/**
 * To another album in the queue. A queue that is all one album moves on to the
 * library's album either side of it instead, so the button is never a dead end.
 */
private fun skipAlbum(
    player: Player,
    byId: Map<String, TrackEntity>,
    albums: List<TrackGroup>,
    forward: Boolean,
) {
    val queued =
        List(player.mediaItemCount) { index ->
            byId[player.getMediaItemAt(index).mediaId]?.let { albumKey(it) ?: it.folder }.orEmpty()
        }
    val current = player.currentMediaItemIndex
    val spot = albumStep(queued, current, forward)
    if (spot != null) {
        player.seekTo(spot, 0)
    } else if (queued.distinct().size == 1) {
        val at = albums.indexOfFirst { it.key == queued[current] }
        if (at >= 0) albums.getOrNull(at + if (forward) 1 else -1)?.let { player.playAll(it.tracks, 0) }
    }
}

private fun wind(
    player: Player,
    byId: Map<String, TrackEntity>,
    deltaMs: Long,
) {
    val current = player.currentMediaItemIndex
    val spot =
        wound(
            Spot(current, player.currentPosition),
            deltaMs,
            next = player.nextMediaItemIndex.takeIf { it != C.INDEX_UNSET },
            previous = player.previousMediaItemIndex.takeIf { it != C.INDEX_UNSET },
        ) { index ->
            if (index == current) {
                player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
            } else {
                byId[player.getMediaItemAt(index).mediaId]?.durationMs ?: 0L
            }
        }
    player.seekTo(spot.index, spot.positionMs)
}

private const val WIND_EVERY_MS = 200L
private val Edge = 14.dp
private val WideEdge = 4.dp
private val Gap = 3.dp
private val AlbumButton = 44.dp
private val SkipButton = 60.dp
private val PlayButton = 86.dp
private val AlbumGlyph = 28.dp
private val SkipGlyph = 34.dp
private val PlayGlyph = 60.dp
