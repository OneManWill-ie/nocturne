@file:Suppress("MatchingDeclarationName") // the parts the info pages are made of

package dev.nocturne.player.info

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

/** A value that leads somewhere. */
class Link(
    val text: String,
    val open: () -> Unit,
)

/** A name in small grey type over its value; with [help], the name can be tapped for it. */
@Composable
fun Field(
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    help: String? = null,
) {
    Column(modifier) {
        Label(label, help)
        Text(value?.takeIf { it.isNotBlank() } ?: "—", style = MaterialTheme.typography.bodyLarge)
    }
}

/** A field whose values are each tapped to go there. */
@Composable
fun LinkField(
    label: String,
    links: List<Link>,
    modifier: Modifier = Modifier,
) {
    if (links.isEmpty()) return Field(label, null, modifier)
    Column(modifier) {
        Label(label, null)
        for (link in links) {
            Text(
                link.text,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable(onClick = link.open),
            )
        }
    }
}

/** Fields side by side, sharing the width evenly. */
@Composable
fun Fields(content: @Composable (Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        content(Modifier.weight(1f))
    }
}

@Composable
private fun Label(
    label: String,
    help: String?,
) {
    var asking by remember { mutableStateOf(false) }
    Text(
        text = if (help == null) label else "$label  ⓘ",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = if (help == null) Modifier else Modifier.clickable { asking = true },
    )
    if (asking && help != null) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(label) },
            text = { Text(help) },
            confirmButton = { TextButton(onClick = { asking = false }) { Text("Close") } },
        )
    }
}
