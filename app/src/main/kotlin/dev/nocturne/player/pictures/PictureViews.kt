@file:Suppress("MatchingDeclarationName") // everything that draws an icon

package dev.nocturne.player.pictures

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nocturne.player.art.AlbumArt
import dev.nocturne.player.logos.LocalMusicRoot
import dev.nocturne.player.logos.Logo
import dev.nocturne.player.logos.LogoCache
import dev.nocturne.player.logos.LogoStore
import dev.nocturne.player.logos.readPicture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** [subject]'s own icon ready to draw, or null without one. */
@Composable
fun rememberIcon(subject: Subject?): Logo? {
    val context = LocalContext.current
    val root = LocalMusicRoot.current
    val lighten = remember(context) { LogoStore(context).load().lighten }
    val who = subject?.let { "${it.name}\u0000${it.playlist?.path.orEmpty()}" }
    val key = "icon\u0000$who\u0000${PictureShelf.version}\u0000$root\u0000$lighten"
    // Kept by who it is, so the old one stays up while a new one is read.
    var icon by remember(who) { mutableStateOf(LogoCache.get(key)) }
    LaunchedEffect(key) {
        if (subject == null) return@LaunchedEffect
        if (!LogoCache.knows(key)) {
            withContext(Dispatchers.IO) {
                val file = PictureShelf.icon(context, subject, root)
                LogoCache.put(key, file?.let { readPicture(it, lighten) })
            }
        }
        icon = LogoCache.get(key)
    }
    return icon
}

/**
 * A picture with its own background fills the space. A drawing on nothing is set
 * inside it on a grey backing or, by choice, stands with nothing behind it.
 */
@Composable
fun IconImage(
    icon: Logo,
    corner: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Read again when the choice changes: a list behind the settings page stays as it was drawn.
    val clear = remember(context, PictureShelf.version) { PictureStore(context).load().clearIcons }
    val drawing = icon.ink != null
    val backed = !(drawing && clear)
    // Square cornered is the banner of an artist's page, where their name needs the room below.
    val share = if (backed || corner == 0.dp) DRAWING_SHARE else icon.fill
    val backing = MaterialTheme.colorScheme.surfaceVariant
    Box(
        // Unclipped with nothing behind it, so a square drawing keeps its corners.
        modifier = if (backed) modifier.clip(RoundedCornerShape(corner)).background(backing) else modifier,
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = icon.image,
            contentDescription = null,
            contentScale = if (drawing) ContentScale.Fit else ContentScale.Crop,
            colorFilter = if (icon.whiten) ColorFilter.tint(Color.White) else null,
            modifier = Modifier.fillMaxSize(if (drawing) share else 1f),
        )
    }
}

/** The icon chosen for [subject] where there is one, else the cover of the file at [artPath]. */
@Composable
fun GroupArt(
    subject: Subject?,
    artPath: String?,
    sizePx: Int,
    corner: Dp,
    modifier: Modifier = Modifier,
) {
    val icon = rememberIcon(subject)
    if (icon != null) {
        IconImage(icon, corner, modifier)
    } else {
        AlbumArt(path = artPath, sizePx = sizePx, corner = corner, modifier = modifier)
    }
}

private const val DRAWING_SHARE = 0.7f
