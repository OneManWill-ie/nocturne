package dev.nocturne.player.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * Five stars (spec-ratings §4): tap to set, tap the current rating to clear,
 * long-press to flip between five and none.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StarBar(
    rating: Int,
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier) {
        for (star in 1..STARS) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = { onRate(if (star == rating) 0 else star) },
                        onLongClick = { onRate(if (rating == STARS) 0 else STARS) },
                        onClickLabel = "Rate $star of $STARS",
                    )
                    .padding(Touch),
            ) {
                Icon(
                    if (star <= rating) Glyphs.Star else Glyphs.StarOutline,
                    contentDescription = "$star stars",
                    tint =
                        if (star <= rating) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    modifier = Modifier.size(Star),
                )
            }
        }
    }
}

private const val STARS = 5
private val Star = 28.dp
private val Touch = 6.dp
