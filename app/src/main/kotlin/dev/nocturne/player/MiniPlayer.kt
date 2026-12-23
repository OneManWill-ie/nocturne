package dev.nocturne.player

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

/** The persistent bar: tap opens Now Playing, swiping the title changes track. */
@Composable
fun MiniPlayer(
    player: Player,
    nowPlaying: NowPlaying,
    artPath: String?,
    onOpen: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = Corner, topEnd = Corner),
    ) {
        Column(modifier = Modifier.navigationBarsPadding().clickable(onClick = onOpen)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(Gap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Gap),
            ) {
                val artPx = with(LocalDensity.current) { Art.roundToPx() }
                AlbumArt(path = artPath, sizePx = artPx, corner = ArtCorner, modifier = Modifier.size(Art))
                Titles(player, nowPlaying, Modifier.weight(1f))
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
            val progress = rememberProgress(player)
            LinearProgressIndicator(
                progress = { progress.fraction },
                modifier = Modifier.fillMaxWidth().padding(horizontal = Gap).height(Line),
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun Titles(
    player: Player,
    nowPlaying: NowPlaying,
    modifier: Modifier,
) {
    Column(modifier = modifier.swipeTracks(player)) {
        Text(
            text = nowPlaying.title ?: "Not playing",
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = displayArtist(nowPlaying.artist),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val Art = 48.dp
private val ArtCorner = 8.dp
private val Control = 28.dp
private val Corner = 16.dp
private val Gap = 12.dp
private val Line = 2.dp
