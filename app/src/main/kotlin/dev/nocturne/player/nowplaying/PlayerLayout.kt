@file:Suppress("MatchingDeclarationName") // the parts and where they go

package dev.nocturne.player.nowplaying

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nocturne.player.art.bleed
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.isWide

/** What Now Playing is made of, to be set out to suit the screen. */
class PlayerParts(
    val onClose: () -> Unit,
    val onMore: () -> Unit,
    /** Sits beside the menu when there is something to save. */
    val save: @Composable () -> Unit,
    /** The cover or lyrics, filling what it is given. */
    val cover: @Composable (Modifier) -> Unit,
    /** The song's names, under [Dp] of space. */
    val titles: @Composable (Dp) -> Unit,
    /** Everything from the seek bar down; false leaves out the format line. */
    val controls: @Composable ColumnScope.(info: Boolean) -> Unit,
)

/** Upright: the cover over the controls. On its side: the cover to their left. */
@Composable
fun PlayerLayout(
    parts: PlayerParts,
    edge: Dp,
) {
    val screen = Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = edge)
    if (isWide()) {
        Row(screen) {
            parts.cover(Modifier.weight(1f).fillMaxHeight().padding(vertical = WideEdge))
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                // The format line is the first thing a short screen can do without.
                val info = maxHeight >= RoomForInfo
                Column(
                    Modifier.fillMaxSize(),
                    Arrangement.Center,
                    Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        CloseButton(parts.onClose)
                        Column(Modifier.weight(1f)) { parts.titles(0.dp) }
                        parts.save()
                        MoreButton(parts.onMore)
                    }
                    parts.controls(this, info)
                }
            }
        }
    } else {
        Column(screen, horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                CloseButton(parts.onClose)
                Spacer(Modifier.weight(1f))
                parts.save()
                MoreButton(parts.onMore)
            }
            // Edge to edge, so a tilted cover isn't cut off at the page's margins.
            parts.cover(Modifier.weight(1f).bleed(edge))
            parts.titles(TallGap)
            parts.controls(this, true)
        }
    }
}

@Composable
private fun CloseButton(onClose: () -> Unit) {
    IconButton(onClick = onClose) { Icon(Glyphs.Down, contentDescription = "Close") }
}

@Composable
private fun MoreButton(onMore: () -> Unit) {
    IconButton(onClick = onMore) { Icon(Glyphs.More, contentDescription = "More") }
}

private val WideEdge = 8.dp
private val TallGap = 20.dp
private val RoomForInfo = 315.dp
