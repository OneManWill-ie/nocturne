package dev.nocturne.player.nowplaying

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.lyrics.LyricSettings
import dev.nocturne.player.lyrics.LyricStore
import dev.nocturne.player.ui.Glyphs

@Composable
fun FavoriteButton(
    track: TrackEntity,
    onFavorite: (List<TrackEntity>, Boolean) -> Unit,
) {
    IconButton(onClick = { onFavorite(listOf(track), !track.favorite) }) {
        Icon(
            if (track.favorite) Glyphs.Heart else Glyphs.HeartOutline,
            contentDescription = if (track.favorite) "Remove from favourites" else "Add to favourites",
            tint =
                if (track.favorite) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
        )
    }
}

/** Puts the lyrics over the cover, or takes them away. */
@Composable
fun LyricsButton(
    settings: LyricSettings,
    instrumental: Boolean = false,
) {
    val context = LocalContext.current
    // Faded for a song with nothing to show, though it still sets what the next one does.
    IconButton(
        onClick = { LyricStore(context).save(settings.copy(shown = !settings.shown)) },
        modifier = Modifier.alpha(if (instrumental) FADED else 1f),
    ) {
        Icon(
            Glyphs.Lyrics,
            contentDescription = if (settings.shown) "Hide lyrics" else "Show lyrics",
            tint =
                if (settings.shown) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
        )
    }
}

@Composable
fun RepeatButton(
    player: Player,
    repeatMode: Int,
) {
    IconButton(onClick = { player.repeatMode = nextRepeat(repeatMode) }) {
        Icon(
            if (repeatMode == Player.REPEAT_MODE_ONE) Glyphs.RepeatOne else Glyphs.Repeat,
            contentDescription = "Repeat",
            tint =
                if (repeatMode == Player.REPEAT_MODE_OFF) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
        )
    }
}

private const val FADED = 0.35f

private fun nextRepeat(mode: Int): Int =
    when (mode) {
        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
        else -> Player.REPEAT_MODE_OFF
    }
