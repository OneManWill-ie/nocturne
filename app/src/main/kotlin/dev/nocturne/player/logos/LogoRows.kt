package dev.nocturne.player.logos

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.TrackGroup

/** The folder the music is in, where an artist's logo may be kept. */
val LocalMusicRoot = compositionLocalOf { "" }

/**
 * A logo with its artist's [counts] ("3 albums · 31 songs"): a line each beside
 * a short logo, one line under a long one. A long one can be [centred].
 */
@Composable
fun LogoWithCounts(
    logo: Logo,
    artist: String,
    counts: String,
    centred: Boolean,
) {
    val style = MaterialTheme.typography.bodyMedium
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    if (isLongLogo(logo.aspect)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(LineGap),
        ) {
            val shape = Modifier.heightIn(max = LongHeight).aspectRatio(logo.aspect)
            LogoImage(logo, artist, shape, Alignment.Center)
            Text(counts, style = style, color = quiet, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BesideGap),
        ) {
            val shape = Modifier.weight(1f, fill = false).heightIn(max = ShortHeight).aspectRatio(logo.aspect)
            LogoImage(logo, artist, shape, Alignment.Center)
            Column {
                for (part in counts.split(" · ")) Text(part, style = style, color = quiet, maxLines = 1)
            }
        }
    }
}

/** The logo to name [artist] by in a list, when lists are to use them. */
@Composable
fun rememberListLogo(artist: TrackGroup): Logo? {
    val context = LocalContext.current
    val listed = remember(context) { LogoStore(context).load().inList }
    return if (listed) rememberLogo(artist, LocalMusicRoot.current, listed = true) else null
}

/** An artist in a list, named by their logo; [leading] is their icon, where they have one. */
@OptIn(ExperimentalFoundationApi::class)
@Suppress("LongParameterList") // what a row shows and what it does
@Composable
fun LogoRow(
    logo: Logo,
    artist: String,
    counts: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    leading: @Composable () -> Unit = {},
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                // As tall as a row with a cover, so the list doesn't jump as logos arrive.
                .heightIn(min = RowHeight)
                .padding(RowSide, RowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowSide),
    ) {
        leading()
        Box(Modifier.weight(1f)) { LogoWithCounts(logo, artist, counts, centred = false) }
    }
}

private val LongHeight = 40.dp
private val ShortHeight = 48.dp
private val LineGap = 4.dp
private val BesideGap = 14.dp
private val RowHeight = 68.dp
private val RowSide = 16.dp
private val RowPadding = 8.dp
