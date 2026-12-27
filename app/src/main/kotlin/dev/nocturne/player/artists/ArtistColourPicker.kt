package dev.nocturne.player.artists

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.nocturne.player.library.Menus
import dev.nocturne.player.logos.LogoBacking
import dev.nocturne.player.logos.colourFrom
import dev.nocturne.player.logos.lookForLogo
import dev.nocturne.player.ui.Glyphs

/** Asks which colour an artist's page should be, while a menu wants to know. */
@Composable
fun ArtistColourPicker(
    menus: Menus,
    musicRoot: String,
) {
    val group = menus.colourFor ?: return
    val artist = group.name
    val context = LocalContext.current
    val current = remember(artist) { ArtistColours.get(context, artist) }
    val fromLogo = lookForLogo(group, musicRoot).logo?.ink?.let(::colourFrom)?.let(::Color)
    // With nothing chosen, such a page takes the logo's colour by itself.
    val automatic = fromLogo != null && ArtistBackings.inUse(context, artist) == LogoBacking.Tinted
    var typed by remember(artist) { mutableStateOf("") }
    val choose: (Int?) -> Unit = {
        ArtistColours.set(context, artist, it)
        menus.colourFor = null
    }
    AlertDialog(
        onDismissRequest = { menus.colourFor = null },
        title = { Text("Page colour for $artist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                TintSwatches(current) { choose(it.toArgb()) }
                fromLogo?.let { colour ->
                    val chosen = if (automatic) current == null else current == colour
                    LogoSwatch(colour, chosen) { choose(if (automatic) null else colour.toArgb()) }
                }
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    label = { Text("Or your own, such as #26549A") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            val own = hexColour(typed)
            TextButton(onClick = { choose(own) }, enabled = own != null) { Text("Use my own") }
        },
        dismissButton = {
            if (automatic) {
                TextButton(onClick = { menus.colourFor = null }) { Text("Cancel") }
            } else {
                TextButton(onClick = { choose(null) }) { Text("No colour") }
            }
        },
    )
}

@Composable
private fun LogoSwatch(
    colour: Color,
    chosen: Boolean,
    onPick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().selectable(chosen, role = Role.RadioButton, onClick = onPick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Swatch(colour, chosen, Modifier)
        Text("From the logo")
    }
}

@Composable
private fun Swatch(
    colour: Color,
    chosen: Boolean,
    modifier: Modifier,
) {
    Box(
        modifier =
            Modifier.size(SwatchSize)
                .clip(CircleShape)
                .background(colour)
                // So the black one can be seen on a dark dialog.
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                .then(modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (chosen) {
            val mark = if (colour.luminance() > HALF) Color.Black else Color.White
            Icon(Glyphs.Check, contentDescription = null, tint = mark)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun TintSwatches(
    current: Color?,
    onPick: (Color) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (tint in PageTint.entries) {
            val chosen = tint.colour == current
            Swatch(
                tint.colour,
                chosen,
                Modifier.selectable(chosen, role = Role.RadioButton) { onPick(tint.colour) }
                    .semantics { contentDescription = tint.name },
            )
        }
    }
}

private const val HALF = 0.5f
private val SwatchSize = 44.dp
