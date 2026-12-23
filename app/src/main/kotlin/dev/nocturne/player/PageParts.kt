package dev.nocturne.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Back, then the page's name if it has no larger header of its own. */
@Composable
fun BackRow(
    onBack: () -> Unit,
    title: String = "",
    detail: String = "",
    buttons: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(end = PartPadding, bottom = PartPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Glyphs.Down, contentDescription = "Back", modifier = Modifier.rotate(BACK_ROTATION))
        }
        Column(Modifier.weight(1f)) {
            if (title.isNotEmpty()) {
                Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // An empty second line would push the name above the arrow.
                if (detail.isNotEmpty()) {
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        buttons()
    }
}

/** A first row that does something with the whole list. */
@Composable
fun ActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(ActionSide, ActionPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ActionSide),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun ShuffleAllRow(
    songs: Int,
    onClick: () -> Unit,
) = ActionRow(Glyphs.Shuffle, "Shuffle all · $songs", onClick)

@Composable
fun PlayButtons(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onQueue: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(PartPadding),
        horizontalArrangement = Arrangement.spacedBy(ActionSide, Alignment.CenterHorizontally),
    ) {
        Button(onClick = onPlay) {
            Icon(Glyphs.Play, contentDescription = null, modifier = Modifier.size(ButtonIcon))
            Text("Play", modifier = Modifier.padding(start = PartPadding))
        }
        FilledTonalButton(onClick = onShuffle) {
            Icon(Glyphs.Shuffle, contentDescription = null, modifier = Modifier.size(ButtonIcon))
            Text("Shuffle", modifier = Modifier.padding(start = PartPadding))
        }
        OutlinedButton(onClick = onQueue) {
            Icon(Glyphs.QueueAdd, contentDescription = "Add to queue", modifier = Modifier.size(ButtonIcon))
            Text("Queue", modifier = Modifier.padding(start = PartPadding))
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(ActionSide, ActionPadding),
    )
}

/** Stands in for the rows of a list that has none. */
@Composable
fun EmptyRow(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(ActionSide, ActionPadding),
    )
}

private const val BACK_ROTATION = 90f
private val PartPadding = 8.dp
private val ActionSide = 16.dp
private val ActionPadding = 14.dp
private val ButtonIcon = 18.dp
