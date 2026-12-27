package dev.nocturne.player.nowplaying

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.art.AlbumArt
import dev.nocturne.player.library.MarkedTitle
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.SheetState
import dev.nocturne.player.ui.isWide
import dev.nocturne.player.ui.sheetDrag

/** The persistent bar: tap or swipe up for Now Playing, swipe sideways to change track. */
@Composable
fun MiniPlayer(
    player: Player,
    nowPlaying: NowPlaying,
    byId: Map<String, TrackEntity>,
    sheet: SheetState,
) {
    Surface(
        // Lets a little of the backdrop through.
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = BAR_ALPHA),
        shape = RoundedCornerShape(topStart = Corner, topEnd = Corner),
    ) {
        Column(modifier = Modifier.sheetDrag(sheet).navigationBarsPadding().clickable { sheet.show(true) }) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = Gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackPager(player, nowPlaying, Modifier.weight(1f)) { mediaId ->
                    // The player's own names stand in for a song the library has since lost.
                    Page(byId[mediaId], nowPlaying.takeIf { it.mediaId == mediaId })
                }
                IconButton(onClick = { if (nowPlaying.isPlaying) player.pause() else player.play() }) {
                    Icon(
                        if (nowPlaying.isPlaying) Glyphs.Pause else Glyphs.Play,
                        contentDescription = if (nowPlaying.isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(Control),
                    )
                }
                IconButton(onClick = { player.seekToNextMediaItem() }) {
                    Icon(Glyphs.Next, contentDescription = "Next", modifier = Modifier.size(Control))
                }
            }
            ProgressLine(player)
        }
    }
}

@Composable
private fun Page(
    track: TrackEntity?,
    playing: NowPlaying?,
) {
    Row(
        // Thinner on its side, where height is short.
        modifier = Modifier.fillMaxWidth().padding(horizontal = Gap, vertical = if (isWide()) WideGap else Gap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Gap),
    ) {
        val art = if (isWide()) WideArt else Art
        val artPx = with(LocalDensity.current) { art.roundToPx() }
        AlbumArt(path = track?.path, sizePx = artPx, corner = ArtCorner, modifier = Modifier.size(art))
        Column(modifier = Modifier.weight(1f)) {
            val title = track?.title ?: playing?.title.orEmpty()
            MarkedTitle(track?.path, title) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = it,
                )
            }
            Text(
                text = displayArtist(track?.artist ?: playing?.artist),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** On its own so the position ticking redraws only this line. */
@Composable
private fun ProgressLine(player: Player) {
    // Read only as the bar is drawn, so gliding doesn't recompose anything.
    val progress = rememberBarProgress(player)
    LinearProgressIndicator(
        progress = { progress.value.fraction },
        modifier = Modifier.fillMaxWidth().padding(horizontal = Gap).height(Line),
        drawStopIndicator = {},
    )
}

private const val BAR_ALPHA = 0.8f
private val Art = 48.dp
private val WideArt = 36.dp
private val WideGap = 4.dp
private val ArtCorner = 8.dp
private val Control = 28.dp
private val Corner = 16.dp
private val Gap = 12.dp
private val Line = 2.dp
